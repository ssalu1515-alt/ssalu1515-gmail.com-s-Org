import AVFoundation
import os

/// Decoded stereo sound waiting to be played. One producer thread writes, the audio thread reads.
final class PcmRing {
    private struct State {
        var readIndex = 0
        var count = 0
        var token = 0
        var ended = false
        var primed = false
        var framesPlayed = 0
    }

    struct Status {
        var framesPlayed: Int
        var isBuffering: Bool
        var isFinished: Bool
    }

    /// Sound starts (and restarts after a dropout) once this much is ready: 250 ms, as on Android.
    static let primeSeconds = 0.25

    private let capacity: Int
    private let primeFrames: Int
    private let left: UnsafeMutablePointer<Float>
    private let right: UnsafeMutablePointer<Float>
    private let state = OSAllocatedUnfairLock(initialState: State())

    init(sampleRate: Double, seconds: Double) {
        capacity = Int(sampleRate * seconds)
        primeFrames = Int(sampleRate * Self.primeSeconds)
        left = .allocate(capacity: capacity)
        right = .allocate(capacity: capacity)
        left.initialize(repeating: 0, count: capacity)
        right.initialize(repeating: 0, count: capacity)
    }

    deinit {
        left.deallocate()
        right.deallocate()
    }

    /// Empties the ring for a new source. Older sources can no longer write.
    func begin() -> Int {
        state.withLock { s in
            s = State(token: s.token + 1)
            return s.token
        }
    }

    func finish(_ token: Int) {
        state.withLock { if $0.token == token { $0.ended = true } }
    }

    /// Waits for room. Returns false when `token` has been replaced, so the source should stop.
    func write(_ buffer: AVAudioPCMBuffer, token: Int) -> Bool {
        guard let channels = buffer.floatChannelData else { return false }
        let total = Int(buffer.frameLength)
        var done = 0
        while done < total {
            let copied: Int = state.withLockUnchecked { s in
                guard s.token == token else { return -1 }
                let n = min(total - done, capacity - s.count, 2048)
                let start = (s.readIndex + s.count) % capacity
                for i in 0..<n {
                    let at = (start + i) % capacity
                    left[at] = channels[0][done + i]
                    right[at] = channels[1][done + i]
                }
                s.count += n
                return n
            }
            if copied < 0 { return false }
            if copied == 0 { Thread.sleep(forTimeInterval: 0.02) }
            done += copied
        }
        return true
    }

    /// Fills the rest with silence when there is not enough sound.
    func read(left outL: UnsafeMutablePointer<Float>, right outR: UnsafeMutablePointer<Float>, frames: Int) {
        let n: Int = state.withLockUnchecked { s in
            if !s.primed {
                guard s.count >= primeFrames || (s.ended && s.count > 0) else { return 0 }
                s.primed = true
            }
            let n = min(frames, s.count)
            for i in 0..<n {
                let at = (s.readIndex + i) % capacity
                outL[i] = left[at]
                outR[i] = right[at]
            }
            s.readIndex = (s.readIndex + n) % capacity
            s.count -= n
            s.framesPlayed += n
            if n < frames && !s.ended { s.primed = false }
            return n
        }
        for i in n..<max(frames, n) {
            outL[i] = 0
            outR[i] = 0
        }
    }

    var status: Status {
        state.withLock {
            Status(framesPlayed: $0.framesPlayed, isBuffering: !$0.primed && !$0.ended,
                   isFinished: $0.ended && $0.count == 0)
        }
    }
}

/// Plays the ring through WaveDeck's sound processing.
final class AudioOutput {
    static let sampleRate = 48_000.0
    static let format = AVAudioFormat(standardFormatWithSampleRate: sampleRate, channels: 2)!

    let ring = PcmRing(sampleRate: sampleRate, seconds: 10)
    private let engine = AVAudioEngine()
    private let config = OSAllocatedUnfairLock(initialState: DspConfig())
    private var sourceNode: AVAudioSourceNode?

    var dsp: DspConfig {
        get { config.withLock { $0 } }
        set { config.withLock { $0 = newValue } }
    }

    var volume: Float {
        get { engine.mainMixerNode.outputVolume }
        set { engine.mainMixerNode.outputVolume = newValue }
    }

    var isRunning: Bool { engine.isRunning }

    init() {
        let core = DspCore(sampleRate: Self.sampleRate)
        let ring = self.ring
        let config = self.config
        let node = AVAudioSourceNode(format: Self.format) { _, _, frameCount, bufferList in
            let buffers = UnsafeMutableAudioBufferListPointer(bufferList)
            guard buffers.count == 2,
                  let left = buffers[0].mData?.assumingMemoryBound(to: Float.self),
                  let right = buffers[1].mData?.assumingMemoryBound(to: Float.self) else { return noErr }
            let frames = Int(frameCount)
            ring.read(left: left, right: right, frames: frames)
            core.process(left: left, right: right, frames: frames, config: config.withLock { $0 })
            return noErr
        }
        sourceNode = node
        engine.attach(node)
        engine.connect(node, to: engine.mainMixerNode, format: Self.format)
    }

    func start() throws {
        let session = AVAudioSession.sharedInstance()
        try session.setCategory(.playback, mode: .default, policy: .longFormAudio)
        try session.setActive(true)
        if !engine.isRunning {
            engine.prepare()
            try engine.start()
        }
    }

    func pause() { engine.pause() }
}

extension AVAudioConverter {
    /// A converter to WaveDeck's stereo output, with mono sent to both ears.
    static func toOutput(from input: AVAudioFormat) -> AVAudioConverter? {
        let converter = AVAudioConverter(from: input, to: AudioOutput.format)
        if input.channelCount == 1 { converter?.channelMap = [0, 0] }
        if input.channelCount > 2 { converter?.channelMap = [0, 1] }
        return converter
    }
}
