import AuthenticationServices
import CryptoKit
import Foundation
import Security
import UIKit

struct CloudUser: Codable, Equatable {
    var id: String
    var name: String
    var email: String
}

struct CloudError: LocalizedError {
    var status = 0
    let errorDescription: String?
}

/// WaveDeck accounts on Supabase: Google sign-in in the system browser sheet (OAuth with PKCE) and
/// one row of EQ presets per user. The same accounts and backup as the Android app.
@MainActor
final class WaveDeckCloud: NSObject, ObservableObject, ASWebAuthenticationPresentationContextProviding {
    private struct Session: Codable {
        var accessToken: String
        var refreshToken: String
        var expiresAt: Date
        var user: CloudUser
    }

    static let callbackScheme = "com.aistudio.wavedeck.fmxrqt"

    @Published private(set) var user: CloudUser?
    private var session: Session?
    private var webSession: ASWebAuthenticationSession?
    private var refreshing: Task<Session, Error>?
    private let baseUrl: String
    private let key: String

    override init() {
        let info = Bundle.main.infoDictionary
        baseUrl = (info?["SupabaseURL"] as? String ?? "").trimmingCharacters(in: CharacterSet(charactersIn: "/ "))
        key = (info?["SupabasePublishableKey"] as? String ?? "").trimmingCharacters(in: .whitespaces)
        super.init()
        if isConfigured, let data = Keychain.read(), let saved = try? JSONDecoder().decode(Session.self, from: data) {
            session = saved
            user = saved.user
        }
    }

    /// Only the public key may ever be in the app; secret keys are refused.
    var isConfigured: Bool { baseUrl.hasPrefix("https://") && key.hasPrefix("sb_publishable_") }

    func signInWithGoogle() async throws {
        guard isConfigured else { throw CloudError(errorDescription: "Sign-in isn't set up in this build.") }
        let verifier = Self.newVerifier()
        var parts = URLComponents(string: baseUrl + "/auth/v1/authorize")!
        parts.queryItems = [
            URLQueryItem(name: "provider", value: "google"),
            URLQueryItem(name: "redirect_to", value: "\(Self.callbackScheme)://auth-callback"),
            URLQueryItem(name: "code_challenge", value: Self.challenge(for: verifier)),
            URLQueryItem(name: "code_challenge_method", value: "s256"),
        ]
        let authUrl = parts.url!
        let callback: URL = try await withCheckedThrowingContinuation { continuation in
            let web = ASWebAuthenticationSession(url: authUrl, callbackURLScheme: Self.callbackScheme) { url, error in
                if let url {
                    continuation.resume(returning: url)
                } else {
                    let cancelled = (error as? ASWebAuthenticationSessionError)?.code == .canceledLogin
                    continuation.resume(throwing: cancelled ? CancellationError()
                        : CloudError(errorDescription: "Google sign-in failed. Please try again."))
                }
            }
            web.presentationContextProvider = self
            webSession = web
            if !web.start() {
                continuation.resume(throwing: CloudError(errorDescription: "Google sign-in couldn't open."))
            }
        }
        webSession = nil
        let items = URLComponents(url: callback, resolvingAgainstBaseURL: false)?.queryItems
        guard let code = items?.first(where: { $0.name == "code" })?.value, !code.isEmpty else {
            throw CloudError(errorDescription: "Google sign-in was cancelled or timed out.")
        }
        let body = try JSONSerialization.data(withJSONObject: ["auth_code": code, "code_verifier": verifier])
        setSession(try Self.parseToken(await request("POST", "/auth/v1/token?grant_type=pkce", body: body)))
    }

    /// Signs out of this phone. Always works, even offline.
    func signOut() async {
        let token = session?.accessToken
        setSession(nil)
        if let token { _ = try? await request("POST", "/auth/v1/logout?scope=local", token: token) }
    }

    /// Permanently deletes the account; the database removes its EQ backup with it.
    func deleteAccount() async throws {
        _ = try await authed("POST", "/rest/v1/rpc/delete_my_account", body: Data("{}".utf8))
        setSession(nil)
    }

    func fetchPresets() async throws -> [CustomEqPreset] {
        let data = try await authed("GET", "/rest/v1/eq_presets?select=presets")
        let rows = (try? JSONSerialization.jsonObject(with: data)) as? [[String: Any]]
        guard let presets = rows?.first?["presets"], JSONSerialization.isValidJSONObject(presets) else { return [] }
        return CustomEqPreset.decodeList(try JSONSerialization.data(withJSONObject: presets))
    }

    func savePresets(_ presets: [CustomEqPreset]) async throws {
        let list = try JSONSerialization.jsonObject(with: JSONEncoder().encode(presets))
        let row: [String: Any] = ["presets": list, "updated_at": ISO8601DateFormatter().string(from: Date())]
        _ = try await authed("POST", "/rest/v1/eq_presets?on_conflict=user_id",
                             body: JSONSerialization.data(withJSONObject: row),
                             prefer: "resolution=merge-duplicates,return=minimal")
    }

