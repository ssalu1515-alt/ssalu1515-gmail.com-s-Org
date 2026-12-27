import SwiftUI
import UIKit

enum AppTab: String, CaseIterable, Identifiable {
    case tuner = "Tuner", radio = "Radio", audio = "Audio", video = "Video", cloud = "Cloud", eq = "EQ"

    var id: String { rawValue }
    var icon: String {
        switch self {
        case .tuner: return "radio"
        case .radio: return "globe"
        case .audio: return "music.note"
        case .video: return "play.rectangle"
        case .cloud: return "cloud"
        case .eq: return "slider.vertical.3"
        }
    }
}

struct RootView: View {
    @EnvironmentObject private var model: AppModel
    @ObservedObject var player: Player
    @State private var tab = AppTab.tuner
    @State private var showSettings = false
    @StateObject private var web = WebPlayer()

    var body: some View {
        let palette = model.saved.theme.palette
        VStack(spacing: 0) {
            Group {
                switch tab {
                case .tuner: TunerView()
                case .radio: RadioView()
                case .audio: MusicView()
                case .video: VideoLibraryView()
                case .cloud: CloudView(web: web)
                case .eq: EqualizerView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .overlay(alignment: .topTrailing) {
                if !(tab == .cloud && web.app != nil) {
                    Button { showSettings = true } label: {
                        Image(systemName: "gearshape.fill").font(.system(size: 18))
                            .foregroundStyle(palette.text)
                            .frame(width: 44, height: 44)
                            .background(palette.raised, in: Circle())
                    }
                    .accessibilityLabel("Settings and account")
                    .padding(.trailing, 16)
                    .padding(.top, 6)
                }
            }
            if player.item != nil { MiniPlayer() }
            tabBar(palette)
        }
        .background(palette.background.ignoresSafeArea())
        .environment(\.palette, palette)
        .tint(palette.accent)
        .preferredColorScheme(model.saved.theme == .light ? .light : .dark)
        .sheet(isPresented: $showSettings) {
            SettingsView().environment(\.palette, palette).tint(palette.accent)
                .preferredColorScheme(model.saved.theme == .light ? .light : .dark)
        }
        .alert("WaveDeck", isPresented: Binding(get: { model.message != nil && !showSettings },
                                                set: { if !$0 { model.message = nil } })) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(model.message ?? "")
        }
        .onAppear {
            player.willPlay = { [weak web = web] in web?.pause() }
            web.willPlay = { [weak player = player] in player?.pause() }
            UIApplication.shared.isIdleTimerDisabled = model.saved.keepAwake && player.isActive
        }
        .onChange(of: player.isActive) { UIApplication.shared.isIdleTimerDisabled = model.saved.keepAwake && $0 }
    }

    private func tabBar(_ palette: Palette) -> some View {
        HStack(spacing: 0) {
            ForEach(AppTab.allCases) { item in
                Button { tab = item } label: {
                    VStack(spacing: 4) {
                        Image(systemName: item.icon).font(.system(size: 19, weight: .medium)).frame(height: 24)
                        Text(item.rawValue).font(.body(11, .medium)).lineLimit(1).minimumScaleFactor(0.8)
                    }
                    .foregroundStyle(tab == item ? palette.accent : palette.secondary)
                    .frame(maxWidth: .infinity, minHeight: 52)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(tab == item ? .isSelected : [])
            }
        }
        .padding(.horizontal, 6)
        .padding(.top, 4)
        .background(palette.card.ignoresSafeArea(edges: .bottom))
    }
}

struct Artwork: View {
    @EnvironmentObject private var player: Player
    @Environment(\.palette) private var palette
    let size: CGFloat

    var body: some View {
        Group {
            switch player.item {
            case .track(let track): Image(track.artwork).resizable().scaledToFill()
            case .station(let station): StationIcon(station: station)
            case nil: palette.raised
            }
        }
        .frame(width: size, height: size)
        .clipShape(RoundedRectangle(cornerRadius: size / 5, style: .continuous))
        .accessibilityHidden(true)
    }
}

struct PlayButton: View {
    @EnvironmentObject private var player: Player
    @Environment(\.palette) private var palette
    let size: CGFloat

    var body: some View {
        Button { player.toggle() } label: {
            Group {
                if player.status == .loading {
                    ProgressView().tint(palette.onAccent)
                } else {
                    Image(systemName: player.isActive ? "pause.fill" : "play.fill").font(.system(size: size * 0.4))
                }
            }
            .foregroundStyle(palette.onAccent)
            .frame(width: size, height: size)
            .background(palette.accent, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(player.isActive ? "Pause" : "Play")
    }
}

struct MiniPlayer: View {
    @EnvironmentObject private var player: Player
    @Environment(\.palette) private var palette
    @State private var showPlayer = false

    var body: some View {
        HStack(spacing: 12) {
            Button { showPlayer = true } label: {
                HStack(spacing: 12) {
                    Artwork(size: 44)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(player.title).font(.body(15, .semibold)).foregroundStyle(palette.text)
                        Text(player.subtitle).font(.body(13)).foregroundStyle(palette.secondary)
                    }
                    .lineLimit(1)
                    Spacer(minLength: 0)
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityHint("Opens the player")
            PlayButton(size: 44)
        }
        .padding(.horizontal, 14)
        .padding(.vertical, 8)
        .background(palette.raised)
        .sheet(isPresented: $showPlayer) {
            PlayerSheet().environment(\.palette, palette).tint(palette.accent)
        }
    }
}

struct PlayerSheet: View {
    @EnvironmentObject private var model: AppModel
    @EnvironmentObject private var player: Player
    @Environment(\.palette) private var palette
    @State private var dragging: Double?
    @State private var shuffle = false
    @State private var repeatOne = false

    var body: some View {
        VStack(spacing: 24) {
            Spacer(minLength: 0)
            Artwork(size: 260)
            VStack(spacing: 6) {
                Text(player.title).font(.display(24)).foregroundStyle(palette.text).lineLimit(2)
                Text(player.subtitle).font(.body(16)).foregroundStyle(palette.secondary).lineLimit(2)
            }
            .multilineTextAlignment(.center)
            if case .station(let station) = player.item {
                Button { model.toggleFavorite(station) } label: {
                    Label(model.isFavorite(station) ? "Saved" : "Save station",
                          systemImage: model.isFavorite(station) ? "heart.fill" : "heart").font(.body(16, .medium))
                        .frame(minHeight: 44)
                }
                if !player.equalizerActive { Note("The equalizer can't reach this station's stream format.") }
                PlayButton(size: 72)
            } else {
                scrubber
                HStack(spacing: 28) {
                    icon("shuffle", "Shuffle", on: shuffle) { shuffle.toggle(); player.shuffle = shuffle }
                    icon("backward.fill", "Previous", on: false) { player.skip(-1) }
                    PlayButton(size: 72)
                    icon("forward.fill", "Next", on: false) { player.skip(1) }
                    icon("repeat.1", "Repeat this song", on: repeatOne) { repeatOne.toggle(); player.repeatOne = repeatOne }
                }
            }
            Spacer(minLength: 0)
        }
        .padding(24)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(palette.background.ignoresSafeArea())
        .presentationDragIndicator(.visible)
        .onAppear {
            shuffle = player.shuffle
            repeatOne = player.repeatOne
        }
    }

    private var scrubber: some View {
        VStack(spacing: 4) {
            Slider(value: Binding(get: { dragging ?? player.position }, set: { dragging = $0 }),
                   in: 0...max(player.duration, 0.1)) { editing in
                if !editing, let target = dragging {
                    player.seek(to: target)
                    dragging = nil
                }
            }
            .accessibilityLabel("Position")
            HStack {
                Text(time(dragging ?? player.position))
                Spacer()
                Text(time(player.duration))
            }
            .font(.dial(12))
            .foregroundStyle(palette.secondary)
        }
    }

    private func icon(_ name: String, _ label: String, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: name).font(.system(size: 20)).foregroundStyle(on ? palette.accent : palette.text)
                .frame(width: 44, height: 44)
        }
        .accessibilityLabel(label)
        .accessibilityAddTraits(on ? .isSelected : [])
    }

    private func time(_ seconds: Double) -> String {
        let s = Int(seconds.isFinite ? seconds : 0)
        return String(format: "%d:%02d", s / 60, s % 60)
    }
}
