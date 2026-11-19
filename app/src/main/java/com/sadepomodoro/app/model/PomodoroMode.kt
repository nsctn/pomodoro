package com.sadepomodoro.app.model

import com.sadepomodoro.app.R

enum class PomodoroMode(val key: String, val titleResId: Int) {
    FOCUS("focus", R.string.mode_focus),
    SHORT_BREAK("short_break", R.string.mode_short_break),
    LONG_BREAK("long_break", R.string.mode_long_break);

    companion object {
        fun fromKey(key: String?): PomodoroMode =
            entries.firstOrNull { it.key == key } ?: FOCUS
    }
}

enum class DurationPreset(
    val id: String,
    val titleResId: Int,
    val subtitleResId: Int,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int
) {
    CLASSIC("classic", R.string.preset_classic_title, R.string.preset_classic_subtitle, 25, 5, 15),
    DEEP_WORK("deep", R.string.preset_deep_title, R.string.preset_deep_subtitle, 50, 10, 20),
    SPRINT("sprint", R.string.preset_sprint_title, R.string.preset_sprint_subtitle, 15, 3, 10);

    fun durationMillis(mode: PomodoroMode): Long {
        val minutes = when (mode) {
            PomodoroMode.FOCUS -> focusMinutes
            PomodoroMode.SHORT_BREAK -> shortBreakMinutes
            PomodoroMode.LONG_BREAK -> longBreakMinutes
        }
        return minutes * 60_000L
    }

    companion object {
        fun fromId(id: String?): DurationPreset =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}
