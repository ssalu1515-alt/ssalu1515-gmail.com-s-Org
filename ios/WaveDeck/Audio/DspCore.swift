import Foundation

/// Immutable sound settings. The same maths as the Android app's `WaveDeckDsp.kt`: keep them in step.
struct DspConfig: Equatable {
    /// Final gain of each `EqBands.freqsHz` band, in millibels (100 = 1 dB).
    var bandLevelsMb = [Int](repeating: 0, count: EqBands.freqsHz.count)
    /// 0...1000. Android's BassBoost adds 15 dB at full strength.
    var bassStrength = 0
    var loudnessGainMb = 0
    /// 0...1000: stereo widening.
    var widenStrength = 0
    var spatial8dEnabled = false
    /// Seconds for the sound to travel once around the listener.
    var spatial8dPeriodSec = 10.0
    /// 0...1: how far to the sides the sound travels.
    var spatial8dDepth = 0.8
}

/// One second-order filter section (RBJ cookbook) with memory for two channels.
struct Biquad {
    private var b0 = 1.0, b1 = 0.0, b2 = 0.0, a1 = 0.0, a2 = 0.0
    private var z1L = 0.0, z2L = 0.0, z1R = 0.0, z2R = 0.0

    mutating func setPeaking(sampleRate: Double, freqHz: Double, q: Double, gainDb: Double) {
        let a = pow(10, gainDb / 40)
        let w = 2 * Double.pi * freqHz / sampleRate
        let alpha = sin(w) / (2 * q)
        let c = cos(w)
        set(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
    }

    mutating func setHighShelf(sampleRate: Double, freqHz: Double, q: Double, gainDb: Double) {
        let a = pow(10, gainDb / 40)
        let w = 2 * Double.pi * freqHz / sampleRate
        let c = cos(w)
        let k = 2 * a.squareRoot() * sin(w) / (2 * q)
        let up = a + 1
        let down = a - 1
        let nb0 = a * (up + down * c + k)
        let nb1 = -2 * a * (down + up * c)
        let nb2 = a * (up + down * c - k)
        let na0 = up - down * c + k
        let na1 = 2 * (down - up * c)
        let na2 = up - down * c - k
        set(nb0, nb1, nb2, na0, na1, na2)
    }

    private mutating func set(_ nb0: Double, _ nb1: Double, _ nb2: Double,
                              _ na0: Double, _ na1: Double, _ na2: Double) {
        b0 = nb0 / na0
        b1 = nb1 / na0
        b2 = nb2 / na0
        a1 = na1 / na0
        a2 = na2 / na0
    }

    @inline(__always)
    mutating func processLeft(_ x: Double) -> Double {
        let y = b0 * x + z1L
        z1L = b1 * x - a1 * y + z2L
        z2L = b2 * x - a2 * y
        return y
    }

    @inline(__always)
    mutating func processRight(_ x: Double) -> Double {
        let y = b0 * x + z1R
        z1R = b1 * x - a1 * y + z2R
        z2R = b2 * x - a2 * y
        return y
    }
}

/// The 6-band equalizer, bass boost, stereo widening, the 8D rotation and a peak limiter that
/// stops boosted bands from clipping. Always stereo.
final class DspCore {
    private static let blockFrames = 64
    private static let maxEarDelaySec = 0.0006
    private static let trebleShelfHz = 5000.0
    private static let bassHz = 90.0

    private let sampleRate: Double
    private let bandCount = EqBands.freqsHz.count
    private var filters: [Biquad]
    private var currentDb: [Double]
    private var bassFilter = Biquad()
    private var bassDb = 0.0
    private var preamp = 1.0
    private var widen = 0.0
    private let smoothing: Double

    private var wet = 0.0
    private var depth = 0.8
    private var phase = 0.0
    private var delayLine: [Double]
    private let delayMask: Int
    private var delayPos = 0
    private let maxDelay: Double
    private var lowLeft = 0.0
    private var lowRight = 0.0
    private let earLowPass: Double

    private var limiterGain = 1.0
    private let limiterRelease: Double

    init(sampleRate: Double) {
        self.sampleRate = sampleRate
        filters = [Biquad](repeating: Biquad(), count: bandCount)
        currentDb = [Double](repeating: 0, count: bandCount)
        smoothing = 1 - exp(-Double(Self.blockFrames) / (sampleRate * 0.03))
        maxDelay = sampleRate * Self.maxEarDelaySec
        var size = 16
        while Double(size) < maxDelay + 4 { size *= 2 }
        delayLine = [Double](repeating: 0, count: size)
        delayMask = size - 1
        earLowPass = 1 - exp(-2 * Double.pi * 2500 / sampleRate)
        limiterRelease = 1 - exp(-1 / (sampleRate * 0.08))
    }

