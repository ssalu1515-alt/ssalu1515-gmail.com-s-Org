import AVFoundation
import Combine
import SwiftUI

enum AppTheme: String, Codable, CaseIterable, Identifiable {
    case dark = "Dark Cockpit", light = "Daylight", amoled = "AMOLED Black"
    var id: String { rawValue }
}

struct WebApp: Codable, Equatable, Identifiable, Hashable {
    var id: String
    var name: String
    var url: String
    var detail = "Added by you"
    var colorHex: UInt32 = 0x3F8EFC
    var isCustom = false

    static let builtIn = [
        WebApp(id: "youtube", name: "YouTube", url: "https://m.youtube.com", detail: "Video & music", colorHex: 0xFF0000),
        WebApp(id: "spotify", name: "Spotify", url: "https://open.spotify.com", detail: "Web player", colorHex: 0x1DB954),
        WebApp(id: "soundcloud", name: "SoundCloud", url: "https://m.soundcloud.com", detail: "DJ sets & creators", colorHex: 0xFF5500),
        WebApp(id: "apple_music", name: "Apple Music", url: "https://music.apple.com", detail: "Web player", colorHex: 0xFA243C),
    ]
}

/// Everything saved on the iPhone.
struct SavedState: Codable, Equatable {
    var sound = SoundSettings()
    var customPresets: [CustomEqPreset] = []
    var region = FmRegion.europe
    var frequency = 98.1
    var dialPresets = [88.3, 91.5, 95.7, 98.1, 101.9, 106.5]
    var favorites: [RadioStation] = []
    var recents: [RadioStation] = []
    var library: [Track] = []
    var webApps: [WebApp] = []
    var theme = AppTheme.dark
    var keepAwake = true

    /// Settings added in a later version are missing from older saves; those keep their defaults
    /// instead of making the whole save unreadable.
    static func decode(_ data: Data) -> SavedState? {
        guard let old = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let blank = try? JSONEncoder().encode(SavedState()),
              let defaults = (try? JSONSerialization.jsonObject(with: blank)) as? [String: Any],
              let full = try? JSONSerialization.data(withJSONObject: overlay(old, on: defaults)) else { return nil }
        return try? JSONDecoder().decode(SavedState.self, from: full)
    }

    private static func overlay(_ top: [String: Any], on base: [String: Any]) -> [String: Any] {
        base.merging(top) { lower, upper in
            if let lower = lower as? [String: Any], let upper = upper as? [String: Any] {
                return overlay(upper, on: lower)
            }
            return upper
        }
    }
}

enum Library {
    static let folder: URL = {
        let url = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        return url
    }()

    private static func song(_ file: String, _ title: String, _ artist: String, _ genre: String, _ art: String) -> Track {
        Track(id: file, title: title, artist: artist, genre: genre, fileName: "audio_\(file).mp3", isBuiltIn: true, artwork: art)
    }

    private static func video(_ file: String, _ title: String, _ artist: String, _ art: String) -> Track {
        Track(id: file, title: title, artist: artist, genre: "Visual", fileName: "video_\(file).mp4",
              isBuiltIn: true, isVideo: true, artwork: art)
    }

    static let builtIn = [
        song("cruise_groove", "Cruise Groove", "WaveDeck Studio", "Synthwave", "img_deck_hero"),
        song("highway_beat", "Highway Beat", "Turbo Pulse", "Electro", "img_album_neon"),
        song("riyadh_horizon", "Riyadh Horizon", "Layali Sound", "Arabic Chill", "img_album_desert"),
        song("neon_drift", "Neon Drift", "Skyline FM", "Outrun", "img_album_neon"),
        song("morning_coffee", "Morning Coffee", "Acoustic Miles", "Acoustic", "img_album_acoustic"),
        song("night_chill", "Night Chill", "Luna Echo", "Lo-Fi", "img_album_desert"),
        song("deep_bass", "Subwoofer Cabin Check", "DSP Lab", "Deep Bass", "img_deck_hero"),
        video("cockpit_wave", "Cockpit Wave Visual", "WaveDeck Visuals", "img_deck_hero"),
        video("highway_spectrum", "Highway Spectrum", "WaveDeck Visuals", "img_album_neon"),
        video("neon_drive", "Neon Night Drive", "Skyline Motion", "img_album_neon"),
        video("desert_sunset", "Riyadh Sunset Horizon", "Desert Motion", "img_album_desert"),
        video("pulse_radar", "Pulse Radar Scope", "Car HUD", "img_deck_hero"),
        video("eq_bars", "Equalizer Bars", "WaveDeck Visuals", "img_album_acoustic"),
    ]

