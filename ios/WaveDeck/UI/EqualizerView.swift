import SwiftUI

struct EqualizerView: View {
    @EnvironmentObject private var model: AppModel
    @Environment(\.palette) private var palette
    @State private var naming = false
    @State private var name = ""
    @State private var toDelete: CustomEqPreset?

    var body: some View {
        Page(title: "Equalizer") {
            Card {
                Toggle(isOn: $model.saved.sound.eqEnabled) {
                    Text("Equalizer").font(.body(17)).foregroundStyle(palette.text)
                }
                EqGraph(levels: model.saved.sound.bandLevelsMb, isOn: model.saved.sound.eqEnabled) { model.setBand($0, to: $1) }
                HStack {
                    Button("Reset") { model.select(.flat) }
                    Spacer()
                    Button("Save as preset") {
                        name = ""
                        naming = true
                    }
                }
                .font(.body(16))
                .frame(minHeight: 44)
                .disabled(!model.saved.sound.eqEnabled)
            }
            if !model.saved.customPresets.isEmpty {
                Text("Your presets").font(.display(20)).foregroundStyle(palette.text)
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(model.saved.customPresets) { preset in
                            Chip(title: preset.name, isOn: model.saved.sound.customPresetId == preset.id) { model.select(preset) }
                                .contextMenu { Button("Delete", role: .destructive) { toDelete = preset } }
                        }
                    }
                }
                Note("Touch and hold a preset to delete it.")
            }
            Text("Presets").font(.display(20)).foregroundStyle(palette.text)
            ScrollView(.horizontal, showsIndicators: false) {
                VStack(alignment: .leading, spacing: 8) {
                    presetRow(EqPreset.allCases.prefix(13))
                    presetRow(EqPreset.allCases.dropFirst(13).filter { $0 != .custom })
                }
            }
            Card {
                Toggle(isOn: $model.saved.sound.spatial8d) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("8D audio").font(.body(17)).foregroundStyle(palette.text)
                        Note("Sound circles around you. Best with headphones.")
                    }
                }
                if model.saved.sound.spatial8d {
                    slider("One circle takes", value: $model.saved.sound.spatial8dPeriodSec, in: 4...30, label: "\(model.saved.sound.spatial8dPeriodSec) s")
                    slider("Distance", value: $model.saved.sound.spatial8dDepthPct, in: 20...100, label: "\(model.saved.sound.spatial8dDepthPct)%")
                }
            }
            Card {
                Text("Fine tuning").font(.body(17)).foregroundStyle(palette.text)
                slider("Bass boost", value: $model.saved.sound.bassBoost, in: 0...1000, label: "\(model.saved.sound.bassBoost / 10)%")
                slider("Warmth", value: $model.saved.sound.warmth, in: 0...100, label: "\(model.saved.sound.warmth)%")
                slider("Clarity", value: $model.saved.sound.clarity, in: 0...100, label: "\(model.saved.sound.clarity)%")
                slider("Stereo width", value: $model.saved.sound.virtualizer, in: 0...1000, label: "\(model.saved.sound.virtualizer / 10)%")
            }
            .disabled(!model.saved.sound.eqEnabled)
            Card {
                HStack {
                    Text("Speakers").font(.body(16)).foregroundStyle(palette.text)
                    Spacer()
                    Picker("Speakers", selection: $model.saved.sound.profile) {
                        ForEach(SpeakerProfile.allCases) { Text($0.label).tag($0) }
                    }
                    .labelsHidden()
                }
                Toggle(isOn: $model.saved.sound.bassGuard) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("Bass Guard").font(.body(16)).foregroundStyle(palette.text)
                        Note("Keeps heavy bass from rattling speakers.")
                    }
                }
                Toggle(isOn: $model.saved.sound.antiWhine) {
                    VStack(alignment: .leading, spacing: 3) {
                        Text("Car Anti-Whine").font(.body(16)).foregroundStyle(palette.text)
                        Note("Softens the high whine and hiss of car AUX and FM adapters. Turn it off for full treble.")
                    }
                }
                if !model.saved.sound.antiWhine {
                    slider("Loudness", value: $model.saved.sound.loudnessMb, in: 0...1000,
                           label: String(format: "+%.1f dB", Double(model.saved.sound.loudnessMb) / 100))
                }
            }
        }
        .alert("Save preset", isPresented: $naming) {
            TextField("Name", text: $name)
            Button("Cancel", role: .cancel) {}
            Button("Save") { model.savePreset(named: name) }
        }
        .confirmationDialog("Delete \"\(toDelete?.name ?? "")\"?",
                            isPresented: Binding(get: { toDelete != nil }, set: { if !$0 { toDelete = nil } }),
                            titleVisibility: .visible) {
            Button("Delete", role: .destructive) { if let toDelete { model.delete(toDelete) } }
        }
    }

    private func presetRow(_ presets: some RandomAccessCollection<EqPreset>) -> some View {
        HStack(spacing: 8) {
            ForEach(presets) { preset in
                Chip(title: preset.label, isOn: model.saved.sound.preset == preset) { model.select(preset) }
            }
        }
    }

    private func slider(_ title: String, value: Binding<Int>, in range: ClosedRange<Int>, label: String) -> some View {
        VStack(spacing: 4) {
            HStack {
                Text(title).foregroundStyle(palette.text)
                Spacer()
                Text(label).foregroundStyle(palette.secondary).monospacedDigit()
            }
            .font(.body(15))
            Slider(value: Binding(get: { Double(value.wrappedValue) }, set: { value.wrappedValue = Int($0.rounded()) }),
                   in: Double(range.lowerBound)...Double(range.upperBound))
                .accessibilityLabel(title)
                .accessibilityValue(label)
        }
    }
}

