import Foundation

/// Mathematically synthesized session-completion chimes requiring zero audio files.
enum ChimeSound: String, CaseIterable, Identifiable, Sendable {
    case zenChime = "zen_chime"
    case crystalBell = "crystal_bell"
    case singingBowl = "singing_bowl"
    case softMarimba = "soft_marimba"

    var id: String { rawValue }

    var titleKey: String {
        switch self {
        case .zenChime: return "chime_zen"
        case .crystalBell: return "chime_crystal"
        case .singingBowl: return "chime_bowl"
        case .softMarimba: return "chime_marimba"
        }
    }

    var localizedTitle: String {
        NSLocalizedString(titleKey, comment: "")
    }

    static func fromId(_ id: String?) -> ChimeSound {
        guard let id else { return .zenChime }
        return ChimeSound(rawValue: id) ?? .zenChime
    }
}
