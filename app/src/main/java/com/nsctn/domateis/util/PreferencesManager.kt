package com.nsctn.domateis.util

import android.content.Context
import com.nsctn.domateis.model.ChimeSound
import com.nsctn.domateis.model.DurationPreset

/**
 * Uygulama tercihlerini yalnızca anahtar-değer (SharedPreferences) düzeyinde saklayan katman (SRP).
 * Tema ve saat yüzü çözümlemesi ilgili yapılandırma depoları tarafından yapılır.
 */
class PreferencesManager(context: Context) {

    private val prefs = context.getSharedPreferences("domateis_prefs", Context.MODE_PRIVATE)

    var selectedThemeId: String?
        get() = prefs.getString(KEY_THEME, null)
        set(value) = prefs.edit().putString(KEY_THEME, value).apply()

    var selectedClockFaceId: String?
        get() = prefs.getString(KEY_CLOCK_FACE, null)
        set(value) = prefs.edit().putString(KEY_CLOCK_FACE, value).apply()

    var durationPreset: DurationPreset
        get() = DurationPreset.fromId(prefs.getString(KEY_PRESET, null))
        set(value) = prefs.edit().putString(KEY_PRESET, value.id).apply()

    /** Varsayılan olarak sessiz (yalnızca titreşim) bildirim aktiftir. */
    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND, false)
        set(value) = prefs.edit().putBoolean(KEY_SOUND, value).apply()

    var selectedChime: ChimeSound
        get() = ChimeSound.fromId(prefs.getString(KEY_CHIME, null))
        set(value) = prefs.edit().putString(KEY_CHIME, value.id).apply()

    var soundVolume: Int
        get() = prefs.getInt(KEY_SOUND_VOLUME, DEFAULT_VOLUME).coerceIn(MIN_VOLUME, MAX_VOLUME)
        set(value) = prefs.edit().putInt(KEY_SOUND_VOLUME, value.coerceIn(MIN_VOLUME, MAX_VOLUME)).apply()

    var useCustomSound: Boolean
        get() = prefs.getBoolean(KEY_USE_CUSTOM_SOUND, false) && !customSoundUri.isNullOrBlank()
        set(value) = prefs.edit().putBoolean(KEY_USE_CUSTOM_SOUND, value).apply()

    var customSoundUri: String?
        get() = prefs.getString(KEY_CUSTOM_SOUND_URI, null)
        set(value) = prefs.edit().putString(KEY_CUSTOM_SOUND_URI, value).apply()

    var customSoundName: String?
        get() = prefs.getString(KEY_CUSTOM_SOUND_NAME, null)
        set(value) = prefs.edit().putString(KEY_CUSTOM_SOUND_NAME, value).apply()

    fun clearCustomSound() {
        prefs.edit()
            .putBoolean(KEY_USE_CUSTOM_SOUND, false)
            .remove(KEY_CUSTOM_SOUND_URI)
            .remove(KEY_CUSTOM_SOUND_NAME)
            .apply()
    }

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    var initialPermissionRequested: Boolean
        get() = prefs.getBoolean(KEY_INITIAL_PERM_REQUESTED, false)
        set(value) = prefs.edit().putBoolean(KEY_INITIAL_PERM_REQUESTED, value).apply()

    var clockStyleHintShown: Boolean
        get() = prefs.getBoolean(KEY_CLOCK_STYLE_HINT_SHOWN, false)
        set(value) = prefs.edit().putBoolean(KEY_CLOCK_STYLE_HINT_SHOWN, value).apply()

    var rotationGesturesEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROTATION_GESTURES, true)
        set(value) = prefs.edit().putBoolean(KEY_ROTATION_GESTURES, value).apply()

    var completedFocusToday: Int
        get() = prefs.getInt(KEY_COMPLETED, 0)
        set(value) = prefs.edit().putInt(KEY_COMPLETED, value).apply()

    companion object {
        const val MIN_VOLUME = 10
        const val MAX_VOLUME = 100
        const val DEFAULT_VOLUME = 75

        private const val KEY_THEME = "theme_id"
        private const val KEY_CLOCK_FACE = "clock_face_id"
        private const val KEY_PRESET = "preset_id"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_CHIME = "chime_id"
        private const val KEY_SOUND_VOLUME = "sound_volume"
        private const val KEY_USE_CUSTOM_SOUND = "use_custom_sound"
        private const val KEY_CUSTOM_SOUND_URI = "custom_sound_uri"
        private const val KEY_CUSTOM_SOUND_NAME = "custom_sound_name"
        private const val KEY_ONBOARDING_DONE = "onboarding_completed"
        private const val KEY_INITIAL_PERM_REQUESTED = "initial_perm_requested"
        private const val KEY_CLOCK_STYLE_HINT_SHOWN = "clock_style_hint_shown"
        private const val KEY_ROTATION_GESTURES = "rotation_gestures_enabled"
        private const val KEY_COMPLETED = "completed_focus"
    }
}