/// The equalizer curve: drag a dot up or down to change that frequency.
struct EqGraph: View {
    @Environment(\.palette) private var palette
    let levels: [Int]
    let isOn: Bool
    let onChange: (Int, Int) -> Void
    @State private var drag: (band: Int, startLevel: Int)?

    private static let side = 28.0
    private static let top = 18.0
    private static let height = 240.0
    private static let span = Double(EqBands.maxLevelMb - EqBands.minLevelMb)

    private func points(_ width: Double) -> [CGPoint] {
        let step = (width - Self.side * 2) / Double(max(levels.count - 1, 1))
        return levels.enumerated().map { i, level in
            let part = Double(level - EqBands.minLevelMb) / Self.span
            return CGPoint(x: Self.side + step * Double(i), y: Self.top + (1 - part) * (Self.height - Self.top * 2))
        }
    }

    var body: some View {
        GeometryReader { geometry in
            let points = points(geometry.size.width)
            ZStack(alignment: .topLeading) {
                curve(points)
                // A handle per band leaves the space between them free for scrolling the page.
                ForEach(points.indices, id: \.self) { i in
                    Circle().fill(.white).overlay(Circle().strokeBorder(color, lineWidth: 3))
                        .frame(width: 22, height: 22)
                        .frame(width: 48, height: 64)
                        .contentShape(Rectangle())
                        .position(points[i])
                        .highPriorityGesture(DragGesture(minimumDistance: 0, coordinateSpace: .named("graph"))
                            .onChanged { value in
                                if drag?.band != i { drag = (i, levels[i]) }
                                let moved = value.translation.height / (Self.height - Self.top * 2) * Self.span
                                let level = Double(drag?.startLevel ?? levels[i]) - moved
                                onChange(i, min(max(Int(level.rounded()), EqBands.minLevelMb), EqBands.maxLevelMb))
                            }
                            .onEnded { _ in drag = nil })
                        .accessibilityElement()
                        .accessibilityLabel(EqBands.label(EqBands.freqsHz[i]))
                        .accessibilityValue(String(format: "%.1f decibels", Double(levels[i]) / 100))
                        .accessibilityAdjustableAction { direction in
                            let next = levels[i] + (direction == .increment ? 100 : -100)
                            onChange(i, min(max(next, EqBands.minLevelMb), EqBands.maxLevelMb))
                        }
                    VStack(spacing: 1) {
                        Text(abs(levels[i]) < 50 ? "0" : String(format: "%+.0f", Double(levels[i]) / 100)).foregroundStyle(palette.text)
                        Text(EqBands.label(EqBands.freqsHz[i])).foregroundStyle(palette.secondary)
                    }
                    .font(.body(11)).lineLimit(1).fixedSize()
                    .position(x: points[i].x, y: Self.height + 14)
                    .accessibilityHidden(true)
                }
            }
            .coordinateSpace(name: "graph")
        }
        .frame(height: Self.height + 32)
        .disabled(!isOn)
        .opacity(isOn ? 1 : 0.5)
        .environment(\.layoutDirection, .leftToRight) // low frequencies are on the left in every language
    }

    private var color: Color { isOn ? palette.good : palette.secondary }

    private func curve(_ points: [CGPoint]) -> some View {
        Canvas { context, _ in
            guard let first = points.first, let last = points.last else { return }
            let bottom = Self.height - Self.top
            var grid = Path()
            for point in points {
                grid.move(to: CGPoint(x: point.x, y: Self.top))
                grid.addLine(to: CGPoint(x: point.x, y: bottom))
            }
            for y in [Self.top, Self.height / 2, bottom] {
                grid.move(to: CGPoint(x: first.x, y: y))
                grid.addLine(to: CGPoint(x: last.x, y: y))
            }
            context.stroke(grid, with: .color(palette.border), lineWidth: 1)
            var line = Path()
            line.addLines(points)
            var fill = line
            fill.addLine(to: CGPoint(x: last.x, y: bottom))
            fill.addLine(to: CGPoint(x: first.x, y: bottom))
            fill.closeSubpath()
            context.fill(fill, with: .linearGradient(Gradient(colors: [color.opacity(0.55), color.opacity(0)]),
                                                     startPoint: CGPoint(x: 0, y: Self.top), endPoint: CGPoint(x: 0, y: bottom)))
            context.stroke(line, with: .color(color), style: StrokeStyle(lineWidth: 4, lineCap: .round, lineJoin: .round))
        }
        .frame(height: Self.height)
        .accessibilityHidden(true)
    }
}
