import Foundation

/// Single-responsibility repository loading and caching clock face specs from `Resources/config/clock_faces.json`.
/// Falls back safely to `ClockFaceSpec.default` when config data is missing or malformed.
final class ClockFaceRepository: @unchecked Sendable {
    static let shared = ClockFaceRepository()

    private let lock = NSLock()
    private var cachedFaces: [ClockFaceSpec]?

    func all(bundle: Bundle = .main) -> [ClockFaceSpec] {
        lock.lock()
        if let cached = cachedFaces {
            lock.unlock()
            return cached
        }
        lock.unlock()

        let loaded = Self.loadFromBundle(bundle)
        let result = loaded.isEmpty ? [ClockFaceSpec.default] : loaded

        lock.lock()
        cachedFaces = result
        lock.unlock()
        return result
    }

    func findById(_ id: String?, bundle: Bundle = .main) -> ClockFaceSpec {
        let faces = all(bundle: bundle)
        return faces.first { $0.id == id } ?? faces[0]
    }

    static func loadFromBundle(_ bundle: Bundle = .main) -> [ClockFaceSpec] {
        guard let root = ConfigParsers.readBundleJSON(named: "clock_faces", bundle: bundle) else {
            return []
        }
        return parseClockFaces(from: root)
    }

    static func parse(data: Data) -> [ClockFaceSpec] {
        guard let root = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return []
        }
        return parseClockFaces(from: root)
    }

    private static func parseClockFaces(from root: [String: Any]) -> [ClockFaceSpec] {
        guard let array = root["clockFaces"] as? [[String: Any]] else {
            return []
        }
        return array.compactMap(parseClockFace)
    }

    private static func parseClockFace(_ obj: [String: Any]) -> ClockFaceSpec? {
        guard let rawId = obj["id"] as? String else { return nil }
        let id = rawId.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !id.isEmpty else { return nil }

        return ClockFaceSpec(
            id: id,
            labels: ConfigParsers.parseLabels(from: obj, fallback: id),
            shape: ClockShape.fromKey(obj["shape"] as? String),
            cornerRadiusRatio: ConfigParsers.clamp(
                ConfigParsers.doubleValue(from: obj, key: "cornerRadiusRatio", defaultValue: 0.0),
                min: 0.0,
                max: 0.48
            ),
            trackStrokeDp: ConfigParsers.clamp(
                ConfigParsers.doubleValue(from: obj, key: "trackStrokeDp", defaultValue: 3.5),
                min: 1.0,
                max: 12.0
            ),
            progressStrokeDp: ConfigParsers.clamp(
                ConfigParsers.doubleValue(from: obj, key: "progressStrokeDp", defaultValue: 6.5),
                min: 2.0,
                max: 16.0
            ),
            tickStyle: TickStyle.fromKey(obj["tickStyle"] as? String),
            showTipDot: (obj["showTipDot"] as? Bool) ?? true,
            tipDotRadiusDp: ConfigParsers.clamp(
                ConfigParsers.doubleValue(from: obj, key: "tipDotRadiusDp", defaultValue: 4.5),
                min: 0.0,
                max: 10.0
            ),
            timeTextSizeSp: ConfigParsers.clamp(
                ConfigParsers.doubleValue(from: obj, key: "timeTextSizeSp", defaultValue: 60.0),
                min: 36.0,
                max: 76.0
            ),
            timeWeight: ClockTextWeight.fromKey(obj["timeWeight"] as? String),
            showSubtitle: (obj["showSubtitle"] as? Bool) ?? true
        )
    }
}
