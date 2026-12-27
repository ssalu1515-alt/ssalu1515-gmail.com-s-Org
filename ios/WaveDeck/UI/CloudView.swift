import AVFoundation
import SwiftUI
import WebKit

/// One web player that keeps going while you use the rest of WaveDeck.
@MainActor
final class WebPlayer: NSObject, ObservableObject, WKNavigationDelegate, WKUIDelegate, WKScriptMessageHandler {
    @Published private(set) var app: WebApp?
    @Published private(set) var isLoading = false
    @Published private(set) var failure: String?
    var willPlay: () -> Void = {}
    private(set) var webView: WKWebView?

    private static let playWatcher = """
    document.addEventListener('playing', function () {
      window.webkit.messageHandlers.wavedeck.postMessage('playing');
    }, true);
    """

    /// Breaks the link WebKit keeps to its message handler, which would otherwise leak this object.
    private final class Relay: NSObject, WKScriptMessageHandler {
        weak var target: WebPlayer?
        func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) {
            target?.userContentController(controller, didReceive: message)
        }
    }

    func open(_ next: WebApp) {
        guard let url = URL(string: next.url) else { return }
        if next != app {
            close()
            let relay = Relay()
            relay.target = self
            let config = WKWebViewConfiguration()
            config.allowsInlineMediaPlayback = true
            config.mediaTypesRequiringUserActionForPlayback = []
            config.userContentController.add(relay, name: "wavedeck")
            config.userContentController.addUserScript(
                WKUserScript(source: Self.playWatcher, injectionTime: .atDocumentStart, forMainFrameOnly: false))
            let view = WKWebView(frame: .zero, configuration: config)
            view.navigationDelegate = self
            view.uiDelegate = self
            view.allowsBackForwardNavigationGestures = true
            webView = view
            app = next
            try? AVAudioSession.sharedInstance().setCategory(.playback)
        }
        failure = nil
        webView?.load(URLRequest(url: url))
    }

    func close() {
        webView?.pauseAllMediaPlayback(completionHandler: nil)
        webView?.stopLoading()
        webView = nil
        app = nil
        isLoading = false
        failure = nil
    }

    func pause() { webView?.pauseAllMediaPlayback(completionHandler: nil) }
    func back() { webView?.goBack() }
    func reload() {
        failure = nil
        if webView?.url == nil, let app { open(app) } else { webView?.reload() }
    }

    func userContentController(_ controller: WKUserContentController, didReceive message: WKScriptMessage) { willPlay() }

    func webView(_ webView: WKWebView, decidePolicyFor action: WKNavigationAction,
                 decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
        // Stay in WaveDeck instead of jumping to the YouTube or Spotify app.
        let scheme = action.request.url?.scheme?.lowercased() ?? ""
        decisionHandler(["http", "https", "about", "blob", "data"].contains(scheme) ? .allow : .cancel)
    }

    func webView(_ webView: WKWebView, createWebViewWith configuration: WKWebViewConfiguration,
                 for action: WKNavigationAction, windowFeatures: WKWindowFeatures) -> WKWebView? {
        if action.targetFrame == nil { webView.load(action.request) }
        return nil
    }

    func webView(_ webView: WKWebView, didStartProvisionalNavigation navigation: WKNavigation!) { isLoading = true }
    func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) { isLoading = false }
    func webView(_ webView: WKWebView, didFail navigation: WKNavigation!, withError error: Error) { fail(error) }
    func webView(_ webView: WKWebView, didFailProvisionalNavigation navigation: WKNavigation!, withError error: Error) { fail(error) }
    func webViewWebContentProcessDidTerminate(_ webView: WKWebView) { webView.reload() }

    private func fail(_ error: Error) {
        isLoading = false
        let code = (error as NSError).code
        if code != NSURLErrorCancelled && code != 102 { failure = error.localizedDescription }
    }
}

private struct WebContainer: UIViewRepresentable {
    let webView: WKWebView
    func makeUIView(context: Context) -> WKWebView { webView }
    func updateUIView(_ view: WKWebView, context: Context) {}
}

