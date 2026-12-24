package com.nsctn.domateis.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.drawable.Animatable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.nsctn.domateis.R
import kotlin.math.min

/**
 * Uygulama açılışında raw/splash_logo.gif animasyonunu sıfır harici kütüphaneyle oynatan
 * ve ardından yumuşak bir geçişle kaybolan açılış (splash) katmanı.
 */
object GifSplashOverlay {

    fun attach(
        parent: FrameLayout,
        durationMs: Long = 2200L,
        onFinished: (() -> Unit)? = null
    ) {
        val context = parent.context
        val splashContainer = FrameLayout(context).apply {
            setBackgroundColor(Color.WHITE)
            isClickable = true
            isFocusable = true
        }

        var animatableRef: Animatable? = null

        val d = context.resources.displayMetrics.density
        val sizePx = (280 * d).toInt()
        val lp = FrameLayout.LayoutParams(sizePx, sizePx, Gravity.CENTER)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val imageView = ImageView(context).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            runCatching {
                val source = ImageDecoder.createSource(context.resources, R.raw.splash_logo)
                val drawable: Drawable = ImageDecoder.decodeDrawable(source)
                imageView.setImageDrawable(drawable)
                if (drawable is Animatable) {
                    animatableRef = drawable
                    drawable.start()
                }
            }.onFailure {
                imageView.setImageResource(R.drawable.app_logo)
            }
            splashContainer.addView(imageView, lp)
        } else {
            splashContainer.addView(LegacyMovieGifView(context, R.raw.splash_logo), lp)
        }

        parent.addView(
            splashContainer,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        splashContainer.postDelayed({
            splashContainer.animate()
                .alpha(0f)
                .setDuration(380L)
                .withEndAction {
                    animatableRef?.stop()
                    parent.removeView(splashContainer)
                    onFinished?.invoke()
                }
                .start()
        }, durationMs)
    }

    @Suppress("DEPRECATION")
    private class LegacyMovieGifView(context: Context, rawResId: Int) : View(context) {
        private val movie: Movie? = runCatching {
            context.resources.openRawResource(rawResId).use { Movie.decodeStream(it) }
        }.getOrNull()
        private var startTime: Long = 0L

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val m = movie ?: return
            val now = SystemClock.uptimeMillis()
            if (startTime == 0L) startTime = now
            val dur = m.duration().let { if (it == 0) 1500 else it }
            val relTime = ((now - startTime) % dur).toInt()
            m.setTime(relTime)

            val mw = m.width().toFloat().coerceAtLeast(1f)
            val mh = m.height().toFloat().coerceAtLeast(1f)
            val scale = min(width / mw, height / mh)
            canvas.save()
            canvas.translate((width - mw * scale) / 2f, (height - mh * scale) / 2f)
            canvas.scale(scale, scale)
            m.draw(canvas, 0f, 0f)
            canvas.restore()
            postInvalidateOnAnimation()
        }
    }
}
