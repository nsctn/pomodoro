package com.sadepomodoro.app.util

import android.content.Context
import com.sadepomodoro.app.model.AppTheme
import com.sadepomodoro.app.model.DurationPreset

class PreferencesManager(context: Context) {

    private val prefs = context.getSharedPreferences("sade_pomodoro_prefs", Context.MODE_PRIVATE)

    var selectedTheme: AppTheme
        get() = AppTheme.fromId(prefs.getString(KEY_THEME, null))
        set(value) = prefs.edit().putString(KEY_THEME, value.id).apply()

    var durationPreset: DurationPreset
        get() = DurationPreset.fromId(prefs.getString(KEY_PRESET, null))
        set(value) = prefs.edit().putString(KEY_PRESET, value.id).apply()

    var soundEnabled: Boolean
        get() = prefs.getBoolean(KEY_SOUND, true)
        set(value) = prefs.edit().putBoolean(KEY_SOUND, value).apply()

    var rotationGesturesEnabled: Boolean
        get() = prefs.getBoolean(KEY_ROTATION_GESTURES, true)
        set(value) = prefs.edit().putBoolean(KEY_ROTATION_GESTURES, value).apply()

    var completedFocusToday: Int
        get() = prefs.getInt(KEY_COMPLETED, 0)
        set(value) = prefs.edit().putInt(KEY_COMPLETED, value).apply()

    companion object {
        private const val KEY_THEME = "theme_id"
        private const val KEY_PRESET = "preset_id"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_ROTATION_GESTURES = "rotation_gestures_enabled"
        private const val KEY_COMPLETED = "completed_focus"
    }
}
