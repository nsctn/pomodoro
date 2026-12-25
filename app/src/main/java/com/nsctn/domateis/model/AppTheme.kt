package com.nsctn.domateis.model

import android.graphics.Color
import java.util.Locale

/**
 * Uygulama renk paleti modeli.
 *
 * Temalar `assets/config/themes.json` üzerinden yüklenir; bu sınıf yalnızca renk verisini ve
 * güvenli varsayılan paleti tutar (SRP).
 */
data class AppTheme(
    val id: String,
    val labels: Map<String, String>,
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

    fun labelFor(locale: Locale = Locale.getDefault()): String =
        labels[locale.language] ?: labels["en"] ?: labels.values.firstOrNull() ?: id

    companion object {
        val DEFAULT = AppTheme(
            id = "midnight_ink",
            labels = mapOf("en" to "Midnight Ink", "tr" to "Gece Mürekkebi"),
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
        )
    }
}
