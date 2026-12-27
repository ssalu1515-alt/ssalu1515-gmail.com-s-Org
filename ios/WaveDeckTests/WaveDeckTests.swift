import AVFoundation
import XCTest
@testable import WaveDeck

final class DspTests: XCTestCase {
    private let rate = 48_000.0

    private func run(_ config: DspConfig, hz: Double, amplitude: Double = 0.05, seconds: Double = 1,
                     rate: Double = 48_000) -> (left: [Float], right: [Float]) {
        let frames = Int(rate * seconds)
        var left = (0..<frames).map { Float(sin(2 * .pi * hz * Double($0) / rate) * amplitude) }
        var right = left
        left.withUnsafeMutableBufferPointer { l in
            right.withUnsafeMutableBufferPointer { r in
                DspCore(sampleRate: rate).process(left: l.baseAddress!, right: r.baseAddress!, frames: frames, config: config)
            }
        }
        return (left, right)
    }

    private func gainDb(_ config: DspConfig, hz: Double) -> Double {
        let out = run(config, hz: hz).left.dropFirst(24_000)
        let power = out.reduce(0.0) { $0 + Double($1) * Double($1) } / Double(out.count)
        return 20 * log10((power * 2).squareRoot() / 0.05)
    }

    func testEachBandBoostsItsOwnFrequency() {
        for (i, hz) in EqBands.freqsHz.enumerated() {
            var config = DspConfig()
            config.bandLevelsMb[i] = 1000
            XCTAssertEqual(gainDb(config, hz: Double(hz)), 10, accuracy: 1, "\(hz) Hz")
        }
        var bass = DspConfig()
        bass.bandLevelsMb[0] = 1000
        XCTAssertEqual(gainDb(bass, hz: 5000), 0, accuracy: 0.2)
    }

    func testFlatChangesNothing() {
        XCTAssertEqual(gainDb(DspConfig(), hz: 1000), 0, accuracy: 0.01)
    }

    func testFullBoostNeverClips() {
        var config = DspConfig()
        config.bandLevelsMb = [Int](repeating: 1500, count: 6)
        config.bassStrength = 1000
        config.loudnessGainMb = 1000
        config.widenStrength = 1000
        config.spatial8dEnabled = true
        config.spatial8dDepth = 1
        for rate in [22_050.0, 44_100, 48_000] {
            let out = run(config, hz: 100, amplitude: 0.95, rate: rate)
            XCTAssertTrue((out.left + out.right).allSatisfy { $0.isFinite && abs($0) <= 1.0001 })
        }
    }

    func testSpatialMovesRightThenLeft() {
        var config = DspConfig()
        config.spatial8dEnabled = true
        config.spatial8dPeriodSec = 4
        config.spatial8dDepth = 1
        let out = run(config, hz: 500, amplitude: 0.3, seconds: 4)
        func energy(_ side: [Float], at second: Double) -> Double {
            side[Int(second * rate)..<Int(second * rate) + 4800].reduce(0) { $0 + Double($1) * Double($1) }
        }
        XCTAssertGreaterThan(energy(out.right, at: 1), energy(out.left, at: 1) * 4)
        XCTAssertGreaterThan(energy(out.left, at: 3), energy(out.right, at: 3) * 4)
    }

    func testDefaultSoundMatchesAndroid() {
        let sound = SoundSettings()
        XCTAssertTrue(sound.antiWhine)
        XCTAssertEqual(sound.preset, .carClean)
        // Car Clean with Anti-Whine: treble bands are cut a further 3.5 dB.
        XCTAssertEqual(sound.dsp.bandLevelsMb, [270, 165, -15, -255, -890, -1250])
        var loud = sound
        loud.loudnessMb = 800
        XCTAssertEqual(loud.dsp.loudnessGainMb, 0, "Anti-Whine must never add loudness")
        loud.antiWhine = false
        XCTAssertEqual(loud.dsp.loudnessGainMb, 800)
    }
}

final class DataTests: XCTestCase {
    func testPresetsShareAndroidsBackupFormat() throws {
        let android = #"[{"id":"custom_1","name":"Mine","bands":[100,200,0,0,0,-300],"bass":400,"warmth":10,"clarity":20,"virt":30,"loud":40,"profile":"CAR_CABIN"},{"name":"broken"}]"#
        let presets = CustomEqPreset.decodeList(Data(android.utf8))
        XCTAssertEqual(presets.count, 1)
        XCTAssertEqual(presets[0].profile, .carCabin)
        XCTAssertEqual(presets[0].bassBoost, 400)
        let rows = try XCTUnwrap(JSONSerialization.jsonObject(with: JSONEncoder().encode(presets)) as? [[String: Any]])
        XCTAssertEqual(Set(rows[0].keys), ["id", "name", "bands", "bass", "warmth", "clarity", "virt", "loud", "profile"])
    }

    func testMergeKeepsLocalAndRenamesClashes() {
        let mine = CustomEqPreset(id: "a", name: "Car", bandLevelsMb: [0, 0, 0, 0, 0, 0])
        let other = CustomEqPreset(id: "b", name: "car", bandLevelsMb: [1, 0, 0, 0, 0, 0])
        XCTAssertEqual(CustomEqPreset.merge(local: [mine], cloud: [mine, other]).map(\.name), ["Car", "car (2)"])
    }

