import AudioToolbox
import AVFoundation

/// Something that decodes sound into the ring until it ends or is replaced.
protocol PcmSource: AnyObject {
    func start()
    func stop()
}

/// A song stored on the iPhone.
final class FileSource: PcmSource {
    private let file: AVAudioFile
    private let ring: PcmRing
    private let token: Int
    let duration: Double

    init(url: URL, startAt seconds: Double, ring: PcmRing) throws {
        file = try AVAudioFile(forReading: url)
        duration = Double(file.length) / file.fileFormat.sampleRate
        file.framePosition = min(max(AVAudioFramePosition(seconds * file.processingFormat.sampleRate), 0), file.length)
        self.ring = ring
        token = ring.begin()
    }

    func start() {
        let (file, ring, token) = (file, ring, token)
        let thread = Thread {
            Self.decode(file, into: ring, token: token)
            ring.finish(token)
        }
        thread.qualityOfService = .userInitiated
        thread.start()
    }

    func stop() { _ = ring.begin() }

    private static func decode(_ file: AVAudioFile, into ring: PcmRing, token: Int) {
        guard let converter = AVAudioConverter.toOutput(from: file.processingFormat) else { return }
        while true {
            guard let out = AVAudioPCMBuffer(pcmFormat: AudioOutput.format, frameCapacity: 8192) else { return }
            var error: NSError?
            let status = converter.convert(to: out, error: &error) { _, inputStatus in
                guard file.framePosition < file.length,
                      let input = AVAudioPCMBuffer(pcmFormat: file.processingFormat, frameCapacity: 4096),
                      (try? file.read(into: input)) != nil, input.frameLength > 0 else {
                    inputStatus.pointee = .endOfStream
                    return nil
                }
                inputStatus.pointee = .haveData
                return input
            }
            if out.frameLength > 0 && !ring.write(out, token: token) { return }
            if status == .endOfStream || status == .error { return }
        }
    }
}

/// Splits song titles out of a radio stream ("ICY" metadata).
struct IcyDemuxer {
    let interval: Int
    private var untilMeta: Int
    private var metaLeft = -1 // -1: not inside a metadata block
    private var meta = Data()

    init(interval: Int) {
        self.interval = interval
        untilMeta = interval
    }

    /// Returns the sound in `data` and the newest title, if one arrived.
    mutating func feed(_ data: Data) -> (audio: Data, title: String?) {
        var audio = Data(capacity: data.count)
        var title: String?
        var i = data.startIndex
        while i < data.endIndex {
            if metaLeft >= 0 {
                let n = min(metaLeft, data.endIndex - i)
                meta.append(data[i..<i + n])
                metaLeft -= n
                i += n
                if metaLeft == 0 {
                    title = Self.title(in: meta) ?? title
                    meta.removeAll()
                    metaLeft = -1
                    untilMeta = interval
                }
            } else if untilMeta == 0 {
                metaLeft = Int(data[i]) * 16
                i += 1
                if metaLeft == 0 {
                    metaLeft = -1
                    untilMeta = interval
                }
            } else {
                let n = min(untilMeta, data.endIndex - i)
                audio.append(data[i..<i + n])
                untilMeta -= n
                i += n
            }
        }
        return (audio, title)
    }

    static func title(in block: Data) -> String? {
        let text = String(data: block, encoding: .utf8) ?? String(data: block, encoding: .isoLatin1) ?? ""
        guard let start = text.range(of: "StreamTitle='"),
              let end = text.range(of: "';", range: start.upperBound..<text.endIndex) else { return nil }
        let title = text[start.upperBound..<end.lowerBound].trimmingCharacters(in: .whitespacesAndNewlines)
        return title.isEmpty ? nil : title
    }
}

/// Live MP3 and AAC radio. Reconnects by itself when a station drops the connection.
final class StreamSource: NSObject, PcmSource, URLSessionDataDelegate {
    enum Event {
        case title(String)
        /// Not MP3 or AAC (HLS playlists, for example): the system player should take over.
        case unsupported
        case failed(String)
    }

