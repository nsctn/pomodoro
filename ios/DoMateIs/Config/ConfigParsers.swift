import Foundation

/// Zero-dependency JSON configuration helpers backed by `Foundation.JSONSerialization`.
enum ConfigParsers {
    static func readBundleJSON(
        named name: String,
        subdirectory: String = "config",
        bundle: Bundle = .main
    ) -> [String: Any]? {
        let url = bundle.url(forResource: name, withExtension: "json", subdirectory: subdirectory)
            ?? bundle.url(forResource: name, withExtension: "json")
        guard let url,
              let data = try? Data(contentsOf: url),
              let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return nil
        }
        return object
    }

    static func parseLabels(from dict: [String: Any], fallback: String) -> [String: String] {
        guard let labelsObj = dict["labels"] as? [String: Any] else {
            return ["en": fallback]
        }
        var result: [String: String] = [:]
        for (key, value) in labelsObj {
            if let text = value as? String {
                let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
                if !trimmed.isEmpty {
                    result[key] = trimmed
                }
            }
        }
        return result.isEmpty ? ["en": fallback] : result
    }

    static func doubleValue(from dict: [String: Any], key: String, defaultValue: Double) -> Double {
        if let number = dict[key] as? NSNumber {
            guard CFGetTypeID(number) != CFBooleanGetTypeID() else {
                return defaultValue
            }
            return number.doubleValue
        }
        if let text = dict[key] as? String, let parsed = Double(text) {
            return parsed
        }
        return defaultValue
    }

    static func clamp(_ value: Double, min minVal: Double, max maxVal: Double) -> Double {
        Swift.min(Swift.max(value, minVal), maxVal)
    }
}
