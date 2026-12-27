package com.nsctn.domateis.util

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.nsctn.domateis.R

/**
 * Sıfır harici bağımlılık ve INTERNET izni gerektirmeden sistem paylaşım menüsünü
 * ve Google Play mağaza sayfasını açan yardımcı.
 */
object StoreActionHelper {

    fun playStoreWebUrl(context: Context): String =
        "https://play.google.com/store/apps/details?id=${context.packageName}"

    fun shareApp(context: Context) {
        val shareText = context.getString(R.string.share_app_text, playStoreWebUrl(context))
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_app_subject))
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(
            sendIntent,
            context.getString(R.string.share_app_chooser_title)
        )
        startSafely(context, chooser)
    }

    fun openStoreRating(context: Context) {
        val marketIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=${context.packageName}")
        )
        if (startSafely(context, marketIntent)) return

        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse(playStoreWebUrl(context))
        )
        if (!startSafely(context, webIntent)) {
            Toast.makeText(context, R.string.store_open_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun startSafely(context: Context, intent: Intent): Boolean {
        if (context !is Activity) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }
}
