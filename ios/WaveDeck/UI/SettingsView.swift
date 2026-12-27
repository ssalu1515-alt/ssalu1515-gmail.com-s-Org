import SwiftUI

struct SettingsView: View {
    @EnvironmentObject private var model: AppModel
    @EnvironmentObject private var cloud: WaveDeckCloud
    @Environment(\.dismiss) private var dismiss
    @State private var confirmDelete = false
    @State private var isBusy = false

    private var version: String { Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "" }

    var body: some View {
        NavigationStack {
            Form {
                account
                Section("Appearance") {
                    Picker("Theme", selection: $model.saved.theme) {
                        ForEach(AppTheme.allCases) { Text($0.rawValue).tag($0) }
                    }
                    Toggle("Keep the screen on while playing", isOn: $model.saved.keepAwake)
                }
                Section {
                    Menu {
                        ForEach([15, 30, 45, 60, 90], id: \.self) { minutes in
                            Button("\(minutes) minutes") { model.setSleepTimer(minutes: minutes) }
                        }
                        if model.sleepAt != nil { Button("Turn off", role: .destructive) { model.setSleepTimer(minutes: nil) } }
                    } label: {
                        HStack {
                            Text("Sleep timer")
                            Spacer()
                            if let sleepAt = model.sleepAt { Text(sleepAt, style: .time) } else { Text("Off") }
                        }
                    }
                } footer: {
                    Text("Pauses radio and music at the chosen time. It doesn't pause Cloud apps.")
                }
                Section {
                    Link("Privacy policy", destination: URL(string: "https://ssalu1515-alt.github.io/wavedeck-releases/privacy-policy/")!)
                    LabeledContent("Version", value: version)
                }
            }
            .navigationTitle("Settings")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { ToolbarItem(placement: .confirmationAction) { Button("Done") { dismiss() } } }
            .alert("WaveDeck", isPresented: Binding(get: { model.message != nil }, set: { if !$0 { model.message = nil } })) {
                Button("OK", role: .cancel) {}
            } message: {
                Text(model.message ?? "")
            }
        }
    }

    @ViewBuilder private var account: some View {
        Section {
            if let user = cloud.user {
                VStack(alignment: .leading, spacing: 2) {
                    Text(user.name).font(.headline)
                    Text(user.email).font(.subheadline).foregroundStyle(.secondary)
                }
                Button("Sign out") { run { await cloud.signOut() } }
                Button("Delete account", role: .destructive) { confirmDelete = true }
                    .confirmationDialog("Delete your WaveDeck account?", isPresented: $confirmDelete, titleVisibility: .visible) {
                        Button("Delete account", role: .destructive) { run { await model.deleteAccount() } }
                    } message: {
                        Text("This permanently deletes the account and its preset backup, on Android too. Presets on this iPhone stay.")
                    }
            } else {
                Button("Continue with Google") { run { await model.signIn() } }
            }
        } header: {
            Text("Account")
        } footer: {
            Text(cloud.user == nil ? "Optional. Backs up your equalizer presets and shares them with WaveDeck on Android."
                 : "Your equalizer presets are backed up to this account.")
        }
        .disabled(isBusy)
    }

    private func run(_ work: @escaping () async -> Void) {
        isBusy = true
        Task {
            await work()
            isBusy = false
        }
    }
}
