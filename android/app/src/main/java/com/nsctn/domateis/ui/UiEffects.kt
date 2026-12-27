package com.nsctn.domateis.ui

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.nsctn.domateis.model.AppTheme
import kotlin.math.max

/**
 * Sade, tutarlı ve dokunsal (tactile) arayüz etkileşimleri ile ortak Bottom Sheet yardımcıları.
 */
object UiEffects {

    fun rippleColor(theme: AppTheme): Int =
        if (theme.isLight) Color.argb(26, 0, 0, 0) else Color.argb(38, 255, 255, 255)

    fun roundedRipple(
        fillColor: Int,
        cornerRadiusPx: Float,
        rippleColor: Int,
        strokeWidthPx: Int = 0,
        strokeColor: Int = Color.TRANSPARENT
    ): Drawable {
        val content = GradientDrawable().apply {
            setColor(fillColor)
            cornerRadius = cornerRadiusPx
            if (strokeWidthPx > 0) {
                setStroke(strokeWidthPx, strokeColor)
            }
        }
        val mask = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = cornerRadiusPx
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    fun circleRipple(
        fillColor: Int,
        rippleColor: Int,
        strokeWidthPx: Int = 0,
        strokeColor: Int = Color.TRANSPARENT
    ): Drawable {
        val content = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
            if (strokeWidthPx > 0) {
                setStroke(strokeWidthPx, strokeColor)
            }
        }
        val mask = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.WHITE)
        }
        return RippleDrawable(ColorStateList.valueOf(rippleColor), content, mask)
    }

    @SuppressLint("ClickableViewAccessibility")
    fun attachPressScale(view: View, pressedScale: Float = 0.95f) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(pressedScale)
                        .scaleY(pressedScale)
                        .setDuration(90L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().cancel()
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(140L)
                        .setInterpolator(DecelerateInterpolator())
                        .start()
                }
            }
            false
        }
    }

    fun hairlineDivider(context: Context, theme: AppTheme, verticalMarginDp: Int = 12): View {
        val d = context.resources.displayMetrics.density
        val dividerColor = Color.argb(
            if (theme.isLight) 120 else 160,
            Color.red(theme.surfaceElevated),
            Color.green(theme.surfaceElevated),
            Color.blue(theme.surfaceElevated)
        )
        return View(context).apply {
            setBackgroundColor(dividerColor)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                max(1, (0.8f * d).toInt())
            ).apply {
                val m = (verticalMarginDp * d).toInt()
                setMargins(0, m, 0, m)
            }
        }
    }

    fun createSheetDialog(
        context: Context,
        theme: AppTheme,
        canceledOnTouchOutside: Boolean = true
    ): Pair<Dialog, LinearLayout> {
        val dialog = Dialog(context)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.46f)
        }
        dialog.setCanceledOnTouchOutside(canceledOnTouchOutside)

        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()

        val sheetRadius = 28f * d
        val sheetBg = GradientDrawable().apply {
            setColor(theme.surface)
            cornerRadii = floatArrayOf(
                sheetRadius, sheetRadius,
                sheetRadius, sheetRadius,
                0f, 0f,
                0f, 0f
            )
            setStroke(max(1, dp(1)), theme.surfaceElevated)
        }

        val sheetContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = sheetBg
            setPadding(dp(22), dp(10), dp(22), dp(22))
        }

        // Üst sürükleme çubuğu (Bottom Sheet göstergesi)
        val handle = View(context).apply {
            background = GradientDrawable().apply {
                setColor(theme.surfaceElevated)
                cornerRadius = 999f * d
            }
        }
        sheetContainer.addView(handle, LinearLayout.LayoutParams(dp(38), dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(14)
        })

        fun applySheetWindowWidth(config: Configuration? = null) {
            val dm = context.resources.displayMetrics
            val maxSheetWidthPx = (480f * dm.density).toInt()
            val screenWidthDp = config?.screenWidthDp ?: context.resources.configuration.screenWidthDp
            val isWiderThanMax = if (
                (screenWidthDp != Configuration.SCREEN_WIDTH_DP_UNDEFINED) &&
                (screenWidthDp > 0)
            ) {
                screenWidthDp > 480
            } else {
                dm.widthPixels > maxSheetWidthPx
            }
            val targetWidth = if (isWiderThanMax) maxSheetWidthPx else ViewGroup.LayoutParams.MATCH_PARENT
            dialog.window?.let { win ->
                if (win.attributes?.width != targetWidth) {
                    win.setLayout(targetWidth, ViewGroup.LayoutParams.WRAP_CONTENT)
                }
            }
        }

        val decorLayoutListener = View.OnLayoutChangeListener { _, left, _, right, _, oldLeft, _, oldRight, _ ->
            if ((right - left) != (oldRight - oldLeft)) {
                dialog.window?.decorView?.post { applySheetWindowWidth() }
            }
        }

        val scroll = object : ScrollView(context) {
            override fun onAttachedToWindow() {
                super.onAttachedToWindow()
                dialog.window?.decorView?.addOnLayoutChangeListener(decorLayoutListener)
                applySheetWindowWidth()
            }

            override fun onDetachedFromWindow() {
                dialog.window?.decorView?.removeOnLayoutChangeListener(decorLayoutListener)
                super.onDetachedFromWindow()
            }

            override fun onConfigurationChanged(newConfig: Configuration) {
                super.onConfigurationChanged(newConfig)
                applySheetWindowWidth(newConfig)
                post { applySheetWindowWidth() }
            }

            override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
                val maxWidthPx = (480f * resources.displayMetrics.density).toInt()
                val specWidth = MeasureSpec.getSize(widthMeasureSpec)
                val specMode = MeasureSpec.getMode(widthMeasureSpec)
                val cappedSpec = if (specMode != MeasureSpec.UNSPECIFIED && specWidth > maxWidthPx) {
                    MeasureSpec.makeMeasureSpec(maxWidthPx, MeasureSpec.EXACTLY)
                } else {
                    widthMeasureSpec
                }
                super.onMeasure(cappedSpec, heightMeasureSpec)
            }
        }.apply {
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(
                sheetContainer,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }

        dialog.setContentView(
            scroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL
            )
        )

        dialog.window?.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
        applySheetWindowWidth()

        sheetContainer.translationY = 48f * d
        sheetContainer.alpha = 0f
        sheetContainer.post {
            sheetContainer.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(220L)
                .setInterpolator(DecelerateInterpolator())
                .start()
        }

        return dialog to sheetContainer
    }

    /**
     * İkon + etiket içeren, minimum 48dp dokunma alanlı sakin aksiyon düğmesi oluşturur.
     */
    fun createActionPill(
        context: Context,
        theme: AppTheme,
        iconResId: Int,
        label: String,
        accessibilityLabel: String,
        onClick: () -> Unit
    ): LinearLayout {
        val d = context.resources.displayMetrics.density
        fun dp(v: Int): Int = (v * d).toInt()
        val ripple = rippleColor(theme)

        val borderColor = Color.argb(
            if (theme.isLight) 110 else 150,
            Color.red(theme.surfaceElevated),
            Color.green(theme.surfaceElevated),
            Color.blue(theme.surfaceElevated)
        )

        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            minimumHeight = dp(48)
            isClickable = true
            isFocusable = true
            contentDescription = accessibilityLabel
            setPadding(dp(14), dp(10), dp(14), dp(10))
            background = roundedRipple(
                fillColor = Color.TRANSPARENT,
                cornerRadiusPx = 14f * d,
                rippleColor = ripple,
                strokeWidthPx = max(1, dp(1)),
                strokeColor = borderColor
            )
            attachPressScale(this, 0.96f)

            val iconView = ImageView(context).apply {
                setImageResource(iconResId)
                setColorFilter(theme.focusAccent)
                scaleType = ImageView.ScaleType.FIT_CENTER
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }
            addView(iconView, LinearLayout.LayoutParams(dp(18), dp(18)).apply {
                marginEnd = dp(8)
            })

            addView(TextView(context).apply {
                text = label
                textSize = 13.5f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setTextColor(theme.textPrimary)
                maxLines = 1
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })

            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onClick()
            }
        }
    }
}