    /// Processes `frames` frames in place.
    func process(left: UnsafeMutablePointer<Float>, right: UnsafeMutablePointer<Float>,
                 frames: Int, config: DspConfig) {
        var start = 0
        while start < frames {
            let end = min(start + Self.blockFrames, frames)
            advance(config)
            let use8d = advanceSpatial(config)
            let period = min(max(config.spatial8dPeriodSec, 2), 60)
            let phaseStep = 2 * Double.pi / (period * sampleRate)
            for f in start..<end {
                var l = Double(left[f])
                var r = Double(right[f])
                for i in 0..<bandCount {
                    l = filters[i].processLeft(l)
                    r = filters[i].processRight(r)
                }
                l = bassFilter.processLeft(l) * preamp
                r = bassFilter.processRight(r) * preamp
                if widen != 0 {
                    let side = (l - r) * widen * 0.5
                    l += side
                    r -= side
                }
                if use8d {
                    rotate(&l, &r)
                    phase += phaseStep
                    if phase > 2 * Double.pi { phase -= 2 * Double.pi }
                }
                limit(&l, &r)
                left[f] = Float(l)
                right[f] = Float(r)
            }
            start = end
        }
    }

    /// Glides every setting toward its target so dragging a dot never clicks.
    private func advance(_ config: DspConfig) {
        for i in 0..<bandCount {
            let target = i < config.bandLevelsMb.count ? Double(config.bandLevelsMb[i]) / 100 : 0
            if glide(&currentDb[i], to: target, snap: 0.02) { updateFilter(i) }
        }
        if glide(&bassDb, to: Double(config.bassStrength) * 15 / 1000, snap: 0.02) {
            bassFilter.setPeaking(sampleRate: sampleRate, freqHz: Self.bassHz, q: 0.7, gainDb: bassDb)
        }
        _ = glide(&preamp, to: pow(10, Double(config.loudnessGainMb) / 2000), snap: 0.0005)
        _ = glide(&widen, to: Double(config.widenStrength) / 1000, snap: 0.0005)
    }

    private func glide(_ value: inout Double, to target: Double, snap: Double) -> Bool {
        let diff = target - value
        if diff == 0 { return false }
        value = abs(diff) < snap ? target : value + diff * smoothing
        return true
    }

    private func updateFilter(_ i: Int) {
        if i == bandCount - 1 {
            // The top band is a shelf, so it also covers the treble between 2.4 and 15 kHz.
            filters[i].setHighShelf(sampleRate: sampleRate, freqHz: min(Self.trebleShelfHz, sampleRate * 0.4),
                                    q: 0.6, gainDb: currentDb[i])
        } else {
            filters[i].setPeaking(sampleRate: sampleRate, freqHz: min(Double(EqBands.freqsHz[i]), sampleRate * 0.45),
                                  q: 0.9, gainDb: currentDb[i])
        }
    }

    private func advanceSpatial(_ config: DspConfig) -> Bool {
        let target = config.spatial8dEnabled ? 1.0 : 0.0
        if wet == 0 && target == 1 { phase = 0 } // always start in front of the listener
        _ = glide(&wet, to: target, snap: 0.001)
        depth += (min(max(config.spatial8dDepth, 0), 1) - depth) * smoothing
        return wet > 0
    }

    /// Places the sound on a circle around the head. The ear facing away hears it quieter, slightly
    /// later and duller, and sound behind the listener is duller in both ears.
    private func rotate(_ l: inout Double, _ r: inout Double) {
        let mid = (l + r) * 0.5
        let side = (l - r) * 0.5 * (1 - 0.6 * depth)
        delayLine[delayPos] = mid

        let pan = sin(phase) * depth // -1 left ... 1 right
        let behind = max(-cos(phase), 0) * depth
        let angle = (pan * 0.88 + 1) * Double.pi / 4
        let root2 = 2.0.squareRoot()

        var outL = delayed(pan > 0 ? pan * maxDelay : 0) * cos(angle) * root2 + side
        var outR = delayed(pan < 0 ? -pan * maxDelay : 0) * sin(angle) * root2 - side
        delayPos = (delayPos + 1) & delayMask

        lowLeft += (outL - lowLeft) * earLowPass
        lowRight += (outR - lowRight) * earLowPass
        let dullL = min(max(pan, 0) * 0.6 + behind * 0.35, 0.8)
        let dullR = min(max(-pan, 0) * 0.6 + behind * 0.35, 0.8)
        outL += (lowLeft - outL) * dullL
        outR += (lowRight - outR) * dullR

        l += (outL - l) * wet
        r += (outR - r) * wet
    }

    private func delayed(_ delay: Double) -> Double {
        let whole = Int(delay)
        let frac = delay - Double(whole)
        let a = delayLine[(delayPos - whole) & delayMask]
        let b = delayLine[(delayPos - whole - 1) & delayMask]
        return a + (b - a) * frac
    }

    /// Turns both channels down together the moment one would exceed full scale, then recovers.
    private func limit(_ l: inout Double, _ r: inout Double) {
        let peak = max(abs(l), abs(r))
        if peak * limiterGain > 1 {
            limiterGain = 1 / peak
        } else if limiterGain < 1 {
            limiterGain += (1 - limiterGain) * limiterRelease
            if limiterGain > 0.9999 { limiterGain = 1 }
            if peak * limiterGain > 1 { limiterGain = 1 / peak }
        }
        l *= limiterGain
        r *= limiterGain
    }
}
