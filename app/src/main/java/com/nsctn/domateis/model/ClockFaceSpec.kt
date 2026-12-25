package com.nsctn.domateis.model

import java.util.Locale

enum class ClockShape(val key: String) {
    CIRCLE("circle"),
    SQUIRCLE("squircle");

    companion object {
        fun fromKey(key: String?): ClockShape =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CIRCLE
    }
}

enum class TickStyle(val key: String) {
    WATCH_60("watch_60"),
    QUARTERS_12("quarters_12"),
    NONE("none");

    companion object {
        fun fromKey(key: String?): TickStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: WATCH_60
    }
}

enum class ClockTextWeight(val key: String, val fontFamily: String) {
    LIGHT("light", "sans-serif-light"),
    REGULAR("regular", "sans-serif"),
    MEDIUM("medium", "sans-serif-medium");

    companion object {
        fun fromKey(key: String?): ClockTextWeight =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: LIGHT
    }
}

/**
 * Saat kadranının geometri, çizgi kalınlığı, çentik ve tipografi standardını tanımlayan
 * değişmez (immutable) yapılandırma modeli.
 *
 * Varsayılan değerler `assets/config/clock_faces.json` dosyasından okunur; yeni saat stilleri
 * çizim koduna dokunulmadan yalnızca konfigürasyon dosyası üzerinden eklenebilir (OCP).
 */
data class ClockFaceSpec(
    val id: String,
    val labels: Map<String, String>,
    val shape: ClockShape,
    val cornerRadiusRatio: Float,
    val trackStrokeDp: Float,
    val progressStrokeDp: Float,
    val tickStyle: TickStyle,
    val showTipDot: Boolean,
    val tipDotRadiusDp: Float,
    val timeTextSizeSp: Float,
    val timeWeight: ClockTextWeight,
    val showSubtitle: Boolean
) {
    fun labelFor(locale: Locale = Locale.getDefault()): String =
        labels[locale.language] ?: labels["en"] ?: labels.values.firstOrNull() ?: id

    companion object {
        val DEFAULT = ClockFaceSpec(
            id = "watch_classic",
            labels = mapOf("en" to "Classic Dial", "tr" to "Klasik Kadran"),
            shape = ClockShape.CIRCLE,
            cornerRadiusRatio = 0f,
            trackStrokeDp = 3.5f,
            progressStrokeDp = 6.5f,
            tickStyle = TickStyle.WATCH_60,
            showTipDot = true,
            tipDotRadiusDp = 4.5f,
            timeTextSizeSp = 60f,
            timeWeight = ClockTextWeight.LIGHT,
            showSubtitle = true
        )
    }
}
