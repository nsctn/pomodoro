package com.nsctn.domateis.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import com.nsctn.domateis.R
import com.nsctn.domateis.model.ClockFaceSpec
import com.nsctn.domateis.model.ClockShape
import com.nsctn.domateis.model.TickStyle
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * [ClockFaceSpec] standardına göre çalışan, konfigürasyon tabanlı Pomodoro saat bileşeni.
 *
 * Şekil (`CIRCLE`, `SQUIRCLE`), çizgi kalınlıkları, kadran çentikleri ve tipografi tamamen
 * [ClockFaceSpec] üzerinden belirlenir; tüm geometri `onSizeChanged` / `applySpec` sırasında
 * önbelleğe alınır ve `onDraw` içinde nesne üretilmez.
 */
class CircularTimerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density
    private val scaledDensity = resources.displayMetrics.scaledDensity

    private var spec: ClockFaceSpec = ClockFaceSpec.DEFAULT

    private val arcBounds = RectF()
    private val cornerRect = RectF()
    private val trackPath = Path()
    private val progressPath = Path()
    private val pathMeasure = PathMeasure()
    private var trackPathLength = 0f
    private val tipPos = FloatArray(2)
    private val samplePos = FloatArray(2)
    private val sampleTan = FloatArray(2)

    private var majorTicks = FloatArray(0)
    private var minorTicks = FloatArray(0)
    private var cx = 0f
    private var cy = 0f
    private var radius = 0f
    private var timeBaseline = 0f
    private var subtitleBaseline = 0f

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val majorTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1.6f * density
    }

    private val minorTickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 1f * density
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val tipDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val timePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        fontFeatureSettings = "tnum"
        letterSpacing = -0.03f
    }

    private val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        letterSpacing = 0.20f
        textSize = 11.5f * scaledDensity
    }

    init {
        applySpecToPaints(spec)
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

    fun applySpec(newSpec: ClockFaceSpec) {
        if (spec == newSpec) return
        spec = newSpec
        applySpecToPaints(newSpec)
        if (width > 0 && height > 0) {
            rebuildGeometry(width, height)
        }
        invalidate()
    }

    fun applyColors(
        trackColor: Int,
        accentColor: Int,
        primaryTextColor: Int,
        secondaryTextColor: Int
    ) {
        trackPaint.color = trackColor
        majorTickPaint.color = Color.argb(
            120,
            Color.red(secondaryTextColor),
            Color.green(secondaryTextColor),
            Color.blue(secondaryTextColor)
        )
        minorTickPaint.color = Color.argb(
            48,
            Color.red(secondaryTextColor),
            Color.green(secondaryTextColor),
            Color.blue(secondaryTextColor)
        )
        progressPaint.color = accentColor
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
        rebuildGeometry(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0f) return

        // 1. Arka plan yolu (daire veya yuvarlatılmış kare)
        when (spec.shape) {
            ClockShape.CIRCLE -> canvas.drawCircle(cx, cy, radius, trackPaint)
            ClockShape.SQUIRCLE -> canvas.drawPath(trackPath, trackPaint)
        }

        // 2. Kadran çentikleri
        if (minorTicks.isNotEmpty()) {
            canvas.drawLines(minorTicks, minorTickPaint)
        }
        if (majorTicks.isNotEmpty()) {
            canvas.drawLines(majorTicks, majorTickPaint)
        }

        // 3. İlerleme yayı / yolu ve opsiyonel uç noktası
        when (spec.shape) {
            ClockShape.CIRCLE -> drawCircleProgress(canvas)
            ClockShape.SQUIRCLE -> drawSquircleProgress(canvas)
        }

        // 4. Merkez zaman metni ve opsiyonel mod alt başlığı
        canvas.drawText(timeText, cx, timeBaseline, timePaint)
        if (spec.showSubtitle) {
            canvas.drawText(subtitleText, cx, subtitleBaseline, subtitlePaint)
        }
    }

    private fun applySpecToPaints(target: ClockFaceSpec) {
        trackPaint.strokeWidth = target.trackStrokeDp * density
        progressPaint.strokeWidth = target.progressStrokeDp * density
        timePaint.textSize = target.timeTextSizeSp * scaledDensity
        timePaint.typeface = Typeface.create(target.timeWeight.fontFamily, Typeface.NORMAL)
    }

    private fun rebuildGeometry(w: Int, h: Int) {
        val size = min(w, h).toFloat()
        val maxStroke = max(spec.trackStrokeDp, spec.progressStrokeDp) * density
        val padding = max(18f * density, maxStroke + 8f * density)
        radius = ((size - padding * 2f) / 2f).coerceAtLeast(0f)
        cx = w / 2f
        cy = h / 2f
        arcBounds.set(cx - radius, cy - radius, cx + radius, cy + radius)

        if (spec.shape == ClockShape.SQUIRCLE && radius > 0f) {
            buildSquircleTrackPath()
        } else {
            trackPath.reset()
            trackPathLength = 0f
        }

        buildTicks()

        val timeMetrics = timePaint.fontMetrics
        val centerOffset = if (spec.showSubtitle) 4f * density else 0f
        timeBaseline = cy - (timeMetrics.ascent + timeMetrics.descent) / 2f - centerOffset
        subtitleBaseline = timeBaseline + 32f * density
    }

    /**
     * Saat 12 yönünden başlayıp saat yönünde kapanan yuvarlatılmış kare (squircle) yolu.
     */
    private fun buildSquircleTrackPath() {
        trackPath.reset()
        val left = arcBounds.left
        val top = arcBounds.top
        val right = arcBounds.right
        val bottom = arcBounds.bottom
        val side = right - left
        val cr = (side * spec.cornerRadiusRatio).coerceIn(0f, side / 2f)
        val d2 = cr * 2f

        trackPath.moveTo(cx, top)
        trackPath.lineTo(right - cr, top)
        if (cr > 0f) {
            cornerRect.set(right - d2, top, right, top + d2)
            trackPath.arcTo(cornerRect, -90f, 90f, false)
        }
        trackPath.lineTo(right, bottom - cr)
        if (cr > 0f) {
            cornerRect.set(right - d2, bottom - d2, right, bottom)
            trackPath.arcTo(cornerRect, 0f, 90f, false)
        }
        trackPath.lineTo(left + cr, bottom)
        if (cr > 0f) {
            cornerRect.set(left, bottom - d2, left + d2, bottom)
            trackPath.arcTo(cornerRect, 90f, 90f, false)
        }
        trackPath.lineTo(left, top + cr)
        if (cr > 0f) {
            cornerRect.set(left, top, left + d2, top + d2)
            trackPath.arcTo(cornerRect, 180f, 90f, false)
        }
        trackPath.close()

        pathMeasure.setPath(trackPath, false)
        trackPathLength = pathMeasure.length
    }

    private fun buildTicks() {
        if (radius <= 0f || spec.tickStyle == TickStyle.NONE) {
            majorTicks = FloatArray(0)
            minorTicks = FloatArray(0)
            return
        }

        val totalTicks = when (spec.tickStyle) {
            TickStyle.WATCH_60 -> 60
            TickStyle.QUARTERS_12 -> 12
            TickStyle.NONE -> 0
        }
        val majorStep = if (spec.tickStyle == TickStyle.WATCH_60) 5 else 1
        val majorCount = totalTicks / majorStep
        val minorCount = totalTicks - majorCount

        val majors = FloatArray(majorCount * 4)
        val minors = FloatArray(minorCount * 4)
        var majorIdx = 0
        var minorIdx = 0

        val outerInset = (max(spec.trackStrokeDp, spec.progressStrokeDp) * 0.5f + 7.5f) * density
        val majorLength = 7f * density
        val minorLength = 3.5f * density

        for (i in 0 until totalTicks) {
            val isMajor = i % majorStep == 0
            val length = if (isMajor) majorLength else minorLength

            val x1: Float
            val y1: Float
            val x2: Float
            val y2: Float

            if (spec.shape == ClockShape.SQUIRCLE && trackPathLength > 0f) {
                val dist = trackPathLength * (i.toFloat() / totalTicks)
                pathMeasure.getPosTan(dist, samplePos, sampleTan)
                // Saat yönündeki kapalı yolda içe dönük birim normal: (-tanY, tanX)
                val nx = -sampleTan[1]
                val ny = sampleTan[0]
                x1 = samplePos[0] + nx * (outerInset + length)
                y1 = samplePos[1] + ny * (outerInset + length)
                x2 = samplePos[0] + nx * outerInset
                y2 = samplePos[1] + ny * outerInset
            } else {
                val angle = -PI / 2.0 + (2.0 * PI * i / totalTicks)
                val cosA = cos(angle).toFloat()
                val sinA = sin(angle).toFloat()
                val outerR = radius - outerInset
                val innerR = outerR - length
                x1 = cx + innerR * cosA
                y1 = cy + innerR * sinA
                x2 = cx + outerR * cosA
                y2 = cy + outerR * sinA
            }

            if (isMajor) {
                majors[majorIdx++] = x1
                majors[majorIdx++] = y1
                majors[majorIdx++] = x2
                majors[majorIdx++] = y2
            } else {
                minors[minorIdx++] = x1
                minors[minorIdx++] = y1
                minors[minorIdx++] = x2
                minors[minorIdx++] = y2
            }
        }

        majorTicks = majors
        minorTicks = minors
    }

    private fun drawCircleProgress(canvas: Canvas) {
        val sweepAngle = 360f * progress
        if (sweepAngle <= 0.5f) return

        canvas.drawArc(arcBounds, -90f, sweepAngle, false, progressPaint)

        if (spec.showTipDot && spec.tipDotRadiusDp > 0f) {
            val angleRad = Math.toRadians((-90f + sweepAngle).toDouble())
            val tipX = cx + radius * cos(angleRad).toFloat()
            val tipY = cy + radius * sin(angleRad).toFloat()
            canvas.drawCircle(tipX, tipY, spec.tipDotRadiusDp * density, tipDotPaint)
        }
    }

    private fun drawSquircleProgress(canvas: Canvas) {
        if (trackPathLength <= 0f || progress <= 0.001f) return

        if (progress >= 0.999f) {
            canvas.drawPath(trackPath, progressPaint)
            if (spec.showTipDot && spec.tipDotRadiusDp > 0f) {
                pathMeasure.getPosTan(0f, tipPos, null)
                canvas.drawCircle(tipPos[0], tipPos[1], spec.tipDotRadiusDp * density, tipDotPaint)
            }
            return
        }

        val stopDistance = trackPathLength * progress
        progressPath.reset()
        pathMeasure.getSegment(0f, stopDistance, progressPath, true)
        canvas.drawPath(progressPath, progressPaint)

        if (spec.showTipDot && spec.tipDotRadiusDp > 0f) {
            pathMeasure.getPosTan(stopDistance, tipPos, null)
            canvas.drawCircle(tipPos[0], tipPos[1], spec.tipDotRadiusDp * density, tipDotPaint)
        }
    }
}
