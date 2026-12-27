import SwiftUI

struct StationIcon: View {
    @Environment(\.palette) private var palette
    let station: RadioStation

    var body: some View {
        AsyncImage(url: station.faviconUrl.hasPrefix("https") ? URL(string: station.faviconUrl) : nil) { image in
            image.resizable().scaledToFit().background(.white)
        } placeholder: {
            ZStack {
                palette.waveSoft
                Image(systemName: "antenna.radiowaves.left.and.right").foregroundStyle(palette.wave)
            }
        }
    }
}

struct StationRow: View {
    @EnvironmentObject private var model: AppModel
    @EnvironmentObject private var player: Player
    @Environment(\.palette) private var palette
    let station: RadioStation

    var body: some View {
        let isCurrent = player.item == .station(station)
        HStack(spacing: 12) {
            Button { isCurrent && player.isActive ? player.pause() : model.play(station) } label: {
                HStack(spacing: 12) {
                    StationIcon(station: station).frame(width: 48, height: 48)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    VStack(alignment: .leading, spacing: 3) {
                        Text(station.name).font(.body(16, .semibold))
                            .foregroundStyle(isCurrent ? palette.accent : palette.text)
                        Text(station.detail).font(.body(13)).foregroundStyle(palette.secondary)
                    }
                    .lineLimit(1)
                    Spacer(minLength: 0)
                    if isCurrent && player.isActive {
                        Image(systemName: "speaker.wave.2.fill").foregroundStyle(palette.accent).accessibilityLabel("Playing")
                    }
                }
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            Button { model.toggleFavorite(station) } label: {
                Image(systemName: model.isFavorite(station) ? "heart.fill" : "heart")
                    .foregroundStyle(model.isFavorite(station) ? palette.bad : palette.secondary)
                    .frame(width: 44, height: 44)
            }
            .accessibilityLabel(model.isFavorite(station) ? "Remove from favorites" : "Add to favorites")
        }
    }
}

struct RadioView: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.palette) private var palette
    @State private var category = RadioCategory.trending
    @State private var query = ""
    @State private var stations: [RadioStation] = []
    @State private var isLoading = false
    @State private var failure: String?
    @State private var attempt = 0

    private var isLocal: Bool { category == .favorites || category == .recent }
    private var shown: [RadioStation] {
        switch category {
        case .favorites: return model.saved.favorites
        case .recent: return model.saved.recents
        default: return stations
        }
    }

    var body: some View {
        Page(title: "Radio") {
            HStack {
                Image(systemName: "magnifyingglass").foregroundStyle(palette.secondary)
                TextField("Search stations worldwide", text: $query)
                    .font(.body(16)).foregroundStyle(palette.text)
                    .autocorrectionDisabled().submitLabel(.search)
                if !query.isEmpty {
                    Button { query = "" } label: { Image(systemName: "xmark.circle.fill").foregroundStyle(palette.secondary) }
                        .accessibilityLabel("Clear search")
                }
            }
            .padding(.horizontal, 14).frame(minHeight: 48)
            .background(palette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(RadioCategory.allCases) { item in
                        Chip(title: item.rawValue, isOn: category == item) { category = item }
                    }
                }
            }
            if let failure, !isLocal, stations.isEmpty {
                Card {
                    Text("The station list didn't load").font(.body(16, .semibold)).foregroundStyle(palette.text)
                    Note(failure)
                    Button("Try again") { attempt += 1 }.font(.body(16, .semibold)).frame(minHeight: 44)
                }
            } else if isLoading && !isLocal && stations.isEmpty {
                ProgressView().frame(maxWidth: .infinity).padding(40)
            } else if shown.isEmpty {
                Note(category == .favorites ? "Tap the heart on a station to keep it here."
                     : category == .recent ? "Stations you play show up here." : "No stations match that search.")
            }
            ForEach(shown) { StationRow(station: $0) }
        }
        .task(id: "\(category.rawValue)|\(query)|\(attempt)") {
            guard !isLocal else { return }
            if !query.isEmpty {
                try? await Task.sleep(nanoseconds: 350_000_000)
                if Task.isCancelled { return }
            }
            isLoading = true
            failure = nil
            stations = []
            do {
                let found = try await RadioDirectory.fetch(query: query, tag: category.tag, countryCode: category.countryCode)
                guard !Task.isCancelled else { return }
                stations = found
            } catch {
                guard !Task.isCancelled else { return }
                failure = error.localizedDescription
            }
            isLoading = false
        }
    }
}

struct TunerView: View {
    @EnvironmentObject private var model: AppModel
    @EnvironmentObject private var player: Player
    @Environment(\.palette) private var palette
    @State private var failure: String?
    @State private var attempt = 0
    @State private var dragStart: Double?

    private var region: FmRegion { model.saved.region }
    private var station: RadioStation? { region.station(at: model.saved.frequency, in: model.tunerStations) }
    private var isPlayingHere: Bool {
        guard player.isActive, let station else { return false }
        return player.item == .station(station)
    }

