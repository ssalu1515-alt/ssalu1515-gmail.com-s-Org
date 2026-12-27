import Foundation

enum EqBands {
    static let freqsHz = [60, 150, 400, 1000, 2400, 15000]
    static let minLevelMb = -1500
    static let maxLevelMb = 1500

    static func label(_ hz: Int) -> String {
        if hz < 1000 { return "\(hz) Hz" }
        return hz % 1000 == 0 ? "\(hz / 1000) kHz" : String(format: "%.1f kHz", Double(hz) / 1000)
    }
}

enum SpeakerProfile: String, Codable, CaseIterable, Identifiable {
    case balanced = "BALANCED"
    case oldLowSpeaker = "OLD_LOW_SPEAKER"
    case goodHifi = "GOOD_HIFI"
    case carCabin = "CAR_CABIN"

    var id: String { rawValue }

    var label: String {
        switch self {
        case .balanced: return "Standard"
        case .oldLowSpeaker: return "Old / Low Speaker"
        case .goodHifi: return "Hi-Fi / Good Speaker"
        case .carCabin: return "Car Cabin"
        }
    }

    var bassCap: Int {
        switch self {
        case .balanced, .goodHifi: return 1000
        case .oldLowSpeaker: return 650
        case .carCabin: return 900
        }
    }

    /// Extra level per band, in the order of `EqBands.freqsHz`.
    var offsetsMb: [Int] {
        switch self {
        case .balanced: return [0, 0, 0, 0, 0, 0]
        case .oldLowSpeaker: return [-220, 320, 140, 140, 260, 80]
        case .goodHifi: return [220, 110, -40, -40, 120, 240]
        case .carCabin: return [140, 180, 40, 40, 120, 60]
        }
    }
}

enum EqPreset: String, Codable, CaseIterable, Identifiable {
    case flat = "FLAT", carClean = "CAR_CLEAN", oldSpeakerPro = "OLD_SPEAKER_PRO", deepBass = "DEEP_BASS"
    case hifiStudio = "HIFI_STUDIO", carBass = "CAR_BASS", clubDance = "CLUB_DANCE", vocal = "VOCAL"
    case highway = "HIGHWAY", acoustic = "ACOUSTIC", rockLive = "ROCK_LIVE", rnbSoul = "RNB_SOUL"
    case loungeNight = "LOUNGE_NIGHT", podcastNews = "PODCAST_NEWS", bassBooster = "BASS_BOOSTER"
    case bassReducer = "BASS_REDUCER", classical = "CLASSICAL", dance = "DANCE", electronic = "ELECTRONIC"
    case hipHop = "HIP_HOP", jazz = "JAZZ", latin = "LATIN", piano = "PIANO", pop = "POP"
    case trebleBooster = "TREBLE_BOOSTER", trebleReducer = "TREBLE_REDUCER", custom = "CUSTOM"

    var id: String { rawValue }