    /// Copies a picked file into WaveDeck, so it still plays if the original moves.
    static func add(_ url: URL, isVideo: Bool) async throws -> Track {
        let scoped = url.startAccessingSecurityScopedResource()
        defer { if scoped { url.stopAccessingSecurityScopedResource() } }
        let id = UUID().uuidString
        let fileName = "\(id).\(url.pathExtension)"
        let copy = folder.appendingPathComponent(fileName)
        try FileManager.default.copyItem(at: url, to: copy)
        var track = Track(id: id, title: url.deletingPathExtension().lastPathComponent, artist: "On this iPhone",
                          fileName: fileName, isVideo: isVideo)
        let metadata = (try? await AVURLAsset(url: copy).load(.commonMetadata)) ?? []
        for entry in metadata {
            let value = (try? await entry.load(.stringValue)) ?? ""
            guard !value.isEmpty else { continue }
            if entry.commonKey == .commonKeyTitle { track.title = value }
            if entry.commonKey == .commonKeyArtist { track.artist = value }
        }
        return track
    }
}

@MainActor
final class AppModel: ObservableObject {
    @Published var saved: SavedState { didSet { if saved != oldValue { stateChanged(from: oldValue) } } }
    @Published var message: String?
    @Published var tunerStations: [RadioStation] = []
    @Published private(set) var sleepAt: Date?

    let player = Player()
    let cloud = WaveDeckCloud()
    private static let key = "wavedeck_state"
    private var saveTask: Task<Void, Never>?
    private var backupTask: Task<Void, Never>?
    private var sleepTask: Task<Void, Never>?
    /// True once this account's backup has been read. Until then nothing is uploaded, so presets
    /// saved from another phone can't be overwritten.
    private var backupReady = false
    private var watchers = Set<AnyCancellable>()

    init() {
        let data = UserDefaults.standard.data(forKey: Self.key)
        saved = data.flatMap(SavedState.decode) ?? SavedState()
        player.apply(saved.sound)
        cloud.$user.removeDuplicates().sink { [weak self] user in
            Task { @MainActor in
                self?.backupReady = false
                if user != nil { await self?.restoreBackup() }
            }
        }.store(in: &watchers)
    }

    private func stateChanged(from old: SavedState) {
        if saved.sound != old.sound { player.apply(saved.sound) }
        if saved.customPresets != old.customPresets { backUpSoon() }
        saveTask?.cancel()
        saveTask = Task { [saved] in
            try? await Task.sleep(nanoseconds: 300_000_000)
            if !Task.isCancelled { Self.write(saved) }
        }
    }

    /// Called when the app leaves the screen, so nothing waiting is lost.
    func saveNow() { Self.write(saved) }

    private static func write(_ state: SavedState) {
        UserDefaults.standard.set(try? JSONEncoder().encode(state), forKey: key)
    }

    // MARK: - Radio

    func play(_ station: RadioStation) {
        saved.recents = Array(([station] + saved.recents.filter { $0.id != station.id }).prefix(30))
        player.play(station)
    }

    func isFavorite(_ station: RadioStation) -> Bool { saved.favorites.contains { $0.id == station.id } }

    func toggleFavorite(_ station: RadioStation) {
        if isFavorite(station) {
            saved.favorites.removeAll { $0.id == station.id }
        } else {
            saved.favorites.insert(station, at: 0)
        }
    }

    // MARK: - Equalizer

    func select(_ preset: EqPreset) {
        guard let levels = preset.levelsMb else { return }
        saved.sound.preset = preset
        saved.sound.customPresetId = nil
        saved.sound.bandLevelsMb = levels
    }

