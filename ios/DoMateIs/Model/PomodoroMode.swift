import Foundation

enum PomodoroMode: String, CaseIterable, Identifiable, Sendable {
    case focus
    case shortBreak = "short_break"
    case longBreak = "long_break"

    var id: String { rawValue }

    var titleKey: String {
        switch self {
        case .focus: return "mode_focus"
        case .shortBreak: return "mode_short_break"
        case .longBreak: return "mode_long_break"
        }
    }

    var localizedTitle: String {
        NSLocalizedString(titleKey, comment: "")
    }

    static func fromKey(_ key: String?) -> PomodoroMode {
        guard let key else { return .focus }
        return PomodoroMode(rawValue: key) ?? .focus
    }
}

enum DurationPreset: String, CaseIterable, Identifiable, Sendable {
    case classic
    case deepWork = "deep"
    case sprint

    var id: String { rawValue }

    var titleKey: String {
        switch self {
        case .classic: return "preset_classic_title"
        case .deepWork: return "preset_deep_title"
        case .sprint: return "preset_sprint_title"
        }
    }

    var subtitleKey: String {
        switch self {
        case .classic: return "preset_classic_subtitle"
        case .deepWork: return "preset_deep_subtitle"
        case .sprint: return "preset_sprint_subtitle"
        }
    }

    var focusMinutes: Int {
        switch self {
        case .classic: return 25
        case .deepWork: return 50
        case .sprint: return 15
        }
    }

    var shortBreakMinutes: Int {
        switch self {
        case .classic: return 5
        case .deepWork: return 10
        case .sprint: return 3
        }
    }

    var longBreakMinutes: Int {
        switch self {
        case .classic: return 15
        case .deepWork: return 20
        case .sprint: return 10
        }
    }

    var localizedTitle: String {
        NSLocalizedString(titleKey, comment: "")
    }

    var localizedSubtitle: String {
        NSLocalizedString(subtitleKey, comment: "")
    }

    func durationMillis(for mode: PomodoroMode) -> Int64 {
        let minutes: Int
        switch mode {
        case .focus: minutes = focusMinutes
        case .shortBreak: minutes = shortBreakMinutes
        case .longBreak: minutes = longBreakMinutes
        }
        return Int64(minutes) * 60_000
    }

    func durationSeconds(for mode: PomodoroMode) -> TimeInterval {
        TimeInterval(durationMillis(for: mode)) / 1000.0
    }

    static func fromId(_ id: String?) -> DurationPreset {
        guard let id else { return .classic }
        return DurationPreset(rawValue: id) ?? .classic
    }
}