    private var info: (label: String, ratios: [Double]) {
        switch self {
        case .flat: return ("Flat", [0, 0, 0, 0, 0, 0])
        case .carClean: return ("Car Clean", [0.18, 0.11, -0.01, -0.17, -0.36, -0.60])
        case .oldSpeakerPro: return ("Old Speaker Fix", [-0.12, 0.34, 0.48, 0.37, 0.43, 0.16])
        case .deepBass: return ("Deep Bass", [0.84, 0.64, 0.30, -0.04, 0.10, 0.28])
        case .hifiStudio: return ("Hi-Fi Studio", [0.36, 0.24, 0.14, 0.09, 0.22, 0.46])
        case .carBass: return ("Car Bass", [0.68, 0.46, 0.17, -0.08, 0.11, 0.38])
        case .clubDance: return ("Club & EDM", [0.72, 0.50, 0.17, -0.14, 0.19, 0.54])
        case .vocal: return ("Vocal", [-0.25, 0, 0.31, 0.57, 0.51, 0.18])
        case .highway: return ("Highway", [0.46, 0.27, 0.25, 0.37, 0.47, 0.42])
        case .acoustic: return ("Acoustic", [0.34, 0.26, 0.20, 0.17, 0.26, 0.26])
        case .rockLive: return ("Rock & Live", [0.44, 0.29, 0.08, -0.10, 0.23, 0.48])
        case .rnbSoul: return ("R&B & Warm", [0.58, 0.43, 0.27, 0.14, 0.17, 0.24])
        case .loungeNight: return ("Night / Soft", [0.32, 0.28, 0.20, 0.12, 0.08, -0.12])
        case .podcastNews: return ("Voice & FM", [-0.34, -0.14, 0.21, 0.58, 0.54, 0.12])
        case .bassBooster: return ("Bass Booster", [0.45, 0.34, 0.12, 0, 0, 0])
        case .bassReducer: return ("Bass Reducer", [-0.45, -0.34, -0.12, 0, 0, 0])
        case .classical: return ("Classical", [0.32, 0.22, -0.08, -0.08, 0, 0.26])
        case .dance: return ("Dance", [0.30, 0.42, 0.18, 0, 0.14, 0.26])
        case .electronic: return ("Electronic", [0.30, 0.24, 0, -0.12, 0.10, 0.34])
        case .hipHop: return ("Hip-Hop", [0.36, 0.26, 0.06, -0.06, 0.08, 0.20])
        case .jazz: return ("Jazz", [0.26, 0.18, 0.10, -0.10, 0, 0.26])
        case .latin: return ("Latin", [0.30, 0.16, 0, -0.08, -0.06, 0.32])
        case .piano: return ("Piano", [0.16, 0.10, 0, 0.14, 0.20, 0.24])
        case .pop: return ("Pop", [-0.08, 0, 0.14, 0.28, 0.22, -0.06])
        case .trebleBooster: return ("Treble Booster", [0, 0, 0, 0.08, 0.26, 0.45])
        case .trebleReducer: return ("Treble Reducer", [0, 0, 0, -0.08, -0.26, -0.45])
        case .custom: return ("Custom", [])
        }
    }

    var label: String { info.label }

    var levelsMb: [Int]? {
        let ratios = info.ratios
        return ratios.isEmpty ? nil : ratios.map { Int(($0 * Double(EqBands.maxLevelMb)).rounded()) }
    }
}

/// A named curve the user saved. The JSON matches the Android app, so both share one cloud backup.
struct CustomEqPreset: Codable, Equatable, Identifiable {
    var id: String
    var name: String
    var bandLevelsMb: [Int]
    var bassBoost = 200
    var warmth = 0
    var clarity = 0
    var virtualizer = 0
    var loudnessMb = 0
    var profile = SpeakerProfile.balanced

    enum CodingKeys: String, CodingKey {
        case id, name
        case bandLevelsMb = "bands", bassBoost = "bass", warmth, clarity
        case virtualizer = "virt", loudnessMb = "loud", profile
    }

    init(id: String, name: String, bandLevelsMb: [Int]) {
        self.id = id
        self.name = name
        self.bandLevelsMb = bandLevelsMb
    }

    init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: CodingKeys.self)
        id = try c.decode(String.self, forKey: .id)
        name = try c.decode(String.self, forKey: .name)
        bandLevelsMb = (try? c.decode([Int].self, forKey: .bandLevelsMb)) ?? []
        bassBoost = (try? c.decode(Int.self, forKey: .bassBoost)) ?? 200
        warmth = (try? c.decode(Int.self, forKey: .warmth)) ?? 0
        clarity = (try? c.decode(Int.self, forKey: .clarity)) ?? 0
        virtualizer = (try? c.decode(Int.self, forKey: .virtualizer)) ?? 0
        loudnessMb = (try? c.decode(Int.self, forKey: .loudnessMb)) ?? 0
        profile = (try? c.decode(SpeakerProfile.self, forKey: .profile)) ?? .balanced
    }

    /// Reads a backup; malformed entries are skipped, never trusted.
    static func decodeList(_ data: Data) -> [CustomEqPreset] {
        struct Lossy: Decodable {
            let value: CustomEqPreset?
            init(from decoder: Decoder) throws { value = try? CustomEqPreset(from: decoder) }
        }
        let rows = (try? JSONDecoder().decode([Lossy].self, from: data)) ?? []
        return rows.compactMap(\.value).filter {
            !$0.id.isEmpty && !$0.name.isEmpty && $0.bandLevelsMb.count == EqBands.freqsHz.count
        }
    }

    static func uniqueName(_ base: String, in presets: [CustomEqPreset]) -> String {
        let trimmed = base.trimmingCharacters(in: .whitespaces)
        let stem = trimmed.isEmpty ? "Custom Preset" : trimmed
        func taken(_ name: String) -> Bool {
            presets.contains { $0.name.caseInsensitiveCompare(name) == .orderedSame }
        }
        if !taken(stem) { return stem }
        var n = 2
        while taken("\(stem) (\(n))") { n += 1 }
        return "\(stem) (\(n))"
    }

    /// Keeps every local preset and adds the backed-up ones this phone doesn't have.
    static func merge(local: [CustomEqPreset], cloud: [CustomEqPreset]) -> [CustomEqPreset] {
        var merged = local
        for var preset in cloud where !merged.contains(where: { $0.id == preset.id }) {
            preset.name = uniqueName(preset.name, in: merged)
            merged.append(preset)
        }
        return merged
    }
}

