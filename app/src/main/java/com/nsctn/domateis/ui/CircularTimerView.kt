package com.nsctn.domateis.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import com.nsctn.domateis.R
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Akıcı, minimalist ve yüksek kontrastlı özel dairesel Pomodoro sayacı bileşeni.
 * Geometri hesaplamaları onSizeChanged üzerinde önbelleğe alınarak çizim döngüsündeki
 * CPU yükü ve bellek tahsisatı minimuma indirilmiştir.
 */
class CircularTimerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private val arcBounds = RectF()
    private var cx = 0f
    private var cy = 0f
    private var radius = 0f
    private var timeBaseline = 0f
    private var subtitleBaseline = 0f

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 10f * density
    }

    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 22f * density
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 10f * density
    }

    private val tipDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
        fontFeatureSettings = "tnum"
        textSize = 62f * scaledDensity
    }

    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        letterSpacing = 0.14f
        textSize = 12f * scaledDensity
    }

    var progress: Float = 1f
        set(value) {
            val coerced = value.coerceIn(0f, 1f)
            if (abs(field - coerced) > 0.0005f) {
                field = coerced
                invalidate()
            }
        }

    var timeText: String = "25:00"
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    var subtitleText: String = context.getString(R.string.mode_focus).uppercase()
        set(value) {
            if (field != value) {
                field = value
                invalidate()
            }
        }

    fun applyColors(
        trackColor: Int,
        accentColor: Int,
        primaryTextColor: Int,
        secondaryTextColor: Int
    ) {
        trackPaint.color = trackColor
        progressPaint.color = accentColor
        glowPaint.color = Color.argb(
            34,
            Color.red(accentColor),
            Color.green(accentColor),
            Color.blue(accentColor)
        )
        tipDotPaint.color = accentColor
        timePaint.color = primaryTextColor
        subtitlePaint.color = secondaryTextColor
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desired = (296f * density).toInt()
        val width = resolveSize(desired, widthMeasureSpec)
        val height = resolveSize(desired, heightMeasureSpec)
        val size = min(width, height)
        setMeasuredDimension(size, size)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val size = min(w, h).toFloat()
        val padding = 20f * density
        radius = (size - padding * 2f) / 2f
        cx = w / 2f
        cy = h / 2f
        arcBounds.set(cx - radius, cy - radius, cx + radius, cy + radius)

        val timeMetrics = timePaint.fontMetrics
        timeBaseline = cy - (timeMetrics.ascent + timeMetrics.descent) / 2f - 4f * density
        subtitleBaseline = timeBaseline + 34f * density
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0f) return

        // Arka plan halkası
        canvas.drawCircle(cx, cy, radius, trackPaint)

        // İlerleme yayı ve yumuşak hale
        val sweepAngle = 360f * progress
        if (sweepAngle > 0.5f) {
            canvas.drawArc(arcBounds, -90f, sweepAngle, false, glowPaint)
            canvas.drawArc(arcBounds, -90f, sweepAngle, false, progressPaint)

            // İlerleme ucunda zarif nokta
            val angleRad = Math.toRadians((-90f + sweepAngle).toDouble())
            val tipX = cx + radius * cos(angleRad).toFloat()
            val tipY = cy + radius * sin(angleRad).toFloat()
            canvas.drawCircle(tipX, tipY, 7f * density, tipDotPaint)
        }

        // Merkez zaman metni
        canvas.drawText(timeText, cx, timeBaseline, timePaint)

        // Alt başlık (mod etiketi)
        canvas.drawText(subtitleText, cx, subtitleBaseline, subtitlePaint)
    }
}
