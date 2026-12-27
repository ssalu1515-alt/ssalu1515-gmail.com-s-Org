import SwiftUI

@main
struct WaveDeckApp: App {
    @StateObject private var model = AppModel()
    @Environment(\.scenePhase) private var phase

    var body: some Scene {
        WindowGroup {
            RootView(player: model.player)
                .environmentObject(model)
                .environmentObject(model.player)
                .environmentObject(model.cloud)
        }
        .onChange(of: phase) { next in
            if next == .active { Task { await model.restoreBackup() } } else { model.saveNow() }
        }
    }
}
