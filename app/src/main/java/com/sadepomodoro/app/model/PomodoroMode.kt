package com.sadepomodoro.app.model

enum class PomodoroMode(val key: String, val label: String) {
    FOCUS("focus", "Odak"),
    SHORT_BREAK("short_break", "Kısa Mola"),
    LONG_BREAK("long_break", "Uzun Mola");

    companion object {
        fun fromKey(key: String?): PomodoroMode =
            entries.firstOrNull { it.key == key } ?: FOCUS
    }
}

enum class DurationPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val focusMinutes: Int,
    val shortBreakMinutes: Int,
    val longBreakMinutes: Int
) {
    CLASSIC("classic", "Klasik", "25 · 5 · 15 dk", 25, 5, 15),
    DEEP_WORK("deep", "Derin Odak", "50 · 10 · 20 dk", 50, 10, 20),
    SPRINT("sprint", "Hızlı Sprint", "15 · 3 · 10 dk", 15, 3, 10);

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