    func select(_ preset: CustomEqPreset) {
        var sound = saved.sound
        sound.preset = .custom
        sound.customPresetId = preset.id
        sound.bandLevelsMb = preset.bandLevelsMb
        sound.bassBoost = preset.bassBoost
        sound.warmth = preset.warmth
        sound.clarity = preset.clarity
        sound.virtualizer = preset.virtualizer
        sound.loudnessMb = preset.loudnessMb
        sound.profile = preset.profile
        saved.sound = sound
    }

    func setBand(_ index: Int, to levelMb: Int) {
        saved.sound.bandLevelsMb[index] = levelMb
        saved.sound.preset = .custom
    }

    func savePreset(named name: String) {
        var stamp = Int(Date().timeIntervalSince1970 * 1000)
        while saved.customPresets.contains(where: { $0.id == "custom_\(stamp)" }) { stamp += 1 }
        let sound = saved.sound
        var preset = CustomEqPreset(id: "custom_\(stamp)", name: CustomEqPreset.uniqueName(name, in: saved.customPresets),
                                    bandLevelsMb: sound.bandLevelsMb)
        preset.bassBoost = sound.bassBoost
        preset.warmth = sound.warmth
        preset.clarity = sound.clarity
        preset.virtualizer = sound.virtualizer
        preset.loudnessMb = sound.loudnessMb
        preset.profile = sound.profile
        saved.customPresets.append(preset)
        saved.sound.preset = .custom
        saved.sound.customPresetId = preset.id
    }

    func delete(_ preset: CustomEqPreset) {
        saved.customPresets.removeAll { $0.id == preset.id }
        if saved.sound.customPresetId == preset.id { saved.sound.customPresetId = nil }
    }

    // MARK: - Library

    var songs: [Track] { (saved.library + Library.builtIn).filter { !$0.isVideo } }
    var videos: [Track] { (saved.library + Library.builtIn).filter(\.isVideo) }

    func add(_ urls: [URL], isVideo: Bool) async {
        for url in urls {
            do {
                saved.library.insert(try await Library.add(url, isVideo: isVideo), at: 0)
            } catch {
                message = "\(url.lastPathComponent) couldn't be added."
            }
        }
    }

    func remove(_ track: Track) {
        guard !track.isBuiltIn else { return }
        if player.item == .track(track) { player.stop() }
        saved.library.removeAll { $0.id == track.id }
        if let url = track.url { try? FileManager.default.removeItem(at: url) }
    }

    // MARK: - Sleep timer

    func setSleepTimer(minutes: Int?) {
        sleepTask?.cancel()
        sleepAt = minutes.map { Date().addingTimeInterval(Double($0) * 60) }
        guard let minutes else { return }
        sleepTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: UInt64(minutes) * 60_000_000_000)
            guard !Task.isCancelled else { return }
            self?.player.pause()
            self?.sleepAt = nil
        }
    }

    // MARK: - Account backup

    func signIn() async {
        do {
            try await cloud.signInWithGoogle()
        } catch is CancellationError {
        } catch {
            message = error.localizedDescription
        }
    }

    func deleteAccount() async {
        do {
            try await cloud.deleteAccount()
            message = "Your WaveDeck account was deleted."
        } catch {
            message = "The account wasn't deleted: \(error.localizedDescription)"
        }
    }

    /// Also called when the app comes back to the screen, in case it was offline before.
    func restoreBackup() async {
        guard cloud.user != nil, !backupReady, let backup = try? await cloud.fetchPresets() else { return }
        backupReady = true
        let merged = CustomEqPreset.merge(local: saved.customPresets, cloud: backup)
        if merged != saved.customPresets { saved.customPresets = merged } else if merged != backup { backUpSoon() }
    }

    private func backUpSoon() {
        guard cloud.user != nil, backupReady else { return }
        backupTask?.cancel()
        backupTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 1_500_000_000)
            guard !Task.isCancelled, let self, self.backupReady else { return }
            try? await self.cloud.savePresets(self.saved.customPresets)
        }
    }
}
