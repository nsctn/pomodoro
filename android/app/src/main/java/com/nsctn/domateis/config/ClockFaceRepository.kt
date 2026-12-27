package com.nsctn.domateis.config

import android.content.Context
import com.nsctn.domateis.model.ClockFaceSpec
import com.nsctn.domateis.model.ClockShape
import com.nsctn.domateis.model.ClockTextWeight
import com.nsctn.domateis.model.TickStyle
import org.json.JSONObject

/**
 * Saat kadranı stillerini `assets/config/clock_faces.json` dosyasından okuyan tek sorumlu depo.
 * Geçersiz veya eksik dosya durumunda güvenli [ClockFaceSpec.DEFAULT] standardına düşer.
 */
object ClockFaceRepository {

    private const val ASSET_PATH = "config/clock_faces.json"

    @Volatile
    private var cachedFaces: List<ClockFaceSpec>? = null

    fun all(context: Context): List<ClockFaceSpec> {
        cachedFaces?.let { return it }
        val parsed = loadFromAssets(context.applicationContext)
        val result = if (parsed.isNotEmpty()) parsed else listOf(ClockFaceSpec.DEFAULT)
        cachedFaces = result
        return result
    }

    fun findById(context: Context, id: String?): ClockFaceSpec {
        val faces = all(context)
        return faces.firstOrNull { it.id == id } ?: faces.first()
    }

    private fun loadFromAssets(context: Context): List<ClockFaceSpec> {
        val root = ConfigParsers.readAssetJson(context, ASSET_PATH) ?: return emptyList()
        val array = root.optJSONArray("clockFaces") ?: return emptyList()
        val result = ArrayList<ClockFaceSpec>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            parseClockFace(item)?.let { result.add(it) }
        }
        return result
    }

    private fun parseClockFace(obj: JSONObject): ClockFaceSpec? = runCatching {
        val id = obj.getString("id").trim()
        if (id.isEmpty()) return null
        ClockFaceSpec(
            id = id,
            labels = ConfigParsers.parseLabels(obj, id),
            shape = ClockShape.fromKey(obj.optString("shape")),
            cornerRadiusRatio = obj.optDouble("cornerRadiusRatio", 0.0).toFloat().coerceIn(0f, 0.48f),
            trackStrokeDp = obj.optDouble("trackStrokeDp", 3.5).toFloat().coerceIn(1f, 12f),
            progressStrokeDp = obj.optDouble("progressStrokeDp", 6.5).toFloat().coerceIn(2f, 16f),
            tickStyle = TickStyle.fromKey(obj.optString("tickStyle")),
            showTipDot = obj.optBoolean("showTipDot", true),
            tipDotRadiusDp = obj.optDouble("tipDotRadiusDp", 4.5).toFloat().coerceIn(0f, 10f),
            timeTextSizeSp = obj.optDouble("timeTextSizeSp", 60.0).toFloat().coerceIn(36f, 76f),
            timeWeight = ClockTextWeight.fromKey(obj.optString("timeWeight")),
            showSubtitle = obj.optBoolean("showSubtitle", true)
        )
    }.getOrNull()
}