    func testOldSavesKeepNewDefaults() throws {
        let old = Data(#"{"frequency":101.9,"sound":{"warmth":40}}"#.utf8)
        let state = try XCTUnwrap(SavedState.decode(old))
        XCTAssertEqual(state.frequency, 101.9)
        XCTAssertEqual(state.sound.warmth, 40)
        XCTAssertEqual(state.sound.preset, .carClean)
    }

    func testDirectoryPathsAndParsing() {
        XCTAssertEqual(RadioDirectory.path(), "/json/stations/topclick/50")
        XCTAssertTrue(RadioDirectory.path(query: "a&b +c").contains("name=a%26b%20%2Bc"))
        let json = #"[{"stationuuid":"1","name":" One ","url_resolved":"http://a.com/s","bitrate":0},{"url":"http://a.com/s"},{"url":"file:///x"}]"#
        let stations = RadioDirectory.parse(Data(json.utf8))
        XCTAssertEqual(stations.map(\.name), ["One"])
        XCTAssertEqual(stations[0].bitrateKbps, 128)
    }

    func testDialSnapsToTheRegion() {
        XCTAssertEqual(FmRegion.europe.snap(98.14), 98.1)
        XCTAssertEqual(FmRegion.americas.snap(98.04), 98.1)
        XCTAssertEqual(FmRegion.japan.snap(120), 95.0)
    }

    func testPkceChallenge() {
        // Example from RFC 7636.
        XCTAssertEqual(WaveDeckCloud.challenge(for: "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"),
                       "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM")
        XCTAssertEqual(WaveDeckCloud.newVerifier().count, 64)
    }

    func testIcyTitlesAreTakenOutOfTheSound() {
        var demuxer = IcyDemuxer(interval: 4)
        let text = "StreamTitle='Artist - It's on';"
        var meta = Data(text.utf8)
        meta.append(Data(count: 48 - meta.count))
        let stream = Data([1, 2, 3, 4, 3]) + meta + Data([5, 6, 7, 8, 0, 9])
        var sound = Data()
        var title: String?
        for byte in stream { // worst case: one byte at a time
            let part = demuxer.feed(Data([byte]))
            sound += part.audio
            title = part.title ?? title
        }
        XCTAssertEqual(sound, Data([1, 2, 3, 4, 5, 6, 7, 8, 9]))
        XCTAssertEqual(title, "Artist - It's on")
    }
}

final class PlaybackTests: XCTestCase {
    /// Reads decoded sound as the audio thread would, and returns its loudest sample.
    private func peak(of ring: PcmRing, seconds: Double, timeout: Double) -> Float {
        var left = [Float](repeating: 0, count: 4800)
        var right = left
        var peak: Float = 0
        let deadline = Date().addingTimeInterval(timeout)
        while ring.status.framesPlayed < Int(seconds * 48_000), Date() < deadline {
            ring.read(left: &left, right: &right, frames: 4800)
            peak = max(peak, left.map(abs).max() ?? 0, right.map(abs).max() ?? 0)
            Thread.sleep(forTimeInterval: 0.01)
        }
        return peak
    }

    func testEveryBuiltInSongDecodes() throws {
        for song in Library.builtIn {
            let url = try XCTUnwrap(song.url, "\(song.fileName) is missing from the app")
            if song.isVideo { continue }
            let ring = PcmRing(sampleRate: 48_000, seconds: 10)
            let source = try FileSource(url: url, startAt: 1, ring: ring)
            XCTAssertGreaterThan(source.duration, 5)
            source.start()
            XCTAssertGreaterThan(peak(of: ring, seconds: 1, timeout: 10), 0.01, song.title)
            source.stop()
        }
    }

    /// Real stations, so this checks the whole path: directory, connection, decoder.
    func testLiveStationsDecode() async throws {
        let stations = try await RadioDirectory.fetch()
        XCTAssertGreaterThan(stations.count, 10)
        var results: [String] = []
        var played = Set<String>()
        for codec in ["MP3", "AAC", "AAC+"] {
            for station in stations.filter({ $0.codec == codec && !$0.streamUrl.contains(".m3u8") }).prefix(3) {
                let ring = PcmRing(sampleRate: 48_000, seconds: 10)
                let source = StreamSource(url: try XCTUnwrap(URL(string: station.streamUrl)), ring: ring) { _ in }
                source.start()
                let loudest = peak(of: ring, seconds: 2, timeout: 10)
                source.stop()
                results.append("\(codec) \(station.name): \(loudest)")
                if loudest > 0.01 { played.insert(codec) }
            }
        }
        print("LIVE STATIONS\n" + results.joined(separator: "\n"))
        XCTAssertTrue(played.contains("MP3"), results.joined(separator: "; "))
        XCTAssertTrue(played.contains("AAC") || played.contains("AAC+"), results.joined(separator: "; "))
    }
}