    private static let maxRetries = 4

    private let url: URL
    private let ring: PcmRing
    private let token: Int
    private let onEvent: (Event) -> Void
    private let queue = OperationQueue()
    // Everything below is used only on `queue`.
    private var session: URLSession?
    private var stream: AudioFileStreamID?
    private var converter: AVAudioConverter?
    private var inputFormat: AVAudioFormat?
    private var icy: IcyDemuxer?
    private var retries = 0
    private var stopped = false

    init(url: URL, ring: PcmRing, onEvent: @escaping (Event) -> Void) {
        self.url = url
        self.ring = ring
        self.onEvent = onEvent
        token = ring.begin()
        super.init()
        queue.maxConcurrentOperationCount = 1
        queue.qualityOfService = .userInitiated
    }

    func start() { queue.addOperation { self.connect() } }

    func stop() {
        _ = ring.begin() // frees a write that is waiting for room
        queue.addOperation { self.shutDown() }
    }

    private func shutDown() {
        stopped = true
        session?.invalidateAndCancel()
        session = nil
        closeDecoder()
    }

    private func closeDecoder() {
        if let stream { AudioFileStreamClose(stream) }
        stream = nil
        converter = nil
        inputFormat = nil
        icy = nil
    }

    private func connect() {
        guard !stopped else { return }
        closeDecoder()
        session?.invalidateAndCancel()
        let settings = URLSessionConfiguration.default
        settings.timeoutIntervalForRequest = 12
        settings.timeoutIntervalForResource = .infinity
        settings.requestCachePolicy = .reloadIgnoringLocalCacheData
        settings.urlCache = nil
        let session = URLSession(configuration: settings, delegate: self, delegateQueue: queue)
        self.session = session
        var request = URLRequest(url: url)
        request.setValue(RadioDirectory.userAgent, forHTTPHeaderField: "User-Agent")
        request.setValue("1", forHTTPHeaderField: "Icy-MetaData")
        session.dataTask(with: request).resume()
    }

    private func give(_ event: Event) {
        guard !stopped else { return }
        shutDown()
        onEvent(event)
    }

    // MARK: - URLSessionDataDelegate

    func urlSession(_ session: URLSession, dataTask: URLSessionDataTask, didReceive response: URLResponse,
                    completionHandler: @escaping (URLSession.ResponseDisposition) -> Void) {
        guard session === self.session, let http = response as? HTTPURLResponse else {
            completionHandler(.cancel)
            return
        }
        guard (200..<300).contains(http.statusCode) else {
            completionHandler(.cancel) // didComplete tries again
            return
        }
        let type = (http.value(forHTTPHeaderField: "Content-Type") ?? "").lowercased()
        if ["mpegurl", "scpls", "ogg", "opus", "flac", "video", "text/"].contains(where: type.contains) {
            completionHandler(.cancel)
            give(.unsupported)
            return
        }
        if let interval = Int(http.value(forHTTPHeaderField: "icy-metaint") ?? ""), interval > 0 {
            icy = IcyDemuxer(interval: interval)
        }
        let hint = type.contains("aac") ? kAudioFileAAC_ADTSType : (type.contains("mpeg") ? kAudioFileMP3Type : 0)
        let me = Unmanaged.passUnretained(self).toOpaque()
        let status = AudioFileStreamOpen(me, { context, stream, property, _ in
            guard property == kAudioFileStreamProperty_ReadyToProducePackets else { return }
            Unmanaged<StreamSource>.fromOpaque(context).takeUnretainedValue().prepareConverter(stream)
        }, { context, byteCount, packetCount, bytes, packets in
            Unmanaged<StreamSource>.fromOpaque(context).takeUnretainedValue()
                .decode(bytes, byteCount: Int(byteCount), packetCount: Int(packetCount), packets: packets)
        }, hint, &stream)
        if status == noErr {
            completionHandler(.allow)
        } else {
            completionHandler(.cancel)
            give(.unsupported)
        }
    }

