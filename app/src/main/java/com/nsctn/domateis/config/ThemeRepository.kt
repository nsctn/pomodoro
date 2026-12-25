package com.nsctn.domateis.config

import android.content.Context
import android.graphics.Color
import com.nsctn.domateis.model.AppTheme
import org.json.JSONObject

/**
 * Renk temalarını `assets/config/themes.json` dosyasından okuyan ve önbelleğe alan tek sorumlu depo.
 * Geçersiz veya eksik dosya durumunda güvenli [AppTheme.DEFAULT] paletine düşer.
 */
object ThemeRepository {

    private const val ASSET_PATH = "config/themes.json"

    @Volatile
    private var cachedThemes: List<AppTheme>? = null

    fun all(context: Context): List<AppTheme> {
        cachedThemes?.let { return it }
        val parsed = loadFromAssets(context.applicationContext)
        val result = if (parsed.isNotEmpty()) parsed else listOf(AppTheme.DEFAULT)
        cachedThemes = result
        return result
    }

    fun findById(context: Context, id: String?): AppTheme {
        val themes = all(context)
        return themes.firstOrNull { it.id == id } ?: themes.first()
    }

    private fun loadFromAssets(context: Context): List<AppTheme> {
        val root = ConfigParsers.readAssetJson(context, ASSET_PATH) ?: return emptyList()
        val array = root.optJSONArray("themes") ?: return emptyList()
        val result = ArrayList<AppTheme>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            parseTheme(item)?.let { result.add(it) }
        }
        return result
    }

    private fun parseTheme(obj: JSONObject): AppTheme? = runCatching {
        val id = obj.getString("id").trim()
        if (id.isEmpty()) return null
        AppTheme(
            id = id,
            labels = ConfigParsers.parseLabels(obj, id),
            isLight = obj.optBoolean("isLight", false),
            background = Color.parseColor(obj.getString("background")),
            surface = Color.parseColor(obj.getString("surface")),
            surfaceElevated = Color.parseColor(obj.getString("surfaceElevated")),
            textPrimary = Color.parseColor(obj.getString("textPrimary")),
            textSecondary = Color.parseColor(obj.getString("textSecondary")),
            focusAccent = Color.parseColor(obj.getString("focusAccent")),
            breakAccent = Color.parseColor(obj.getString("breakAccent")),
            ringTrack = Color.parseColor(obj.getString("ringTrack")),
            onAccent = Color.parseColor(obj.getString("onAccent"))
        )
    }.getOrNull()
}
