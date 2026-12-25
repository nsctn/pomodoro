package com.nsctn.domateis.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import com.nsctn.domateis.R
import com.nsctn.domateis.model.AppTheme
import com.nsctn.domateis.model.ClockFaceSpec
import com.nsctn.domateis.model.ClockShape
import com.nsctn.domateis.model.PomodoroMode
import com.nsctn.domateis.model.TickStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Saate uzun basıldığında açılan, arka planı bulanıklaştırıp saati öne çıkaran
 * ve etrafında dairesel seçim bileziği (orbital halo) sunan canlı kadran seçici.
 *
 * Sıfır dış bağımlılıkla çalışır; tüm saat stilleri dışarıdan verilir (DIP/OCP).
 */
class ClockStyleOverlay private constructor(
    private val hostContainer: FrameLayout,
    private val blurTarget: View,
    private val anchorTimerView: CircularTimerView,
    private val clockFaces: List<ClockFaceSpec>,
    initialSpec: ClockFaceSpec,
    private val theme: AppTheme,
    private val mode: PomodoroMode,
    initialProgress: Float,
    initialTimeText: String,
    initialSubtitleText: String,
    private val onSpecPreviewed: (ClockFaceSpec) -> Unit,
    private val onDismissed: (ClockFaceSpec) -> Unit
) {

    private val context: Context = hostContainer.context
    private val density: Float = context.resources.displayMetrics.density
    private val accent: Int = theme.accentFor(mode)

    private var selectedSpec: ClockFaceSpec = initialSpec
    private var dismissing = false
    private var backCallback: Any? = null
    private var previousBlurTargetA11y: Int = View.IMPORTANT_FOR_ACCESSIBILITY_AUTO

    private val overlayRoot: FrameLayout
    private val previewClock: CircularTimerView
    private val haloRing: HaloRingView
    private val titlePill: TextView
    private val hintLabel: TextView
    private val nodeViews = linkedMapOf<ClockFaceSpec, FrameLayout>()
    private val glyphViews = linkedMapOf<ClockFaceSpec, ClockGlyphView>()

    private var anchorCenterX = 0f
    private var anchorCenterY = 0f
    private var anchorSize = 0
    private var targetCx = 0f
    private var targetCy = 0f
    private var targetScale = 0.78f
    private var orbitRadius = 0f

    init {
        val hostW = hostContainer.width.coerceAtLeast(context.resources.displayMetrics.widthPixels)
        val hostH = hostContainer.height.coerceAtLeast(context.resources.displayMetrics.heightPixels)

        val hostLoc = IntArray(2)
        val anchorLoc = IntArray(2)
        hostContainer.getLocationInWindow(hostLoc)
        anchorTimerView.getLocationInWindow(anchorLoc)

        anchorSize = anchorTimerView.width.coerceAtLeast(dp(228))
        anchorCenterX = (anchorLoc[0] - hostLoc[0]) + anchorSize / 2f
        anchorCenterY = (anchorLoc[1] - hostLoc[1]) + anchorSize / 2f

        targetCx = hostW / 2f
        targetCy = hostH / 2f

        val nodeSizePx = dp(52)
        val safeMarginPx = dp(18)
        val gapBetweenClockAndNode = dp(16)
        val minDim = min(hostW, hostH).toFloat()
        val maxOrbit = (minDim / 2f) - (nodeSizePx / 2f) - safeMarginPx

        val desiredScaledDiameter = min(
            anchorSize * 0.76f,
            (maxOrbit - nodeSizePx / 2f - gapBetweenClockAndNode) * 2f
        ).coerceAtLeast(dp(160).toFloat())

        targetScale = (desiredScaledDiameter / anchorSize.toFloat()).coerceIn(0.55f, 0.85f)
        orbitRadius = (desiredScaledDiameter / 2f) + gapBetweenClockAndNode + (nodeSizePx / 2f)

        val scrimColor = Color.argb(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 140 else 198,
            Color.red(theme.background),
            Color.green(theme.background),
            Color.blue(theme.background)
        )

        overlayRoot = FrameLayout(context).apply {
            setBackgroundColor(scrimColor)
            alpha = 0f
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            setOnClickListener { dismiss() }
            setOnKeyListener { _, keyCode, event ->
                if (keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    dismiss()
                    true
                } else {
                    false
                }
            }
        }

        // 1. İnce dairesel bilezik halkası
        haloRing = HaloRingView(context, targetCx, targetCy, orbitRadius, theme.textSecondary).apply {
            alpha = 0f
            scaleX = 0.86f
            scaleY = 0.86f
        }
        overlayRoot.addView(
            haloRing,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        // 2. Öne çıkarılmış canlı saat önizlemesi
        previewClock = CircularTimerView(context).apply {
            applySpec(initialSpec)
            applyColors(
                trackColor = theme.ringTrack,
                accentColor = accent,
                primaryTextColor = theme.textPrimary,
                secondaryTextColor = theme.textSecondary
            )
            progress = initialProgress
            timeText = initialTimeText
            subtitleText = initialSubtitleText
            contentDescription = context.getString(R.string.clock_overlay_apply_desc)
            UiEffects.attachPressScale(this, 0.96f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                dismiss()
            }
        }
        val clockLp = FrameLayout.LayoutParams(anchorSize, anchorSize).apply {
            leftMargin = (anchorCenterX - anchorSize / 2f).toInt()
            topMargin = (anchorCenterY - anchorSize / 2f).toInt()
        }
        overlayRoot.addView(previewClock, clockLp)

        // 3. Aktif stil adı rozeti (bileziğin üstünde)
        titlePill = TextView(context).apply {
            text = initialSpec.labelFor()
            textSize = 14f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.04f
            setTextColor(theme.textPrimary)
            gravity = Gravity.CENTER
            setPadding(dp(18), dp(9), dp(18), dp(9))
            background = GradientDrawable().apply {
                setColor(theme.surface)
                cornerRadius = 999f * density
                setStroke(dp(1), theme.surfaceElevated)
            }
            alpha = 0f
        }
        val titleTop = (targetCy - orbitRadius - dp(72)).toInt().coerceAtLeast(dp(56))
        overlayRoot.addView(
            titlePill,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = titleTop
            }
        )

        // 4. Alt onay ipucu
        hintLabel = TextView(context).apply {
            text = context.getString(R.string.clock_overlay_hint)
            textSize = 12f
            setTextColor(theme.textSecondary)
            gravity = Gravity.CENTER
            alpha = 0f
        }
        val hintTop = (targetCy + orbitRadius + dp(46)).toInt().coerceAtMost(hostH - dp(64))
        overlayRoot.addView(
            hintLabel,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER_HORIZONTAL
            ).apply {
                topMargin = hintTop
            }
        )

        // 5. Saat etrafında dairesel seçim bileziği düğmeleri
        val count = clockFaces.size.coerceAtLeast(1)
        val startAngleDeg = if (count == 4) -45.0 else -90.0
        val stepDeg = 360.0 / count
        val ripple = UiEffects.rippleColor(theme)

        clockFaces.forEachIndexed { index, spec ->
            val angleRad = (startAngleDeg + stepDeg * index) * PI / 180.0
            val nodeCx = targetCx + orbitRadius * cos(angleRad).toFloat()
            val nodeCy = targetCy + orbitRadius * sin(angleRad).toFloat()

            val glyph = ClockGlyphView(context, spec).apply {
                isClickable = false
                isFocusable = false
            }
            glyphViews[spec] = glyph

            val node = FrameLayout(context).apply {
                contentDescription = spec.labelFor()
                isClickable = true
                isFocusable = true
                alpha = 0f
                scaleX = 0.55f
                scaleY = 0.55f
                background = UiEffects.circleRipple(theme.surface, ripple)
                addView(
                    glyph,
                    FrameLayout.LayoutParams(dp(26), dp(26), Gravity.CENTER)
                )
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    selectSpec(spec)
                }
            }
            nodeViews[spec] = node

            val lp = FrameLayout.LayoutParams(nodeSizePx, nodeSizePx).apply {
                leftMargin = (nodeCx - nodeSizePx / 2f).toInt()
                topMargin = (nodeCy - nodeSizePx / 2f).toInt()
            }
            overlayRoot.addView(node, lp)
        }

        refreshNodeStyles(animate = false)
        attachAndAnimateIn()
    }

    /**
     * Sayaç çalışırken öne çıkan önizleme saatini de gerçek zamanlı güncel tutar.
     */
    fun updateLiveTimer(progress: Float, timeText: String, subtitleText: String) {
        if (dismissing) return
        previewClock.progress = progress
        previewClock.timeText = timeText
        previewClock.subtitleText = subtitleText
    }

    fun dismiss() {
        if (dismissing) return
        dismissing = true

        unregisterBackHandler()
        clearBackgroundBlur()
        anchorTimerView.visibility = View.VISIBLE

        overlayRoot.animate()
            .alpha(0f)
            .setDuration(190L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        previewClock.animate()
            .translationX(0f)
            .translationY(0f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(200L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                hostContainer.removeView(overlayRoot)
                onDismissed(selectedSpec)
            }
            .start()
    }

    private fun selectSpec(spec: ClockFaceSpec) {
        if (selectedSpec.id == spec.id) return
        selectedSpec = spec
        previewClock.applySpec(spec)
        onSpecPreviewed(spec)
        refreshNodeStyles(animate = true)

        titlePill.animate().cancel()
        titlePill.animate()
            .alpha(0.35f)
            .setDuration(80L)
            .withEndAction {
                titlePill.text = spec.labelFor()
                titlePill.animate().alpha(1f).setDuration(140L).start()
            }
            .start()
    }

    private fun refreshNodeStyles(animate: Boolean) {
        val ripple = UiEffects.rippleColor(theme)
        nodeViews.forEach { (spec, node) ->
            val selected = spec.id == selectedSpec.id
            node.background = UiEffects.circleRipple(
                fillColor = if (selected) theme.surfaceElevated else theme.surface,
                rippleColor = ripple,
                strokeWidthPx = dp(if (selected) 2 else 1),
                strokeColor = if (selected) accent else theme.surfaceElevated
            )
            glyphViews[spec]?.setStrokeColor(if (selected) accent else theme.textSecondary)

            if (animate) {
                val target = if (selected) 1.12f else 1.0f
                node.animate()
                    .scaleX(target)
                    .scaleY(target)
                    .setDuration(180L)
                    .setInterpolator(OvershootInterpolator(1.3f))
                    .start()
            }
        }
    }

    private fun attachAndAnimateIn() {
        applyBackgroundBlur()
        anchorTimerView.visibility = View.INVISIBLE
        hostContainer.addView(
            overlayRoot,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        overlayRoot.requestFocus()
        registerBackHandler()

        val dx = targetCx - anchorCenterX
        val dy = targetCy - anchorCenterY

        overlayRoot.animate()
            .alpha(1f)
            .setDuration(220L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        previewClock.animate()
            .translationX(dx)
            .translationY(dy)
            .scaleX(targetScale)
            .scaleY(targetScale)
            .setDuration(260L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        haloRing.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(280L)
            .setInterpolator(DecelerateInterpolator())
            .start()

        titlePill.animate()
            .alpha(1f)
            .setStartDelay(70L)
            .setDuration(220L)
            .start()

        hintLabel.animate()
            .alpha(1f)
            .setStartDelay(100L)
            .setDuration(220L)
            .start()

        nodeViews.entries.forEachIndexed { index, (spec, node) ->
            val endScale = if (spec.id == selectedSpec.id) 1.12f else 1.0f
            node.animate()
                .alpha(1f)
                .scaleX(endScale)
                .scaleY(endScale)
                .setStartDelay(55L + index * 32L)
                .setDuration(260L)
                .setInterpolator(OvershootInterpolator(1.15f))
                .start()
        }
    }

    private fun applyBackgroundBlur() {
        previousBlurTargetA11y = blurTarget.importantForAccessibility
        blurTarget.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurTarget.setRenderEffect(
                RenderEffect.createBlurEffect(20f, 20f, Shader.TileMode.CLAMP)
            )
        }
    }

    private fun clearBackgroundBlur() {
        blurTarget.importantForAccessibility = previousBlurTargetA11y
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurTarget.setRenderEffect(null)
        }
    }

    private fun registerBackHandler() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val dispatcher = hostContainer.findOnBackInvokedDispatcher() ?: return
            val cb = OnBackInvokedCallback { dismiss() }
            backCallback = cb
            dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, cb)
        }
    }

    private fun unregisterBackHandler() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val cb = backCallback as? OnBackInvokedCallback ?: return
            backCallback = null
            hostContainer.findOnBackInvokedDispatcher()?.unregisterOnBackInvokedCallback(cb)
        }
    }

    private fun dp(value: Int): Int = (value * density).toInt()

    /**
     * Seçim bileziğinin ince kesikli yörünge halkası.
     */
    private class HaloRingView(
        context: Context,
        private val cx: Float,
        private val cy: Float,
        private val radius: Float,
        tintColor: Int
    ) : View(context) {
        private val d = resources.displayMetrics.density
        private val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.2f * d
            color = Color.argb(65, Color.red(tintColor), Color.green(tintColor), Color.blue(tintColor))
            pathEffect = DashPathEffect(floatArrayOf(4f * d, 5f * d), 0f)
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.drawCircle(cx, cy, radius, ringPaint)
        }
    }

    /**
     * Her [ClockFaceSpec] stilini yörünge düğmesinin içinde canlı minyatür kadran olarak çizer.
     */
    private class ClockGlyphView(
        context: Context,
        private val spec: ClockFaceSpec
    ) : View(context) {
        private val d = resources.displayMetrics.density
        private val bounds = RectF()
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeWidth = (if (spec.progressStrokeDp >= 7.5f) 2.6f else 1.8f) * d
        }
        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }

        fun setStrokeColor(color: Int) {
            paint.color = color
            dotPaint.color = color
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val pad = 3.5f * d
            bounds.set(pad, pad, width - pad, height - pad)
            val cx = width / 2f
            val cy = height / 2f
            val r = (min(width, height) / 2f) - pad

            when (spec.shape) {
                ClockShape.CIRCLE -> canvas.drawCircle(cx, cy, r, paint)
                ClockShape.SQUIRCLE -> {
                    val cr = (bounds.width() * spec.cornerRadiusRatio).coerceAtLeast(4f * d)
                    canvas.drawRoundRect(bounds, cr, cr, paint)
                }
            }

            // Çentik tarzını minyatür ölçekte yansıt
            val tickCount = when (spec.tickStyle) {
                TickStyle.WATCH_60 -> 8
                TickStyle.QUARTERS_12 -> 4
                TickStyle.NONE -> 0
            }
            if (tickCount > 0) {
                val origWidth = paint.strokeWidth
                paint.strokeWidth = 1.2f * d
                val outerR = r - 2.6f * d
                val innerR = outerR - 2.4f * d
                for (i in 0 until tickCount) {
                    val angle = -PI / 2.0 + (2.0 * PI * i / tickCount)
                    val ca = cos(angle).toFloat()
                    val sa = sin(angle).toFloat()
                    canvas.drawLine(
                        cx + innerR * ca,
                        cy + innerR * sa,
                        cx + outerR * ca,
                        cy + outerR * sa,
                        paint
                    )
                }
                paint.strokeWidth = origWidth
            }

            if (spec.showTipDot) {
                canvas.drawCircle(cx, bounds.top, 2.2f * d, dotPaint)
            }
        }
    }

    companion object {
        fun show(
            hostContainer: FrameLayout,
            blurTarget: View,
            anchorTimerView: CircularTimerView,
            clockFaces: List<ClockFaceSpec>,
            currentSpec: ClockFaceSpec,
            theme: AppTheme,
            mode: PomodoroMode,
            progress: Float,
            timeText: String,
            subtitleText: String,
            onSpecPreviewed: (ClockFaceSpec) -> Unit,
            onDismissed: (ClockFaceSpec) -> Unit
        ): ClockStyleOverlay = ClockStyleOverlay(
            hostContainer = hostContainer,
            blurTarget = blurTarget,
            anchorTimerView = anchorTimerView,
            clockFaces = clockFaces,
            initialSpec = currentSpec,
            theme = theme,
            mode = mode,
            initialProgress = progress,
            initialTimeText = timeText,
            initialSubtitleText = subtitleText,
            onSpecPreviewed = onSpecPreviewed,
            onDismissed = onDismissed
        )
    }
}