    func urlSession(_ session: URLSession, dataTask: URLSessionDataTask, didReceive data: Data) {
        guard session === self.session, let stream else { return }
        var sound = data
        if icy != nil {
            let split = icy!.feed(data)
            sound = split.audio
            if let title = split.title { onEvent(.title(title)) }
        }
        guard !sound.isEmpty else { return }
        let status = sound.withUnsafeBytes {
            AudioFileStreamParseBytes(stream, UInt32($0.count), $0.baseAddress, [])
        }
        if status != noErr && converter == nil { give(.unsupported) }
    }

    func urlSession(_ session: URLSession, task: URLSessionTask, didCompleteWithError error: Error?) {
        guard session === self.session, !stopped else { return }
        retries += 1
        if retries > Self.maxRetries {
            give(.failed(error?.localizedDescription ?? "This station isn't answering."))
        } else {
            // Between tries the queue is free, so stop() still works at once.
            DispatchQueue.global().asyncAfter(deadline: .now() + Double(retries)) { [weak self] in
                guard let self else { return }
                self.queue.addOperation { self.connect() }
            }
        }
    }

    // MARK: - Decoding

    private func prepareConverter(_ stream: AudioFileStreamID) {
        var format = AudioStreamBasicDescription()
        var size = UInt32(MemoryLayout<AudioStreamBasicDescription>.size)
        guard AudioFileStreamGetProperty(stream, kAudioFileStreamProperty_DataFormat, &size, &format) == noErr else { return }

        // AAC+ also lists its plain-AAC core; the richest entry gives full treble and stereo.
        var listSize: UInt32 = 0
        if AudioFileStreamGetPropertyInfo(stream, kAudioFileStreamProperty_FormatList, &listSize, nil) == noErr {
            let itemSize = MemoryLayout<AudioFormatListItem>.stride
            var items = [AudioFormatListItem](repeating: AudioFormatListItem(), count: Int(listSize) / itemSize)
            if !items.isEmpty,
               AudioFileStreamGetProperty(stream, kAudioFileStreamProperty_FormatList, &listSize, &items) == noErr,
               let best = items.map(\.mASBD).max(by: {
                   ($0.mSampleRate, $0.mChannelsPerFrame) < ($1.mSampleRate, $1.mChannelsPerFrame)
               }), best.mSampleRate > 0 {
                format = best
            }
        }
        guard let input = AVAudioFormat(streamDescription: &format) else { return }
        inputFormat = input
        converter = AVAudioConverter.toOutput(from: input)
    }

    private func decode(_ bytes: UnsafeRawPointer, byteCount: Int, packetCount: Int,
                        packets: UnsafeMutablePointer<AudioStreamPacketDescription>?) {
        guard let converter, let inputFormat, let packets, packetCount > 0 else { return }
        let list = UnsafeBufferPointer(start: packets, count: packetCount)
        let largest = Int(list.map(\.mDataByteSize).max() ?? 0)
        guard largest > 0 else { return }
        let input = AVAudioCompressedBuffer(format: inputFormat, packetCapacity: AVAudioPacketCount(packetCount),
                                            maximumPacketSize: largest)
        var used = 0
        for (i, packet) in list.enumerated() {
            let size = Int(packet.mDataByteSize)
            memcpy(input.data + used, bytes + Int(packet.mStartOffset), size)
            input.packetDescriptions?[i] = AudioStreamPacketDescription(
                mStartOffset: Int64(used), mVariableFramesInPacket: 0, mDataByteSize: UInt32(size))
            used += size
        }
        input.byteLength = UInt32(used)
        input.packetCount = AVAudioPacketCount(packetCount)

        var given = false
        while let out = AVAudioPCMBuffer(pcmFormat: AudioOutput.format, frameCapacity: 8192) {
            var error: NSError?
            let status = converter.convert(to: out, error: &error) { _, inputStatus in
                if given {
                    inputStatus.pointee = .noDataNow
                    return nil
                }
                given = true
                inputStatus.pointee = .haveData
                return input
            }
            if out.frameLength > 0 {
                retries = 0
                if !ring.write(out, token: token) { return }
            }
            if status != .haveData { return }
        }
    }
}