    var body: some View {
        Page(title: "Tuner") {
            Card {
                Text(region.rawValue).font(.body(13, .semibold)).foregroundStyle(palette.accent)
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(String(format: "%.1f", model.saved.frequency)).font(.dial(64)).foregroundStyle(palette.accent)
                        .minimumScaleFactor(0.6).lineLimit(1)
                    Text("MHz").font(.dial(18)).foregroundStyle(palette.secondary)
                }
                .frame(maxWidth: .infinity)
                dial
                VStack(spacing: 4) {
                    Text(station?.name ?? (failure == nil ? "Finding stations…" : "Stations didn't load"))
                        .font(.body(17, .semibold)).foregroundStyle(palette.text)
                    Text(station?.detail ?? failure ?? " ").font(.body(13)).foregroundStyle(palette.secondary)
                }
                .lineLimit(1)
                .frame(maxWidth: .infinity)
                if failure != nil && model.tunerStations.isEmpty {
                    Button("Try again") { attempt += 1 }.font(.body(16, .semibold)).frame(maxWidth: .infinity, minHeight: 44)
                } else {
                    HStack(spacing: 20) {
                        step("chevron.left", "Tune down", by: -region.step)
                        Button(action: playOrPause) {
                            Label(isPlayingHere ? "Pause" : "Play", systemImage: isPlayingHere ? "pause.fill" : "play.fill")
                                .font(.body(17, .semibold)).foregroundStyle(palette.onAccent)
                                .frame(maxWidth: .infinity, minHeight: 56)
                                .background(palette.accent, in: Capsule())
                        }
                        .buttonStyle(.plain)
                        .disabled(station == nil)
                        step("chevron.right", "Tune up", by: region.step)
                    }
                }
            }
            Text("Presets").font(.display(20)).foregroundStyle(palette.text)
            LazyVGrid(columns: [GridItem(.adaptive(minimum: 100), spacing: 10)], spacing: 10) {
                ForEach(model.saved.dialPresets.indices, id: \.self) { i in preset(i) }
            }
            Note("Tap a preset to tune to it. Touch and hold to save the current frequency there.")
            Text("Region").font(.display(20)).foregroundStyle(palette.text)
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 8) {
                    ForEach(FmRegion.allCases) { item in
                        Chip(title: item.rawValue, isOn: region == item) {
                            guard item != region else { return }
                            model.tunerStations = []
                            model.saved.region = item
                            model.saved.frequency = item.snap(model.saved.frequency)
                        }
                    }
                }
            }
            Note("iPhones have no FM receiver, so each frequency plays a real internet station.")
        }
        .task(id: "\(region.rawValue)|\(attempt)") {
            guard model.tunerStations.isEmpty else { return }
            failure = nil
            do {
                let found = try await RadioDirectory.fetch(countryCode: region.countryCode)
                if !Task.isCancelled { model.tunerStations = found }
            } catch {
                if !Task.isCancelled { failure = error.localizedDescription }
            }
        }
    }

    private var dial: some View {
        Canvas { context, size in
            let spacing = 12.0
            let middle = size.width / 2
            let steps = Int(middle / spacing) + 1
            for offset in -steps...steps {
                let tenth = Int((model.saved.frequency * 10).rounded()) + offset
                let mhz = Double(tenth) / 10
                guard region.range.contains(mhz) else { continue }
                let height = tenth % 10 == 0 ? 44.0 : (tenth % 5 == 0 ? 30.0 : 18.0)
                let x = middle + Double(offset) * spacing
                context.fill(Path(CGRect(x: x - 1, y: size.height - height, width: 2, height: height)),
                             with: .color(tenth % 10 == 0 ? palette.wave : palette.secondary.opacity(0.5)))
            }
            context.fill(Path(roundedRect: CGRect(x: middle - 1.5, y: 0, width: 3, height: size.height), cornerRadius: 1.5),
                         with: .color(palette.accent))
        }
        .frame(height: 64)
        .contentShape(Rectangle())
        .gesture(DragGesture(minimumDistance: 4)
            .onChanged { value in
                let start = dragStart ?? model.saved.frequency
                dragStart = start
                model.saved.frequency = region.snap(start - value.translation.width / 12 * 0.1)
            }
            .onEnded { _ in
                dragStart = nil
                retune()
            })
        .environment(\.layoutDirection, .leftToRight)
        .accessibilityElement()
        .accessibilityLabel("FM dial")
        .accessibilityValue(String(format: "%.1f megahertz", model.saved.frequency))
        .accessibilityAdjustableAction { direction in
            tune(to: model.saved.frequency + (direction == .increment ? region.step : -region.step))
        }
    }

    private func step(_ icon: String, _ label: String, by amount: Double) -> some View {
        Button { tune(to: model.saved.frequency + amount) } label: {
            Image(systemName: icon).font(.system(size: 20, weight: .semibold)).foregroundStyle(palette.wave)
                .frame(width: 56, height: 56).background(palette.waveSoft, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }

    private func preset(_ i: Int) -> some View {
        let mhz = model.saved.dialPresets[i]
        let isOn = abs(mhz - model.saved.frequency) < 0.05
        return VStack(spacing: 2) {
            Text("CH \(i + 1)").font(.body(12, .medium)).foregroundStyle(palette.secondary)
            Text(String(format: "%.1f", mhz)).font(.dial(20)).foregroundStyle(isOn ? palette.accent : palette.text)
        }
        .frame(maxWidth: .infinity, minHeight: 64)
        .background(palette.card, in: RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(isOn ? palette.accent : palette.border))
        .contentShape(Rectangle())
        .onTapGesture { tune(to: mhz) }
        .onLongPressGesture { savePreset(i) }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { tune(to: mhz) }
        .accessibilityAction(named: "Save current frequency here") { savePreset(i) }
    }

    private func savePreset(_ i: Int) {
        model.saved.dialPresets[i] = model.saved.frequency
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }

    private func tune(to mhz: Double) {
        model.saved.frequency = region.snap(mhz)
        retune()
    }

    /// While radio is playing, turning the dial changes the station.
    private func retune() {
        guard player.isActive, case .station(let current) = player.item, let station, station != current else { return }
        model.play(station)
    }

    private func playOrPause() {
        if isPlayingHere { player.pause() } else if let station { model.play(station) }
    }
}
