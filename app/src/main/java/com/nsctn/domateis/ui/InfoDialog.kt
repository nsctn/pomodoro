package com.nsctn.domateis.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.Window
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nsctn.domateis.R
import com.nsctn.domateis.model.AppTheme

/**
 * DoMateIs isminin kökenini, Pomodoro tekniğinin kısa tarihçesini,
 * nasıl kullanılacağını ve gizlilik ilkelerini gösteren bilgi penceresi.
 */
object InfoDialog {

    fun show(context: Context, theme: AppTheme) {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(20), dp(22), dp(16))
            background = GradientDrawable().apply {
                setColor(theme.surface)
                cornerRadius = 28f * d
                setStroke(dp(1), theme.surfaceElevated)
            }
        }

        // Üst Başlık + Logo
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(12))
        }

        val logoView = ImageView(context).apply {
            setImageResource(R.drawable.app_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
            }
            clipToOutline = true
        }
        headerRow.addView(logoView, LinearLayout.LayoutParams(dp(36), dp(36)).apply {
            marginEnd = dp(12)
        })

        headerRow.addView(TextView(context).apply {
            text = context.getString(R.string.info_dialog_title)
            textSize = 19f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        })
        root.addView(headerRow)

        // 1. Neden DoMateIs & Tarihçe
        root.addView(sectionLabel(context, context.getString(R.string.info_section_origin), theme, dp(4)))
        root.addView(cardBox(context, theme, d, dp(14), dp(12)).apply {
            addView(bodyText(context, context.getString(R.string.info_origin_body), theme.textPrimary))
        })

        // 2. Nasıl Kullanılır?
        root.addView(sectionLabel(context, context.getString(R.string.info_section_how), theme, dp(14)))
        root.addView(cardBox(context, theme, d, dp(14), dp(12)).apply {
            addView(bodyText(context, context.getString(R.string.info_step_1), theme.textPrimary))
            addView(bodyText(context, context.getString(R.string.info_step_2), theme.textPrimary).apply {
                setPadding(0, dp(6), 0, dp(6))
            })
            addView(bodyText(context, context.getString(R.string.info_step_3), theme.textPrimary))
        })

        // 3. Pratik Hareketler
        root.addView(sectionLabel(context, context.getString(R.string.info_section_tips), theme, dp(14)))
        root.addView(cardBox(context, theme, d, dp(14), dp(12)).apply {
            addView(bodyText(context, context.getString(R.string.info_tips_body), theme.textSecondary))
        })

        // 4. Gizlilik & Çevrimdışı Çalışma
        root.addView(sectionLabel(context, context.getString(R.string.info_section_privacy), theme, dp(14)))
        root.addView(cardBox(context, theme, d, dp(14), dp(12)).apply {
            addView(bodyText(context, context.getString(R.string.info_privacy_body), theme.textSecondary))
        })

        // Kapat butonu
        root.addView(TextView(context).apply {
            text = context.getString(R.string.close)
            textSize = 14f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.onAccent)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = GradientDrawable().apply {
                setColor(theme.focusAccent)
                cornerRadius = 999f * d
            }
            setOnClickListener { dialog.dismiss() }
        }, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(16)
        })

        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            addView(root)
        }

        dialog.setContentView(scroll)
        val widthPx = (context.resources.displayMetrics.widthPixels * 0.90f)
            .toInt()
            .coerceAtMost(dp(420))
        dialog.window?.setLayout(widthPx, LinearLayout.LayoutParams.WRAP_CONTENT)
        dialog.show()
    }

    private fun sectionLabel(context: Context, title: String, theme: AppTheme, topPadding: Int): TextView =
        TextView(context).apply {
            text = title
            textSize = 11f
            letterSpacing = 0.12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.focusAccent)
            setPadding(0, topPadding, 0, (6 * context.resources.displayMetrics.density).toInt())
        }

    private fun cardBox(
        context: Context,
        theme: AppTheme,
        density: Float,
        padH: Int,
        padV: Int
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(padH, padV, padH, padV)
        background = GradientDrawable().apply {
            setColor(theme.background)
            cornerRadius = 16f * density
            setStroke((1 * density).toInt(), theme.surfaceElevated)
        }
    }

    private fun bodyText(context: Context, content: String, color: Int): TextView =
        TextView(context).apply {
            text = content
            textSize = 13f
            setLineSpacing(0f, 1.25f)
            setTextColor(color)
        }
}
