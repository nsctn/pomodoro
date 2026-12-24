package com.nsctn.domateis.util

import android.content.Context
import com.nsctn.domateis.model.AppTheme
import com.nsctn.domateis.model.ChimeSound
import com.nsctn.domateis.model.DurationPreset

class PreferencesManager(context: Context) {

    private val prefs = context.getSharedPreferences("domateis_prefs", Context.MODE_PRIVATE)

    var selectedTheme: AppTheme
        get() = AppTheme.fromId(prefs.getString(KEY_THEME, null))
        set(value) = prefs.edit().putString(KEY_THEME, value.id).apply()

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

    var onboardingCompleted: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING_DONE, value).apply()

    var initialPermissionRequested: Boolean
        get() = prefs.getBoolean(KEY_INITIAL_PERM_REQUESTED, false)
        set(value) = prefs.edit().putBoolean(KEY_INITIAL_PERM_REQUESTED, value).apply()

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
        private const val KEY_PRESET = "preset_id"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_CHIME = "chime_id"
        private const val KEY_SOUND_VOLUME = "sound_volume"
        private const val KEY_ONBOARDING_DONE = "onboarding_completed"
        private const val KEY_INITIAL_PERM_REQUESTED = "initial_perm_requested"
        private const val KEY_ROTATION_GESTURES = "rotation_gestures_enabled"
        private const val KEY_COMPLETED = "completed_focus"
    }
}
