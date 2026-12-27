package com.nsctn.domateis.config

import android.content.Context
import org.json.JSONObject

/**
 * `assets/config/` altındaki JSON yapılandırma dosyalarını sıfır dış bağımlılıkla okuyan yardımcılar.
 */
internal object ConfigParsers {

    fun readAssetJson(context: Context, assetPath: String): JSONObject? =
        runCatching {
            val content = context.assets.open(assetPath).bufferedReader().use { it.readText() }
            JSONObject(content)
        }.getOrNull()

    fun parseLabels(obj: JSONObject, fallback: String): Map<String, String> {
        val labelsObj = obj.optJSONObject("labels") ?: return mapOf("en" to fallback)
        val result = linkedMapOf<String, String>()
        val keys = labelsObj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = labelsObj.optString(key).trim()
            if (value.isNotEmpty()) {
                result[key] = value
            }
        }
        return if (result.isEmpty()) mapOf("en" to fallback) else result
    }
}