struct SoundSettings: Codable, Equatable {
    var eqEnabled = true
    var preset = EqPreset.carClean
    var customPresetId: String?
    var bandLevelsMb = EqPreset.carClean.levelsMb ?? []
    var bassBoost = 200
    var loudnessMb = 0
    var virtualizer = 0
    var warmth = 0
    var clarity = 0
    var profile = SpeakerProfile.balanced
    var antiWhine = true
    var bassGuard = true
    var spatial8d = false
    var spatial8dPeriodSec = 10
    var spatial8dDepthPct = 80

    /// Turned down slightly, as on Android, so car AUX inputs stay clean.
    var outputVolume: Float { antiWhine || profile == .oldLowSpeaker || (bassGuard && bassBoost >= 600) ? 0.82 : 1 }

    /// What the audio engine plays, after profile, warmth, clarity, Bass Guard and Anti-Whine.
    var dsp: DspConfig {
        var config = DspConfig()
        config.bandLevelsMb = EqBands.freqsHz.indices.map(effectiveLevelMb)
        config.bassStrength = eqEnabled ? min(bassBoost, bassGuard ? profile.bassCap : 1000) : 0
        // Never any extra gain while Anti-Whine is on.
        config.loudnessGainMb = eqEnabled && !antiWhine ? min(max(loudnessMb, 0), 1000) : 0
        config.widenStrength = eqEnabled ? min(max(virtualizer, 0), 1000) : 0
        config.spatial8dEnabled = spatial8d
        config.spatial8dPeriodSec = Double(spatial8dPeriodSec)
        config.spatial8dDepth = Double(spatial8dDepthPct) / 100
        return config
    }

    private func effectiveLevelMb(_ i: Int) -> Int {
        let hz = EqBands.freqsHz[i]
        var level = 0
        if eqEnabled {
            level = (i < bandLevelsMb.count ? bandLevelsMb[i] : 0) + profile.offsetsMb[i]
            if hz <= 95 {
                level += Int((Double(warmth) * (profile == .oldLowSpeaker ? 0.8 : 2.4)).rounded())
            } else if hz <= 380 {
                level += Int((Double(warmth) * 4.5).rounded())
            }
            if hz >= 700 {
                let amount = hz < 2400 ? 3.5 : (hz <= 6500 ? 4.5 : 3.4)
                level += Int((Double(clarity) * amount).rounded())
            }
            if bassGuard && hz <= 95 {
                let ceiling = profile == .oldLowSpeaker ? 450 : 950
                if level > ceiling { level = ceiling + Int((Double(level - ceiling) * 0.35).rounded()) }
                if profile == .oldLowSpeaker && bassBoost >= 500 {
                    level -= Int((Double(bassBoost - 500) * 0.3).rounded())
                }
            }
        }
        // Cuts car AUX and FM alternator whine and hiss (3-14 kHz).
        if antiWhine && hz >= 2400 { level = min(level - 350, -250) }
        return min(max(level, EqBands.minLevelMb), EqBands.maxLevelMb)
    }
}
