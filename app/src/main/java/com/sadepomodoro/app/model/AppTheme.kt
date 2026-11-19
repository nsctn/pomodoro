package com.sadepomodoro.app.model

import android.graphics.Color
import com.sadepomodoro.app.R

data class AppTheme(
    val id: String,
    val nameResId: Int,
    val isLight: Boolean,
    val background: Int,
    val surface: Int,
    val surfaceElevated: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val focusAccent: Int,
    val breakAccent: Int,
    val ringTrack: Int,
    val onAccent: Int
) {
    fun accentFor(mode: PomodoroMode): Int =
        if (mode == PomodoroMode.FOCUS) focusAccent else breakAccent

    companion object {
        val ALL: List<AppTheme> = listOf(
            AppTheme(
                id = "midnight_ink",
                nameResId = R.string.theme_midnight_ink,
                isLight = false,
                background = Color.parseColor("#0F1117"),
                surface = Color.parseColor("#181B24"),
                surfaceElevated = Color.parseColor("#232735"),
                textPrimary = Color.parseColor("#F4F4F6"),
                textSecondary = Color.parseColor("#949AB0"),
                focusAccent = Color.parseColor("#E87461"),
                breakAccent = Color.parseColor("#5CB89A"),
                ringTrack = Color.parseColor("#242836"),
                onAccent = Color.parseColor("#121214")
            ),
            AppTheme(
                id = "linen_clay",
                nameResId = R.string.theme_linen_clay,
                isLight = true,
                background = Color.parseColor("#F7F4EF"),
                surface = Color.parseColor("#EDE7DD"),
                surfaceElevated = Color.parseColor("#E3DBCE"),
                textPrimary = Color.parseColor("#1E1D1B"),
                textSecondary = Color.parseColor("#6E685F"),
                focusAccent = Color.parseColor("#C85A3A"),
                breakAccent = Color.parseColor("#3E7C6B"),
                ringTrack = Color.parseColor("#E2DACF"),
                onAccent = Color.parseColor("#FFFFFF")
            ),
            AppTheme(
                id = "sage_calm",
                nameResId = R.string.theme_sage_calm,
                isLight = true,
                background = Color.parseColor("#EEF2ED"),
                surface = Color.parseColor("#E1E8DF"),
                surfaceElevated = Color.parseColor("#D5DFD2"),
                textPrimary = Color.parseColor("#1B2A22"),
                textSecondary = Color.parseColor("#5C6F64"),
                focusAccent = Color.parseColor("#3F7352"),
                breakAccent = Color.parseColor("#4D7C8A"),
                ringTrack = Color.parseColor("#D6E0D4"),
                onAccent = Color.parseColor("#FFFFFF")
            ),
            AppTheme(
                id = "nordic_dusk",
                nameResId = R.string.theme_nordic_dusk,
                isLight = false,
                background = Color.parseColor("#131A27"),
                surface = Color.parseColor("#1C2537"),
                surfaceElevated = Color.parseColor("#263248"),
                textPrimary = Color.parseColor("#EBF0F7"),
                textSecondary = Color.parseColor("#8FA1BC"),
                focusAccent = Color.parseColor("#6E9EF5"),
                breakAccent = Color.parseColor("#6AD1C5"),
                ringTrack = Color.parseColor("#253147"),
                onAccent = Color.parseColor("#0D1522")
            ),
            AppTheme(
                id = "soft_lavender",
                nameResId = R.string.theme_soft_lavender,
                isLight = true,
                background = Color.parseColor("#F5F3F9"),
                surface = Color.parseColor("#EAE5F4"),
                surfaceElevated = Color.parseColor("#DED7EC"),
                textPrimary = Color.parseColor("#251F33"),
                textSecondary = Color.parseColor("#6B637E"),
                focusAccent = Color.parseColor("#735AE6"),
                breakAccent = Color.parseColor("#3D8B85"),
                ringTrack = Color.parseColor("#E1DAF0"),
                onAccent = Color.parseColor("#FFFFFF")
            ),
            AppTheme(
                id = "pure_onyx",
                nameResId = R.string.theme_pure_onyx,
                isLight = false,
                background = Color.parseColor("#000000"),
                surface = Color.parseColor("#121212"),
                surfaceElevated = Color.parseColor("#1E1E1E"),
                textPrimary = Color.parseColor("#FAFAFA"),
                textSecondary = Color.parseColor("#8E8E93"),
                focusAccent = Color.parseColor("#F2B84B"),
                breakAccent = Color.parseColor("#52C49B"),
                ringTrack = Color.parseColor("#1F1F22"),
                onAccent = Color.parseColor("#0A0A0A")
            )
        )

        fun fromId(id: String?): AppTheme =
            ALL.firstOrNull { it.id == id } ?: ALL.first()
    }
}
