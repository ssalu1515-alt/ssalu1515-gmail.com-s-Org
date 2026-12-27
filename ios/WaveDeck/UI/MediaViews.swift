import AVKit
import SwiftUI
import UniformTypeIdentifiers

struct TrackRow: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.palette) private var palette
    let track: Track
    let isCurrent: Bool
    let action: () -> Void
    @State private var confirmDelete = false

    var body: some View {
        HStack(spacing: 12) {
            Button(action: action) {
                HStack(spacing: 12) {
                    Image(uiImage: .artwork(track.artwork)).resizable().scaledToFill().frame(width: 52, height: 52)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .accessibilityHidden(true)
                    VStack(alignment: .leading, spacing: 3) {
                        Text(track.title).font(.body(16)).foregroundStyle(isCurrent ? palette.accent : palette.text)
                        Text(track.genre.isEmpty ? track.artist : "\(track.artist) · \(track.genre)")
                            .font(.body(13)).foregroundStyle(palette.secondary)
                    }
                    .lineLimit(1)
                    Spacer(minLength: 0)
                    if isCurrent { Image(systemName: "speaker.wave.2.fill").foregroundStyle(palette.accent).accessibilityLabel("Current") }
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            if !track.isBuiltIn {
                Button { confirmDelete = true } label: {
                    Image(systemName: "trash").foregroundStyle(palette.secondary).frame(width: 44, height: 44)
                }
                .accessibilityLabel("Delete \(track.title)")
                .confirmationDialog("Delete \"\(track.title)\" from WaveDeck?", isPresented: $confirmDelete, titleVisibility: .visible) {
                    Button("Delete", role: .destructive) { model.remove(track) }
                } message: {
                    Text("WaveDeck's copy is deleted. Your original file stays where it is.")
                }
            }
        }
    }
}

private struct AddButton: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.palette) private var palette
    let title: String
    let types: [UTType]
    let isVideo: Bool
    @State private var picking = false

    var body: some View {
        Button { picking = true } label: {
            Label(title, systemImage: "plus").font(.body(16)).foregroundStyle(palette.wave)
                .frame(maxWidth: .infinity, minHeight: 50)
                .background(palette.waveSoft, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        }
        .buttonStyle(.plain)
        .fileImporter(isPresented: $picking, allowedContentTypes: types, allowsMultipleSelection: true) { result in
            if case .success(let urls) = result { Task { await model.add(urls, isVideo: isVideo) } }
        }
    }
}

struct MusicView: View {
    @EnvironmentObject private var model: AppModel
    @EnvironmentObject private var player: Player

    var body: some View {
        Page(title: "Audio") {
            AddButton(title: "Add songs from Files", types: [.audio], isVideo: false)
            ForEach(model.songs) { song in
                TrackRow(track: song, isCurrent: player.item == .track(song)) { player.play(song, in: model.songs) }
            }
        }
    }
}

struct VideoLibraryView: View {
    @EnvironmentObject private var model: AppModel
    @EnvironmentObject private var player: Player
    @State private var open: Track?

    var body: some View {
        Page(title: "Video") {
            AddButton(title: "Add videos from Files", types: [.movie], isVideo: true)
            ForEach(model.videos) { video in
                TrackRow(track: video, isCurrent: false) {
                    player.pause()
                    open = video
                }
            }
        }
        .fullScreenCover(item: $open) { VideoScreen(video: $0) }
    }
}

/// Apple's player controls. (SwiftUI's own VideoPlayer needs an Xcode-only module.)
private struct PlayerView: UIViewControllerRepresentable {
    let player: AVPlayer

    func makeUIViewController(context: Context) -> AVPlayerViewController {
        let controller = AVPlayerViewController()
        controller.player = player
        return controller
    }

    func updateUIViewController(_ controller: AVPlayerViewController, context: Context) {}
}

private struct VideoScreen: View {
    @Environment(\.dismiss) private var dismiss
    let video: Track
    @State private var player = AVPlayer()

    var body: some View {
        VStack(spacing: 0) {
            HStack(spacing: 8) {
                Button { dismiss() } label: {
                    Image(systemName: "xmark").font(.system(size: 17, weight: .bold)).foregroundStyle(.white)
                        .frame(width: 44, height: 44)
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Close video")
                Text(video.title).font(.body(16)).foregroundStyle(.white).lineLimit(1)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 8)
            PlayerView(player: player).ignoresSafeArea(edges: .bottom)
        }
        .background(Color.black.ignoresSafeArea())
        .onAppear {
            try? AVAudioSession.sharedInstance().setCategory(.playback)
            try? AVAudioSession.sharedInstance().setActive(true)
            if let url = video.url { player.replaceCurrentItem(with: AVPlayerItem(url: url)) }
            player.play()
        }
        .onDisappear { player.pause() }
    }
}
