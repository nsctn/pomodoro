package com.nsctn.domateis.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import com.nsctn.domateis.model.AppTheme
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Uygulama açılışında DoMateIs'in minimalist geometrik logosunu (mercan halka,
 * öncü nokta ve adaçayı yaprağı) sıfır harici bağımlılık ve sıfır GIF ağırlığıyla
 * saf Android Canvas üzerinde 60/120fps vektör olarak canlandıran açılış katmanı.
 */
object GifSplashOverlay {

    private const val CORAL_ACCENT = 0xFFE87461.toInt()
    private const val LEAF_ACCENT = 0xFF5CB89A.toInt()

    fun attach(
        parent: FrameLayout,
        theme: AppTheme = AppTheme.DEFAULT,
        durationMs: Long = 1450L,
        onFinished: (() -> Unit)? = null
    ) {
        val context = parent.context
        val splashContainer = FrameLayout(context).apply {
            setBackgroundColor(theme.background)
            isClickable = true
            isFocusable = true
        }

        val d = context.resources.displayMetrics.density
        val sizePx = (220 * d).toInt()
        val logoView = VectorLogoSplashView(context, theme.ringTrack)
        splashContainer.addView(logoView, FrameLayout.LayoutParams(sizePx, sizePx, Gravity.CENTER))

        parent.addView(
            splashContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        val drawDurationMs = (durationMs * 0.78f).toLong().coerceAtLeast(600L)
        logoView.startAnimation(drawDurationMs)

        splashContainer.postDelayed({
            splashContainer.animate()
                .alpha(0f)
                .setDuration(300L)
                .setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    logoView.stopAnimation()
                    parent.removeView(splashContainer)
                    onFinished?.invoke()
                }
                .start()
        }, durationMs)
    }

    private class VectorLogoSplashView(
        context: Context,
        trackColor: Int
    ) : View(context) {

        private val arcBounds = RectF()
        private val leafPath = Path()

        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = trackColor
        }

        private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            color = CORAL_ACCENT
        }

        private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = CORAL_ACCENT
        }

        private val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            color = LEAF_ACCENT
        }

        private var timeline = 0f
        private var animator: ValueAnimator? = null

        fun startAnimation(durationMs: Long) {
            stopAnimation()
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = durationMs
                interpolator = LinearInterpolator()
                addUpdateListener {
                    timeline = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        }

        fun stopAnimation() {
            animator?.cancel()
            animator = null
        }

        override fun onDetachedFromWindow() {
            stopAnimation()
            super.onDetachedFromWindow()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val size = min(width, height).toFloat()
            if (size <= 0f) return

            val cx = width / 2f
            val cy = height * 0.55f
            val radius = size * 0.28f
            val stroke = radius * 0.175f

            arcBounds.set(cx - radius, cy - radius, cx + radius, cy + radius)
            trackPaint.strokeWidth = stroke * 0.55f
            arcPaint.strokeWidth = stroke

            // 1. İnce kılavuz halka: çizim başında belirir, tamamlanırken silinir
            val trackAlpha = when {
                timeline < 0.18f -> (timeline / 0.18f) * 0.35f
                timeline < 0.65f -> 0.35f
                timeline < 0.90f -> 0.35f * (1f - (timeline - 0.65f) / 0.25f)
                else -> 0f
            }.coerceIn(0f, 1f)
            if (trackAlpha > 0.005f) {
                trackPaint.alpha = (255 * trackAlpha).toInt()
                canvas.drawCircle(cx, cy, radius, trackPaint)
            }

            // 2. Mercan halka: saat yönünde -44°'den başlayıp 286° akıcı biçimde çizilir
            val arcPhase = ((timeline - 0.04f) / 0.64f).coerceIn(0f, 1f)
            val arcEased = easeOutCubic(arcPhase)
            if (arcEased > 0.002f) {
                canvas.drawArc(arcBounds, ARC_START_DEG, ARC_SWEEP_DEG * arcEased, false, arcPaint)
            }

            // 3. Üst-sağ öncü nokta (-61°): hafif yumuşak yaylanma ile yerleşir
            val dotPhase = ((timeline - 0.54f) / 0.26f).coerceIn(0f, 1f)
            if (dotPhase > 0.002f) {
                val dotScale = easeOutBack(dotPhase).coerceAtLeast(0f)
                val dotRad = Math.toRadians(DOT_ANGLE_DEG.toDouble())
                val dotX = cx + (radius * cos(dotRad)).toFloat()
                val dotY = cy + (radius * sin(dotRad)).toFloat()
                val dotRadius = stroke * 0.52f * dotScale
                dotPaint.alpha = (255 * (dotPhase * 2f).coerceIn(0f, 1f)).toInt()
                canvas.drawCircle(dotX, dotY, dotRadius, dotPaint)
            }

            // 4. Adaçayı yaprağı: üst boşluktan yukarı-sağa sakin bir nefesle açılır
            val leafPhase = ((timeline - 0.64f) / 0.32f).coerceIn(0f, 1f)
            if (leafPhase > 0.002f) {
                val leafEased = easeOutCubic(leafPhase)
                val baseX = cx
                val baseY = cy - radius * 1.13f
                val tipX = cx + radius * 0.44f
                val tipY = cy - radius * 1.57f

                leafPath.reset()
                leafPath.moveTo(baseX, baseY)
                leafPath.cubicTo(
                    baseX - radius * 0.02f, baseY - radius * 0.28f,
                    tipX - radius * 0.24f, tipY - radius * 0.02f,
                    tipX, tipY
                )
                leafPath.cubicTo(
                    tipX + radius * 0.02f, tipY + radius * 0.26f,
                    baseX + radius * 0.28f, baseY + radius * 0.02f,
                    baseX, baseY
                )
                leafPath.close()

                val scale = 0.62f + 0.38f * leafEased
                val rotation = -10f * (1f - leafEased)
                leafPaint.alpha = (255 * leafEased).toInt()

                canvas.save()
                canvas.translate(baseX, baseY)
                canvas.rotate(rotation)
                canvas.scale(scale, scale)
                canvas.translate(-baseX, -baseY)
                canvas.drawPath(leafPath, leafPaint)
                canvas.restore()
            }
        }

        private fun easeOutCubic(t: Float): Float = 1f - (1f - t).pow(3)

        private fun easeOutBack(t: Float): Float {
            val c1 = 1.55f
            val c3 = c1 + 1f
            val u = t - 1f
            return 1f + c3 * u * u * u + c1 * u * u
        }

        companion object {
            private const val ARC_START_DEG = -44f
            private const val ARC_SWEEP_DEG = 286f
            private const val DOT_ANGLE_DEG = -61f
        }
    }
}
