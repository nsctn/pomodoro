package com.nsctn.domateis.ui

import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.nsctn.domateis.R
import com.nsctn.domateis.model.AppTheme

/**
 * DoMateIs isminin kökenini, Pomodoro tekniğinin kısa tarihçesini,
 * nasıl kullanılacağını ve gizlilik ilkelerini editoryal düzende gösteren alt panel.
 */
object InfoDialog {

    fun show(context: Context, theme: AppTheme) {
        val (dialog: Dialog, root: LinearLayout) = UiEffects.createSheetDialog(
            context = context,
            theme = theme,
            canceledOnTouchOutside = true
        )

        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val ripple = UiEffects.rippleColor(theme)

        // Üst Başlık + Logo + Kapat
        val headerRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(10))
        }

        val logoView = ImageView(context).apply {
            setImageResource(R.drawable.app_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF0F1117.toInt())
            }
            clipToOutline = true
        }
        headerRow.addView(logoView, LinearLayout.LayoutParams(dp(34), dp(34)).apply {
            marginEnd = dp(12)
        })

        headerRow.addView(TextView(context).apply {
            text = context.getString(R.string.info_dialog_title)
            textSize = 19.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        val closeBtn = TextView(context).apply {
            text = "×"
            textSize = 22f
            gravity = Gravity.CENTER
            contentDescription = context.getString(R.string.action_close)
            setTextColor(theme.textSecondary)
            background = UiEffects.circleRipple(Color.TRANSPARENT, ripple)
            UiEffects.attachPressScale(this, 0.90f)
            setOnClickListener { dialog.dismiss() }
        }
        headerRow.addView(closeBtn, LinearLayout.LayoutParams(dp(48), dp(48)))
        root.addView(headerRow)

        // 1. Neden DoMateIs & Tarihçe
        root.addView(sectionLabel(context, context.getString(R.string.info_section_origin), theme, dp(4)))
        root.addView(bodyText(context, context.getString(R.string.info_origin_body), theme.textPrimary))

        root.addView(UiEffects.hairlineDivider(context, theme, verticalMarginDp = 14))

        // 2. Nasıl Kullanılır?
        root.addView(sectionLabel(context, context.getString(R.string.info_section_how), theme, 0))
        root.addView(bodyText(context, context.getString(R.string.info_step_1), theme.textPrimary))
        root.addView(bodyText(context, context.getString(R.string.info_step_2), theme.textPrimary).apply {
            setPadding(0, dp(6), 0, dp(6))
        })
        root.addView(bodyText(context, context.getString(R.string.info_step_3), theme.textPrimary))

        root.addView(UiEffects.hairlineDivider(context, theme, verticalMarginDp = 14))

        // 3. Pratik Hareketler
        root.addView(sectionLabel(context, context.getString(R.string.info_section_tips), theme, 0))
        root.addView(bodyText(context, context.getString(R.string.info_tips_body), theme.textSecondary))

        root.addView(UiEffects.hairlineDivider(context, theme, verticalMarginDp = 14))

        // 4. Gizlilik & Çevrimdışı Çalışma
        root.addView(sectionLabel(context, context.getString(R.string.info_section_privacy), theme, 0))
        root.addView(bodyText(context, context.getString(R.string.info_privacy_body), theme.textSecondary))

        // Kapat butonu (ThemePickerDialog ile tutarlı sakin stil)
        val closeAction = TextView(context).apply {
            text = context.getString(R.string.close)
            textSize = 14.5f
            gravity = Gravity.CENTER
            minHeight = dp(48)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setTextColor(theme.textPrimary)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = UiEffects.roundedRipple(
                fillColor = theme.surfaceElevated,
                cornerRadiusPx = 999f * d,
                rippleColor = ripple
            )
            UiEffects.attachPressScale(this, 0.97f)
            setOnClickListener { dialog.dismiss() }
        }
        root.addView(closeAction, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(18)
        })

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

    private fun bodyText(context: Context, content: String, color: Int): TextView =
        TextView(context).apply {
            text = content
            textSize = 13.5f
            setLineSpacing(0f, 1.28f)
            setTextColor(color)
        }
}