    // MARK: - Requests

    private func authed(_ method: String, _ path: String, body: Data? = nil, prefer: String? = nil) async throws -> Data {
        try await request(method, path, body: body, token: freshToken(), prefer: prefer)
    }

    private func freshToken() async throws -> String {
        guard let current = session else { throw CloudError(errorDescription: "You're not signed in.") }
        if current.expiresAt > Date().addingTimeInterval(60) { return current.accessToken }
        if let refreshing { return try await refreshing.value.accessToken }
        let task = Task { () throws -> Session in
            let body = try JSONSerialization.data(withJSONObject: ["refresh_token": current.refreshToken])
            return try Self.parseToken(await request("POST", "/auth/v1/token?grant_type=refresh_token", body: body))
        }
        refreshing = task
        defer { refreshing = nil }
        do {
            let renewed = try await task.value
            guard session?.refreshToken == current.refreshToken else { // signed out meanwhile
                throw CloudError(errorDescription: "You're not signed in.")
            }
            setSession(renewed)
            return renewed.accessToken
        } catch let error as CloudError {
            // Being offline or a server fault must not sign the user out; a refusal does.
            if [400, 401, 403].contains(error.status) { setSession(nil) }
            throw error
        }
    }

    private func request(_ method: String, _ path: String, body: Data? = nil, token: String? = nil,
                         prefer: String? = nil) async throws -> Data {
        guard let url = URL(string: baseUrl + path) else { throw CloudError(errorDescription: "Bad address.") }
        var request = URLRequest(url: url, timeoutInterval: 15)
        request.httpMethod = method
        request.httpBody = body
        request.setValue(key, forHTTPHeaderField: "apikey")
        if let token { request.setValue("Bearer \(token)", forHTTPHeaderField: "Authorization") }
        if let prefer { request.setValue(prefer, forHTTPHeaderField: "Prefer") }
        if body != nil { request.setValue("application/json", forHTTPHeaderField: "Content-Type") }
        let (data, response) = try await URLSession.shared.data(for: request)
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        guard (200..<300).contains(status) else {
            let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any]
            let message = ["msg", "message", "error_description", "error"].compactMap { json?[$0] as? String }.first
            throw CloudError(status: status, errorDescription: message ?? "Server error \(status).")
        }
        return data
    }

    private func setSession(_ value: Session?) {
        session = value
        user = value?.user
        Keychain.write(value.flatMap { try? JSONEncoder().encode($0) })
    }

    private static func parseToken(_ data: Data) throws -> Session {
        guard let json = (try? JSONSerialization.jsonObject(with: data)) as? [String: Any],
              let access = json["access_token"] as? String, let refresh = json["refresh_token"] as? String,
              let user = json["user"] as? [String: Any], let id = user["id"] as? String else {
            throw CloudError(errorDescription: "Unexpected sign-in reply.")
        }
        let email = user["email"] as? String ?? ""
        let meta = user["user_metadata"] as? [String: Any]
        let name = (meta?["full_name"] as? String) ?? (meta?["name"] as? String) ?? ""
        return Session(accessToken: access, refreshToken: refresh,
                       expiresAt: Date().addingTimeInterval((json["expires_in"] as? Double) ?? 3600),
                       user: CloudUser(id: id, name: name.isEmpty ? String(email.prefix { $0 != "@" }) : name, email: email))
    }

    // MARK: - PKCE

    nonisolated static func newVerifier() -> String {
        base64Url(SymmetricKey(size: .init(bitCount: 384)).withUnsafeBytes { Data($0) })
    }

    nonisolated static func challenge(for verifier: String) -> String {
        base64Url(Data(SHA256.hash(data: Data(verifier.utf8))))
    }

    private nonisolated static func base64Url(_ data: Data) -> String {
        data.base64EncodedString().replacingOccurrences(of: "+", with: "-")
            .replacingOccurrences(of: "/", with: "_").replacingOccurrences(of: "=", with: "")
    }

    func presentationAnchor(for session: ASWebAuthenticationSession) -> ASPresentationAnchor {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        return scenes.flatMap(\.windows).first(where: \.isKeyWindow) ?? ASPresentationAnchor()
    }
}

/// The sign-in session, kept in the iPhone's Keychain.
private enum Keychain {
    private static let query: [String: Any] = [
        kSecClass as String: kSecClassGenericPassword,
        kSecAttrService as String: "WaveDeck",
        kSecAttrAccount as String: "supabase_session",
    ]

    static func read() -> Data? {
        var item: CFTypeRef?
        let search = query.merging([kSecReturnData as String: true]) { $1 }
        return SecItemCopyMatching(search as CFDictionary, &item) == errSecSuccess ? item as? Data : nil
    }

    static func write(_ data: Data?) {
        SecItemDelete(query as CFDictionary)
        guard let data else { return }
        let entry = query.merging([
            kSecValueData as String: data,
            kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly,
        ]) { $1 }
        SecItemAdd(entry as CFDictionary, nil)
    }
}
