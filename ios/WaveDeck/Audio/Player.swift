import AVFoundation
import MediaPlayer
import UIKit

struct Track: Codable, Equatable, Identifiable, Hashable {
    var id: String
    var title: String
    var artist: String
    var genre = ""
    /// A file in the app bundle, or in Documents for songs the user added.
    var fileName: String
    var isBuiltIn = false
    var isVideo = false
    var artwork = "img_deck_hero"

    var url: URL? {
        if isBuiltIn {
            let name = fileName as NSString
            return Bundle.main.url(forResource: name.deletingPathExtension, withExtension: name.pathExtension)
        }
        return Library.folder.appendingPathComponent(fileName)
    }
}

extension UIImage {
    /// A picture from the Resources folder. (Plain files, because asset catalogs need a Mac.)
    static func artwork(_ name: String) -> UIImage { UIImage(named: "\(name).jpg") ?? UIImage() }
}

/// Plays radio and music, and keeps the lock screen, headphones and car controls in step.
@MainActor
final class Player: ObservableObject {
    enum Item: Equatable {
        case track(Track)
        case station(RadioStation)
    }

    enum Status: Equatable {
        case idle, loading, playing, paused
        case failed(String)
    }

    @Published private(set) var item: Item?
    @Published private(set) var status = Status.idle
    @Published private(set) var position = 0.0
    @Published private(set) var duration = 0.0
    /// What a radio station says it is playing.
    @Published private(set) var liveTitle: String?
    /// False for the few stations only Apple's own player can open.
    @Published private(set) var equalizerActive = true

    var queue: [Track] = []
    var shuffle = false
    var repeatOne = false
    /// Called before sound starts, so other players in the app can stop.
    var willPlay: () -> Void = {}

    private let output = AudioOutput()
    private var source: PcmSource?
    private var systemPlayer: AVPlayer?
    private var startOffset = 0.0
    private var ticker: Timer?
    private var resumeAfterInterruption = false

    init() {
        registerRemoteCommands()
        observeSystem()
    }

    var isActive: Bool { status == .playing || status == .loading }

    var title: String {
        switch item {
        case .track(let track): return track.title
        case .station(let station): return station.name
        case nil: return "WaveDeck"
        }
    }

    var subtitle: String {
        if case .failed(let message) = status { return message }
        switch item {
        case .track(let track): return track.artist
        case .station(let station): return liveTitle ?? station.detail
        case nil: return "Pick a station or a song"
        }
    }

    func apply(_ sound: SoundSettings) {
        output.dsp = sound.dsp
        output.volume = sound.outputVolume
    }

    func play(_ track: Track, in list: [Track]) {
        queue = list
        load(track, at: 0)
    }

    func play(_ station: RadioStation) {
        begin(.station(station))
        openStream(station)
    }

    func toggle() {
        switch status {
        case .playing, .loading: pause()
        case .paused, .failed: resume()
        case .idle: break
        }
    }

    func pause() {
        guard isActive else { return }
        if case .station = item {
            stopSources() // live radio must not fall behind while paused
        }
        output.pause()
        setStatus(.paused)
    }

    func resume() {
        guard let item else { return }
        willPlay()
        if case .station(let station) = item {
            play(station)
        } else if case .track(let track) = item {
            if source == nil || status != .paused { load(track, at: position) } else { startOutput() }
        }
    }

    func seek(to seconds: Double) {
        guard case .track(let track) = item else { return }
        let wasActive = isActive
        load(track, at: min(max(seconds, 0), duration), autoplay: wasActive)
    }

    func skip(_ step: Int) {
        guard case .track(let track) = item, !queue.isEmpty else { return }
        if step < 0 && position > 3 { return seek(to: 0) }
        guard let index = queue.firstIndex(of: track) else { return load(queue[0], at: 0) }
        if shuffle, queue.count > 1 {
            let others = queue.filter { $0 != track }
            return load(others.randomElement()!, at: 0)
        }
        load(queue[(index + step + queue.count) % queue.count], at: 0)
    }

    func stop() {
        stopSources()
        output.pause()
        item = nil
        setStatus(.idle)
    }

    // MARK: - Loading

    private func begin(_ next: Item) {
        willPlay()
        stopSources()
        item = next
        position = 0
        duration = 0
        startOffset = 0
        liveTitle = nil
        equalizerActive = true
    }

    private func load(_ track: Track, at seconds: Double, autoplay: Bool = true) {
        begin(.track(track))
        do {
            guard let url = track.url else { throw CocoaError(.fileNoSuchFile) }
            let file = try FileSource(url: url, startAt: seconds, ring: output.ring)
            source = file
            duration = file.duration
            startOffset = seconds
            position = seconds
            file.start()
            if autoplay { startOutput() } else { setStatus(.paused) }
        } catch {
            setStatus(.failed("This file can't be played."))
        }
    }

    private func openStream(_ station: RadioStation) {
        guard let url = URL(string: station.streamUrl) else { return setStatus(.failed("Bad station address.")) }
        if url.pathExtension.lowercased() == "m3u8" { return openWithSystemPlayer(url) }
        let stream = StreamSource(url: url, ring: output.ring) { [weak self] event in
            Task { @MainActor in
                guard let self, self.item == .station(station), self.source != nil else { return }
                switch event {
                case .title(let title):
                    self.liveTitle = title
                    self.updateNowPlaying()
                case .unsupported:
                    self.source = nil
                    self.openWithSystemPlayer(url)
                case .failed(let message):
                    self.stopSources()
                    self.output.pause()
                    self.setStatus(.failed(message))
                }
            }
        }
        source = stream
        stream.start()
        startOutput()
        Task.detached { await RadioDirectory.registerClick(station.id) }
    }

