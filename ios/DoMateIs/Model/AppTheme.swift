import SwiftUI

/// Immutable sRGB color parsed from hex strings in `config/themes.json`.
struct HexColor: Equatable, Hashable, Sendable {
    let r: Double
    let g: Double
    let b: Double
    let a: Double

    init(r: Double, g: Double, b: Double, a: Double = 1.0) {
        self.r = r
        self.g = g
        self.b = b
        self.a = a
    }

    init?(hex: String) {
        let cleaned = hex.trimmingCharacters(in: .whitespacesAndNewlines)
            .replacingOccurrences(of: "#", with: "")
        guard cleaned.count == 6 || cleaned.count == 8,
              let value = UInt64(cleaned, radix: 16) else {
            return nil
        }

        if cleaned.count == 8 {
            self.a = Double((value >> 24) & 0xFF) / 255.0
            self.r = Double((value >> 16) & 0xFF) / 255.0
            self.g = Double((value >> 8) & 0xFF) / 255.0
            self.b = Double(value & 0xFF) / 255.0
        } else {
            self.a = 1.0
            self.r = Double((value >> 16) & 0xFF) / 255.0
            self.g = Double((value >> 8) & 0xFF) / 255.0
            self.b = Double(value & 0xFF) / 255.0
        }
    }

    var color: Color {
        Color(.sRGB, red: r, green: g, blue: b, opacity: a)
    }

    func withAlpha(_ alpha: Double) -> Color {
        Color(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

/// Application color palette model loaded from `Resources/config/themes.json`.
struct AppTheme: Identifiable, Equatable, Sendable {
    let id: String
    let labels: [String: String]
    let isLight: Bool
    let background: HexColor
    let surface: HexColor
    let surfaceElevated: HexColor
    let textPrimary: HexColor
    let textSecondary: HexColor
    let focusAccent: HexColor
    let breakAccent: HexColor
    let ringTrack: HexColor
    let onAccent: HexColor

    func accentHex(for mode: PomodoroMode) -> HexColor {
        mode == .focus ? focusAccent : breakAccent
    }

    func accent(for mode: PomodoroMode) -> Color {
        accentHex(for: mode).color
    }

    func label(for locale: Locale = .current) -> String {
        let lang = locale.language.languageCode?.identifier ?? ""
        return labels[lang] ?? labels["en"] ?? labels.values.first ?? id
    }

    static let `default` = AppTheme(
        id: "midnight_ink",
        labels: ["en": "Midnight Ink", "tr": "Gece Mürekkebi"],
        isLight: false,
        background: HexColor(hex: "#0F1117")!,
        surface: HexColor(hex: "#181B24")!,
        surfaceElevated: HexColor(hex: "#232735")!,
        textPrimary: HexColor(hex: "#F4F4F6")!,
        textSecondary: HexColor(hex: "#949AB0")!,
        focusAccent: HexColor(hex: "#E87461")!,
        breakAccent: HexColor(hex: "#5CB89A")!,
        ringTrack: HexColor(hex: "#242836")!,
        onAccent: HexColor(hex: "#121214")!
    )
}
