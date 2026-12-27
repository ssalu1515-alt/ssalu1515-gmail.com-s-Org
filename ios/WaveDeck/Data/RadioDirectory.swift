import Foundation

struct RadioStation: Codable, Equatable, Identifiable, Hashable {
    var id: String
    var name: String
    var country = ""
    var countryCode = ""
    var language = ""
    var tags = ""
    var streamUrl: String
    var faviconUrl = ""
    var codec = "MP3"
    var bitrateKbps = 128

    var detail: String {
        [country, "\(codec) \(bitrateKbps)k"].filter { !$0.isEmpty }.joined(separator: " · ")
    }
}

enum RadioCategory: String, CaseIterable, Identifiable {
    case trending = "Trending", saudi = "Saudi Arabia", music = "Music", news = "News", sports = "Sports"
    case quran = "Quran / Faith", entertainment = "Pop / Talk", favorites = "Favorites", recent = "Recent"

    var id: String { rawValue }

    var tag: String? {
        switch self {
        case .music: return "music"
        case .news: return "news"
        case .sports: return "sport"
        case .quran: return "islam"
        case .entertainment: return "pop"
        default: return nil
        }
    }

    var countryCode: String? { self == .saudi ? "SA" : nil }
}

/// The open Radio Browser directory, across its mirrors.
enum RadioDirectory {
    private static let mirrors = ["de1", "fr1", "nl1", "at1"].map { "https://\($0).api.radio-browser.info" }
    static let userAgent = "WaveDeck-iOS/1.0 (Car Audio & Radio)"

    struct Failure: LocalizedError {
        let errorDescription: String?
    }

    static func path(query: String = "", tag: String? = nil, countryCode: String? = nil) -> String {
        let name = query.trimmingCharacters(in: .whitespacesAndNewlines)
        if name.isEmpty && tag == nil && countryCode == nil { return "/json/stations/topclick/50" }
        var parts = URLComponents()
        parts.path = "/json/stations/search"
        var items = [("hidebroken", "true"), ("order", "clickcount"), ("reverse", "true"), ("limit", "50")]
        if !name.isEmpty { items.append(("name", name)) }
        if let countryCode { items.append(("countrycode", countryCode)) }
        if let tag { items.append(("tag", tag)) }
        parts.queryItems = items.map { URLQueryItem(name: $0.0, value: $0.1) }
        // URLComponents leaves "+" alone, but servers read it as a space.
        return (parts.string ?? "").replacingOccurrences(of: "+", with: "%2B")
    }

    static func fetch(query: String = "", tag: String? = nil, countryCode: String? = nil) async throws -> [RadioStation] {
        let path = path(query: query, tag: tag, countryCode: countryCode)
        var lastError: Error = Failure(errorDescription: "The radio directory can't be reached.")
        for mirror in mirrors {
            guard let url = URL(string: mirror + path) else { continue }
            var request = URLRequest(url: url, timeoutInterval: 6)
            request.setValue(userAgent, forHTTPHeaderField: "User-Agent")
            do {
                let (data, response) = try await URLSession.shared.data(for: request)
                guard (response as? HTTPURLResponse)?.statusCode == 200 else { continue }
                return parse(data)
            } catch {
                if Task.isCancelled { throw CancellationError() }
                lastError = error
            }
        }
        throw lastError
    }

    static func parse(_ data: Data) -> [RadioStation] {
        guard let rows = (try? JSONSerialization.jsonObject(with: data)) as? [[String: Any]] else { return [] }
        var seen = Set<String>()
        return rows.compactMap { row in
            func text(_ key: String) -> String {
                ((row[key] as? String) ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
            }
            let stream = text("url_resolved").isEmpty ? text("url") : text("url_resolved")
            guard let url = URL(string: stream), ["http", "https"].contains(url.scheme?.lowercased() ?? ""),
                  url.host != nil, seen.insert(stream).inserted else { return nil }
            let bitrate = (row["bitrate"] as? Int) ?? 128
            return RadioStation(
                id: text("stationuuid").isEmpty ? stream : text("stationuuid"),
                name: text("name").isEmpty ? "Live Radio Station" : text("name"),
                country: text("country"), countryCode: text("countrycode"), language: text("language"),
                tags: text("tags"), streamUrl: stream, faviconUrl: text("favicon"),
                codec: text("codec").isEmpty ? "MP3" : text("codec"),
                bitrateKbps: bitrate > 0 ? bitrate : 128)
        }
    }

    /// Tells the directory a station was played, which is how it ranks stations.
    static func registerClick(_ stationId: String) async {
        guard UUID(uuidString: stationId) != nil, let url = URL(string: "\(mirrors[0])/json/url/\(stationId)") else { return }
        var request = URLRequest(url: url, timeoutInterval: 4)
        request.setValue(userAgent, forHTTPHeaderField: "User-Agent")
        _ = try? await URLSession.shared.data(for: request)
    }
}

enum FmRegion: String, Codable, CaseIterable, Identifiable {
    case europe = "EU / Global", saudi = "Saudi Arabia", americas = "US / Americas", japan = "Japan"

    var id: String { rawValue }
    var range: ClosedRange<Double> {
        switch self {
        case .europe, .saudi: return 87.5...108.0
        case .americas: return 87.9...107.9
        case .japan: return 76.0...95.0
        }
    }
    var step: Double { self == .americas ? 0.2 : 0.1 }
    var countryCode: String? {
        switch self {
        case .europe: return nil
        case .saudi: return "SA"
        case .americas: return "US"
        case .japan: return "JP"
        }
    }

    func snap(_ mhz: Double) -> Double {
        let inRange = min(max(mhz, range.lowerBound), range.upperBound)
        let steps = ((inRange - range.lowerBound) / step).rounded()
        return min(((range.lowerBound + steps * step) * 10).rounded() / 10, range.upperBound)
    }

    /// iPhones have no FM receiver, so each dial position plays a real internet station.
    func station(at mhz: Double, in pool: [RadioStation]) -> RadioStation? {
        guard !pool.isEmpty else { return nil }
        let index = max(Int(((mhz - range.lowerBound) / step).rounded()), 0)
        return pool[index % pool.count]
    }
}