    private func openWithSystemPlayer(_ url: URL) {
        equalizerActive = false
        output.pause()
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.playback, mode: .default, policy: .longFormAudio)
        try? session.setActive(true)
        let player = AVPlayer(url: url)
        player.volume = output.volume
        systemPlayer = player
        player.play()
        setStatus(.loading)
    }

    private func startOutput() {
        do {
            try output.start()
            setStatus(.loading)
        } catch {
            setStatus(.failed("The iPhone's sound output isn't available right now."))
        }
    }

    private func stopSources() {
        source?.stop()
        source = nil
        systemPlayer?.pause()
        systemPlayer = nil
    }

    // MARK: - Progress

    private func setStatus(_ next: Status) {
        if status != next { status = next }
        let needsTicker = isActive
        if needsTicker && ticker == nil {
            ticker = Timer.scheduledTimer(withTimeInterval: 0.25, repeats: true) { [weak self] _ in
                Task { @MainActor in self?.tick() }
            }
        } else if !needsTicker {
            ticker?.invalidate()
            ticker = nil
        }
        updateNowPlaying()
    }

    private func tick() {
        guard isActive else { return }
        if let systemPlayer {
            if systemPlayer.currentItem?.status == .failed {
                stopSources()
                setStatus(.failed("This station can't be played on an iPhone."))
            } else {
                setIfChanged(systemPlayer.timeControlStatus == .playing ? .playing : .loading)
            }
            return
        }
        let ring = output.ring.status
        if case .track(let track) = item {
            position = min(startOffset + Double(ring.framesPlayed) / AudioOutput.sampleRate, max(duration, 0))
            if ring.isFinished {
                if repeatOne || queue.count <= 1 { load(track, at: 0) } else { skip(1) }
                return
            }
        }
        setIfChanged(ring.isBuffering ? .loading : .playing)
    }

    private func setIfChanged(_ next: Status) {
        if status != next { setStatus(next) }
    }

    // MARK: - System

    private func updateNowPlaying() {
        guard item != nil else {
            MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
            return
        }
        var info: [String: Any] = [
            MPMediaItemPropertyTitle: title,
            MPMediaItemPropertyArtist: subtitle,
            MPNowPlayingInfoPropertyPlaybackRate: status == .playing ? 1.0 : 0.0,
        ]
        var image = UIImage.artwork("img_deck_hero")
        if case .track(let track) = item {
            info[MPMediaItemPropertyPlaybackDuration] = duration
            info[MPNowPlayingInfoPropertyElapsedPlaybackTime] = position
            image = .artwork(track.artwork)
        } else {
            info[MPNowPlayingInfoPropertyIsLiveStream] = true
        }
        let artwork = image
        info[MPMediaItemPropertyArtwork] = MPMediaItemArtwork(boundsSize: artwork.size) { _ in artwork }
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }

    private func registerRemoteCommands() {
        let center = MPRemoteCommandCenter.shared()
        func on(_ command: MPRemoteCommand, _ action: @escaping @MainActor (Player) -> Void) {
            command.addTarget { [weak self] _ in
                Task { @MainActor in if let self { action(self) } }
                return .success
            }
        }
        on(center.playCommand) { $0.resume() }
        on(center.pauseCommand) { $0.pause() }
        on(center.togglePlayPauseCommand) { $0.toggle() }
        on(center.nextTrackCommand) { $0.skip(1) }
        on(center.previousTrackCommand) { $0.skip(-1) }
        center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let time = (event as? MPChangePlaybackPositionCommandEvent)?.positionTime else { return .commandFailed }
            Task { @MainActor in self?.seek(to: time) }
            return .success
        }
    }

    private func observeSystem() {
        let center = NotificationCenter.default
        center.addObserver(forName: AVAudioSession.interruptionNotification, object: nil, queue: .main) { [weak self] note in
            let type = (note.userInfo?[AVAudioSessionInterruptionTypeKey] as? UInt).flatMap(AVAudioSession.InterruptionType.init)
            let options = AVAudioSession.InterruptionOptions(
                rawValue: note.userInfo?[AVAudioSessionInterruptionOptionKey] as? UInt ?? 0)
            Task { @MainActor in
                guard let self else { return }
                if type == .began {
                    self.resumeAfterInterruption = self.isActive
                    self.pause()
                } else if type == .ended, self.resumeAfterInterruption {
                    self.resumeAfterInterruption = false
                    if options.contains(.shouldResume) { self.resume() }
                }
            }
        }
        center.addObserver(forName: AVAudioSession.routeChangeNotification, object: nil, queue: .main) { [weak self] note in
            let reason = note.userInfo?[AVAudioSessionRouteChangeReasonKey] as? UInt
            guard reason == AVAudioSession.RouteChangeReason.oldDeviceUnavailable.rawValue else { return }
            Task { @MainActor in self?.pause() } // headphones or car disconnected
        }
        center.addObserver(forName: .AVAudioEngineConfigurationChange, object: nil, queue: .main) { [weak self] _ in
            Task { @MainActor in
                guard let self, self.isActive, self.systemPlayer == nil, !self.output.isRunning else { return }
                self.startOutput()
            }
        }
    }
}
