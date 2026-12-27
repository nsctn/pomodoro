import SwiftUI

enum ClockShape: String, Sendable {
    case circle
    case squircle

    static func fromKey(_ key: String?) -> ClockShape {
        guard let normalized = key?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() else {
            return .circle
        }
        return ClockShape(rawValue: normalized) ?? .circle
    }
}

enum TickStyle: String, Sendable {
    case watch60 = "watch_60"
    case quarters12 = "quarters_12"
    case none

    static func fromKey(_ key: String?) -> TickStyle {
        guard let normalized = key?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() else {
            return .watch60
        }
        return TickStyle(rawValue: normalized) ?? .watch60
    }
}

enum ClockTextWeight: String, Sendable {
    case light
    case regular
    case medium

    var fontWeight: Font.Weight {
        switch self {
        case .light: return .light
        case .regular: return .regular
        case .medium: return .medium
        }
    }

    static func fromKey(_ key: String?) -> ClockTextWeight {
        guard let normalized = key?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() else {
            return .light
        }
        return ClockTextWeight(rawValue: normalized) ?? .light
    }
}

/// Immutable specification for clock face geometry, stroke widths, ticks, and typography.
/// Loaded from `Resources/config/clock_faces.json` (OCP).
struct ClockFaceSpec: Identifiable, Equatable, Hashable, Sendable {
    let id: String
    let labels: [String: String]
    let shape: ClockShape
    let cornerRadiusRatio: Double
    let trackStrokeDp: Double
    let progressStrokeDp: Double
    let tickStyle: TickStyle
    let showTipDot: Bool
    let tipDotRadiusDp: Double
    let timeTextSizeSp: Double
    let timeWeight: ClockTextWeight
    let showSubtitle: Bool

    func label(for locale: Locale = .current) -> String {
        let lang = locale.language.languageCode?.identifier ?? ""
        return labels[lang] ?? labels["en"] ?? labels.values.first ?? id
    }

    static let `default` = ClockFaceSpec(
        id: "watch_classic",
        labels: ["en": "Classic Dial", "tr": "Klasik Kadran"],
        shape: .circle,
        cornerRadiusRatio: 0.0,
        trackStrokeDp: 3.5,
        progressStrokeDp: 6.5,
        tickStyle: .watch60,
        showTipDot: true,
        tipDotRadiusDp: 4.5,
        timeTextSizeSp: 60.0,
        timeWeight: .light,
        showSubtitle: true
    )
}