struct CloudView: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.palette) private var palette
    @ObservedObject var web: WebPlayer
    @State private var adding = false

    var body: some View {
        if let app = web.app, let view = web.webView {
            VStack(spacing: 0) {
                HStack(spacing: 0) {
                    icon("chevron.left", "Back", web.back)
                    icon("arrow.clockwise", "Reload", web.reload)
                    Spacer()
                    Text(app.name).font(.body(16, .semibold)).foregroundStyle(palette.text).lineLimit(1)
                    Spacer()
                    if web.isLoading { ProgressView().frame(width: 44, height: 44) } else { Color.clear.frame(width: 44, height: 44) }
                    icon("xmark", "Close \(app.name)", web.close)
                }
                .padding(.horizontal, 8)
                if let failure = web.failure {
                    VStack(spacing: 12) {
                        Text("\(app.name) didn't open").font(.body(17, .semibold)).foregroundStyle(palette.text)
                        Note(failure)
                        Button("Try again", action: web.reload).font(.body(16, .semibold)).frame(minHeight: 44)
                    }
                    .padding(24)
                    .frame(maxHeight: .infinity)
                } else {
                    WebContainer(webView: view).id(app.id)
                }
            }
        } else {
            Page(title: "Cloud") {
                ForEach(WebApp.builtIn + model.saved.webApps) { row($0) }
                Button { adding = true } label: {
                    Label("Add a web app", systemImage: "plus").font(.body(16, .semibold)).foregroundStyle(palette.wave)
                        .frame(maxWidth: .infinity, minHeight: 50)
                        .background(palette.waveSoft, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
                }
                .buttonStyle(.plain)
                Note("These are the services' own websites. WaveDeck's equalizer doesn't reach them on iPhone yet.")
            }
            .sheet(isPresented: $adding) {
                AddWebApp().environment(\.palette, palette).tint(palette.accent)
            }
        }
    }

    private func row(_ app: WebApp) -> some View {
        HStack(spacing: 0) {
            Button { web.open(app) } label: {
                HStack(spacing: 14) {
                    Text(String(app.name.prefix(1))).font(.display(20)).foregroundStyle(.white)
                        .frame(width: 48, height: 48)
                        .background(Color(hex: app.colorHex), in: RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(app.name).font(.body(16, .semibold)).foregroundStyle(palette.text)
                        Text(app.detail).font(.body(13)).foregroundStyle(palette.secondary)
                    }
                    Spacer(minLength: 0)
                    if !app.isCustom { Image(systemName: "chevron.right").foregroundStyle(palette.secondary) }
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            if app.isCustom {
                Button { model.saved.webApps.removeAll { $0.id == app.id } } label: {
                    Image(systemName: "trash").foregroundStyle(palette.secondary).frame(width: 44, height: 44)
                }
                .accessibilityLabel("Remove \(app.name)")
            }
        }
        .padding(12)
        .background(palette.card, in: RoundedRectangle(cornerRadius: 20, style: .continuous))
    }

    private func icon(_ name: String, _ label: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: name).font(.system(size: 17, weight: .semibold)).foregroundStyle(palette.text)
                .frame(width: 44, height: 44)
        }
        .accessibilityLabel(label)
    }
}

private struct AddWebApp: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.dismiss) private var dismiss
    @State private var name = ""
    @State private var address = ""

    private var url: URL? {
        let text = address.trimmingCharacters(in: .whitespaces)
        let full = text.contains("://") ? text : "https://" + text
        guard let url = URL(string: full), ["http", "https"].contains(url.scheme ?? ""),
              url.host?.contains(".") == true else { return nil }
        return url
    }

    var body: some View {
        NavigationStack {
            Form {
                TextField("Name", text: $name)
                TextField("Web address, like deezer.com", text: $address)
                    .keyboardType(.URL).textInputAutocapitalization(.never).autocorrectionDisabled()
            }
            .navigationTitle("Add a web app")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) { Button("Cancel") { dismiss() } }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Add") {
                        guard let url else { return }
                        let title = name.trimmingCharacters(in: .whitespaces)
                        model.saved.webApps.append(WebApp(id: UUID().uuidString, name: title.isEmpty ? url.host ?? "Web app" : title,
                                                          url: url.absoluteString, isCustom: true))
                        dismiss()
                    }
                    .disabled(url == nil)
                }
            }
        }
        .presentationDetents([.medium])
    }
}
