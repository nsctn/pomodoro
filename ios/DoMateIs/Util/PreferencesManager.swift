import Foundation

/// Single-responsibility key-value persistence layer backed by `UserDefaults` (SRP).
/// Theme and clock face resolution are handled by their respective config repositories.
final class PreferencesManager {
    static let minVolume = 10
    static let maxVolume = 100
    static let defaultVolume = 75

    private let defaults: UserDefaults

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
    }

    var selectedThemeId: String? {
        get { defaults.string(forKey: Keys.theme) }
        set { defaults.set(newValue, forKey: Keys.theme) }
    }

    var selectedClockFaceId: String? {
        get { defaults.string(forKey: Keys.clockFace) }
        set { defaults.set(newValue, forKey: Keys.clockFace) }
    }

    var durationPreset: DurationPreset {
        get { DurationPreset.fromId(defaults.string(forKey: Keys.preset)) }
        set { defaults.set(newValue.id, forKey: Keys.preset) }
    }

    /// Silent (vibration only) is enabled by default.
    var soundEnabled: Bool {
        get {
            guard defaults.object(forKey: Keys.sound) != nil else { return false }
            return defaults.bool(forKey: Keys.sound)
        }
        set { defaults.set(newValue, forKey: Keys.sound) }
    }

    var selectedChime: ChimeSound {
        get { ChimeSound.fromId(defaults.string(forKey: Keys.chime)) }
        set { defaults.set(newValue.id, forKey: Keys.chime) }
    }

    var soundVolume: Int {
        get {
            guard defaults.object(forKey: Keys.soundVolume) != nil else { return Self.defaultVolume }
            return min(max(defaults.integer(forKey: Keys.soundVolume), Self.minVolume), Self.maxVolume)
        }
        set {
            let clamped = min(max(newValue, Self.minVolume), Self.maxVolume)
            defaults.set(clamped, forKey: Keys.soundVolume)
        }
    }

    var useCustomSound: Bool {
        get {
            guard defaults.bool(forKey: Keys.useCustomSound) else { return false }
            guard let path = customSoundFileName, !path.isEmpty else { return false }
            return true
        }
        set { defaults.set(newValue, forKey: Keys.useCustomSound) }
    }

    var customSoundFileName: String? {
        get { defaults.string(forKey: Keys.customSoundFileName) }
        set { defaults.set(newValue, forKey: Keys.customSoundFileName) }
    }

    var customSoundName: String? {
        get { defaults.string(forKey: Keys.customSoundName) }
        set { defaults.set(newValue, forKey: Keys.customSoundName) }
    }

    func clearCustomSound() {
        defaults.set(false, forKey: Keys.useCustomSound)
        defaults.removeObject(forKey: Keys.customSoundFileName)
        defaults.removeObject(forKey: Keys.customSoundName)
    }

    var onboardingCompleted: Bool {
        get { defaults.bool(forKey: Keys.onboardingDone) }
        set { defaults.set(newValue, forKey: Keys.onboardingDone) }
    }

    var initialPermissionRequested: Bool {
        get { defaults.bool(forKey: Keys.initialPermRequested) }
        set { defaults.set(newValue, forKey: Keys.initialPermRequested) }
    }

    var clockStyleHintShown: Bool {
        get { defaults.bool(forKey: Keys.clockStyleHintShown) }
        set { defaults.set(newValue, forKey: Keys.clockStyleHintShown) }
    }

    /// Rotation gestures default to enabled, matching Android.
    var rotationGesturesEnabled: Bool {
        get {
            guard defaults.object(forKey: Keys.rotationGestures) != nil else { return true }
            return defaults.bool(forKey: Keys.rotationGestures)
        }
        set { defaults.set(newValue, forKey: Keys.rotationGestures) }
    }

    var completedFocusToday: Int {
        get { defaults.integer(forKey: Keys.completed) }
        set { defaults.set(newValue, forKey: Keys.completed) }
    }

    // Active countdown persistence for reliable background / relaunch recovery.
    var runningEndTimestamp: Double? {
        get {
            guard defaults.object(forKey: Keys.runningEndTimestamp) != nil else { return nil }
            return defaults.double(forKey: Keys.runningEndTimestamp)
        }
        set {
            if let value = newValue {
                defaults.set(value, forKey: Keys.runningEndTimestamp)
            } else {
                defaults.removeObject(forKey: Keys.runningEndTimestamp)
            }
        }
    }

    var runningModeKey: String? {
        get { defaults.string(forKey: Keys.runningModeKey) }
        set { defaults.set(newValue, forKey: Keys.runningModeKey) }
    }

    var pausedRemainingMs: Int64? {
        get {
            guard defaults.object(forKey: Keys.pausedRemainingMs) != nil else { return nil }
            return Int64(defaults.integer(forKey: Keys.pausedRemainingMs))
        }
        set {
            if let value = newValue {
                defaults.set(Int(value), forKey: Keys.pausedRemainingMs)
            } else {
                defaults.removeObject(forKey: Keys.pausedRemainingMs)
            }
        }
    }

    func clearTimerSnapshot() {
        runningEndTimestamp = nil
        runningModeKey = nil
        pausedRemainingMs = nil
    }

    private enum Keys {
        static let theme = "theme_id"
        static let clockFace = "clock_face_id"
        static let preset = "preset_id"
        static let sound = "sound_enabled"
        static let chime = "chime_id"
        static let soundVolume = "sound_volume"
        static let useCustomSound = "use_custom_sound"
        static let customSoundFileName = "custom_sound_uri"
        static let customSoundName = "custom_sound_name"
        static let onboardingDone = "onboarding_completed"
        static let initialPermRequested = "initial_perm_requested"
        static let clockStyleHintShown = "clock_style_hint_shown"
        static let rotationGestures = "rotation_gestures_enabled"
        static let completed = "completed_focus"
        static let runningEndTimestamp = "running_end_timestamp"
        static let runningModeKey = "running_mode_key"
        static let pausedRemainingMs = "paused_remaining_ms"
    }
}
