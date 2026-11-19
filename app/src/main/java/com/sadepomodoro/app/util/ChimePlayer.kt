package com.sadepomodoro.app.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlin.concurrent.thread
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Harici ses dosyası veya kütüphane gerektirmeden yumuşak harmonik bir zil sesi sentezler.
 * PCM verisi ilk çağrıda bir kez hesaplanıp bellekte önbelleğe alınır.
 */
object ChimePlayer {

    private const val SAMPLE_RATE = 22050
    private const val DURATION_SEC = 1.15

    // İki notalı zen akoru (C5 -> G5) PCM verisi bir kez sentezlenir ve yeniden kullanılır
    private val cachedPcm: ShortArray by lazy {
        val numSamples = (SAMPLE_RATE * DURATION_SEC).toInt()
        val pcm = ShortArray(numSamples)
        val f1 = 523.25
        val f2 = 783.99
        val note2Start = (SAMPLE_RATE * 0.22).toInt()

        for (i in 0 until numSamples) {
            val t1 = i.toDouble() / SAMPLE_RATE
            val env1 = exp(-3.8 * t1) * (1.0 - exp(-90.0 * t1))
            var sample = sin(2.0 * PI * f1 * t1) * env1 * 0.42

            if (i >= note2Start) {
                val t2 = (i - note2Start).toDouble() / SAMPLE_RATE
                val env2 = exp(-3.4 * t2) * (1.0 - exp(-90.0 * t2))
                sample += sin(2.0 * PI * f2 * t2) * env2 * 0.36
            }

            pcm[i] = (sample.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        pcm
    }

    fun playCompletionChime(context: Context, soundEnabled: Boolean) {
        vibrateGently(context)
        if (!soundEnabled) return

        thread(name = "pomodoro-chime", isDaemon = true) {
            runCatching {
                val pcm = cachedPcm
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()

                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep((DURATION_SEC * 1000).toLong() + 120L)
                track.stop()
                track.release()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateGently(context: Context) {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            } ?: return

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val timings = longArrayOf(0, 70, 90, 90)
                val amplitudes = intArrayOf(0, 110, 0, 140)
                vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                vibrator.vibrate(longArrayOf(0, 70, 90, 90), -1)
            }
        }
    }
}
