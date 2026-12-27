import Foundation

/// Single-responsibility repository loading and caching themes from `Resources/config/themes.json`.
/// Falls back safely to `AppTheme.default` when config data is missing or malformed.
final class ThemeRepository: @unchecked Sendable {
    static let shared = ThemeRepository()

    private let lock = NSLock()
    private var cachedThemes: [AppTheme]?

    func all(bundle: Bundle = .main) -> [AppTheme] {
        lock.lock()
        if let cached = cachedThemes {
            lock.unlock()
            return cached
        }
        lock.unlock()

        let loaded = Self.loadFromBundle(bundle)
        let result = loaded.isEmpty ? [AppTheme.default] : loaded

        lock.lock()
        cachedThemes = result
        lock.unlock()
        return result
    }

    func findById(_ id: String?, bundle: Bundle = .main) -> AppTheme {
        let themes = all(bundle: bundle)
        return themes.first { $0.id == id } ?? themes[0]
    }

    static func loadFromBundle(_ bundle: Bundle = .main) -> [AppTheme] {
        guard let root = ConfigParsers.readBundleJSON(named: "themes", bundle: bundle) else {
            return []
        }
        return parseThemes(from: root)
    }

    static func parse(data: Data) -> [AppTheme] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }
        return parseThemes(from: root)
    }

    private static func parseThemes(from root: [String: Any]) -> [AppTheme] {
        guard let array = root["themes"] as? [[String: Any]] else {
            return []
        }
        return array.compactMap(parseTheme)
    }

    private static func parseTheme(_ obj: [String: Any]) -> AppTheme? {
        guard let rawId = obj["id"] as? String else { return nil }
        let id = rawId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !id.isEmpty,
              let bgHex = obj["background"] as? String, let background = HexColor(hex: bgHex),
              let surfaceHex = obj["surface"] as? String, let surface = HexColor(hex: surfaceHex),
              let elevHex = obj["surfaceElevated"] as? String, let surfaceElevated = HexColor(hex: elevHex),
              let tpHex = obj["textPrimary"] as? String, let textPrimary = HexColor(hex: tpHex),
              let tsHex = obj["textSecondary"] as? String, let textSecondary = HexColor(hex: tsHex),
              let faHex = obj["focusAccent"] as? String, let focusAccent = HexColor(hex: faHex),
              let baHex = obj["breakAccent"] as? String, let breakAccent = HexColor(hex: baHex),
              let rtHex = obj["ringTrack"] as? String, let ringTrack = HexColor(hex: rtHex),
              let oaHex = obj["onAccent"] as? String, let onAccent = HexColor(hex: oaHex) else {
            return nil
        }

        return AppTheme(
            id: id,
            labels: ConfigParsers.parseLabels(from: obj, fallback: id),
            isLight: (obj["isLight"] as? Bool) ?? false,
            background: background,
            surface: surface,
            surfaceElevated: surfaceElevated,
            textPrimary: textPrimary,
            textSecondary: textSecondary,
            focusAccent: focusAccent,
            breakAccent: breakAccent,
            ringTrack: ringTrack,
            onAccent: onAccent
        )
    }
}
