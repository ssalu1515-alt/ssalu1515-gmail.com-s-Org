import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(red: Double(hex >> 16 & 0xFF) / 255, green: Double(hex >> 8 & 0xFF) / 255, blue: Double(hex & 0xFF) / 255)
    }
}

/// WaveDeck's cockpit colours, the same values as the Android app.
struct Palette {
    var background: Color
    var card: Color
    var raised: Color
    var border: Color
    var text: Color
    var secondary: Color
    var accent: Color
    var onAccent: Color
    var accentSoft: Color
    var wave: Color
    var waveSoft: Color
    var good: Color
    var bad: Color

    static let dark = Palette(
        background: Color(hex: 0x0B0E14), card: Color(hex: 0x171E2C), raised: Color(hex: 0x1E2738),
        border: Color(hex: 0x293548), text: Color(hex: 0xF1F5F9), secondary: Color(hex: 0x94A3B8),
        accent: Color(hex: 0xFFB020), onAccent: Color(hex: 0x1F1400), accentSoft: Color(hex: 0x4A3000),
        wave: Color(hex: 0x22D3EE), waveSoft: Color(hex: 0x083A47), good: Color(hex: 0x34D399), bad: Color(hex: 0xF43F5E))

    static let light = Palette(
        background: Color(hex: 0xF3F6FA), card: .white, raised: Color(hex: 0xE9EEF5),
        border: Color(hex: 0xCBD5E1), text: Color(hex: 0x0F172A), secondary: Color(hex: 0x475569),
        accent: Color(hex: 0xB45309), onAccent: .white, accentSoft: Color(hex: 0xFEF3C7),
        wave: Color(hex: 0x0E7490), waveSoft: Color(hex: 0xCFFAFE), good: Color(hex: 0x059669), bad: Color(hex: 0xE11D48))

    static let amoled: Palette = {
        var p = dark
        p.background = .black
        p.card = Color(hex: 0x0D1118)
        p.raised = Color(hex: 0x141A24)
        p.border = Color(hex: 0x242E3E)
        return p
    }()
}

private struct PaletteKey: EnvironmentKey {
    static let defaultValue = Palette.dark
}

extension EnvironmentValues {
    var palette: Palette {
        get { self[PaletteKey.self] }
        set { self[PaletteKey.self] = newValue }
    }
}

private struct ShowSettingsKey: EnvironmentKey {
    static let defaultValue: () -> Void = {}
}

extension EnvironmentValues {
    /// Opens Settings, from the gear in every page's title bar.
    var showSettings: () -> Void {
        get { self[ShowSettingsKey.self] }
        set { self[ShowSettingsKey.self] = newValue }
    }
}

extension AppTheme {
    var palette: Palette {
        switch self {
        case .dark: return .dark
        case .light: return .light
        case .amoled: return .amoled
        }
    }
}

extension Font {
    // The font files hold one weight each, so emphasis comes from size and colour.
    static func display(_ size: CGFloat) -> Font { .custom("SpaceGroteskLight-Regular", size: size, relativeTo: .title) }
    static func body(_ size: CGFloat) -> Font { .custom("PlusJakartaSans-Regular", size: size, relativeTo: .body) }
    static func dial(_ size: CGFloat) -> Font { .custom("JetBrainsMono-Regular", size: size, relativeTo: .largeTitle) }
}

struct Card<Content: View>: View {
    @Environment(\.palette) private var palette
    @ViewBuilder var content: Content

    var body: some View {
        VStack(alignment: .leading, spacing: 14) { content }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(16)
            .background(palette.card, in: RoundedRectangle(cornerRadius: 22, style: .continuous))
            .overlay(RoundedRectangle(cornerRadius: 22, style: .continuous).strokeBorder(palette.border.opacity(0.6)))
    }
}

struct Chip: View {
    @Environment(\.palette) private var palette
    let title: String
    let isOn: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.body(14))
                .lineLimit(1)
                .foregroundStyle(isOn ? palette.onAccent : palette.text)
                .padding(.horizontal, 14)
                .frame(minHeight: 44)
                .background(isOn ? palette.accent : palette.raised, in: Capsule())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(isOn ? .isSelected : [])
    }
}

struct Page<Content: View>: View {
    @Environment(\.palette) private var palette
    @Environment(\.showSettings) private var showSettings
    let title: String
    @ViewBuilder var content: Content

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                Text(title).font(.display(30)).foregroundStyle(palette.text).accessibilityAddTraits(.isHeader)
                Spacer()
                Button(action: showSettings) {
                    Image(systemName: "gearshape.fill").font(.system(size: 18)).foregroundStyle(palette.text)
                        .frame(width: 44, height: 44)
                        .background(palette.raised, in: Circle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel("Settings and account")
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 8)
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 14) { content }
                    .padding(.horizontal, 16)
                    .padding(.top, 4)
                    .padding(.bottom, 24)
            }
            .clipped() // keeps the page from showing behind the clock
            .scrollDismissesKeyboard(.immediately)
        }
    }
}

struct Note: View {
    @Environment(\.palette) private var palette
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View {
        Text(text).font(.body(13)).foregroundStyle(palette.secondary).fixedSize(horizontal: false, vertical: true)
    }
}
