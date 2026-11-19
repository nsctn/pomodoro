package com.sadepomodoro.app.util

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.abs

/**
 * Sıfır harici bağımlılıkla telefonun yatay ve dikey döndürme hareketlerini algılar:
 * - Yatayda sağa çevirme: Sonraki moda geç (Odak -> Kısa Mola -> Uzun Mola)
 * - Yatayda sola çevirme: Önceki moda geç
 * - Dikeyde baş aşağı (180°) çevirme: Başlat / Duraklat
 * - Dikey eksende yüzüstü (ekran aşağı) çevirme: Başlat, tekrar yukarı çevirme: Duraklat
 */
class RotationGestureController(
    context: Context,
    private val listener: Listener
) : SensorEventListener {

    interface Listener {
        fun onNextModeGesture()
        fun onPreviousModeGesture()
        fun onToggleStartPauseGesture()
        fun onFaceDownStartGesture()
        fun onFaceUpPauseGesture()
    }

    private enum class Posture {
        UNKNOWN,
        UPRIGHT,
        LANDSCAPE_LEFT,
        LANDSCAPE_RIGHT,
        UPSIDE_DOWN,
        FACE_DOWN,
        FACE_UP
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var isListening = false
    private var initialized = false
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f

    private var confirmedPosture = Posture.UNKNOWN
    private var candidatePosture = Posture.UNKNOWN
    private var candidateSinceMs = 0L
    private var lastTriggerMs = 0L

    fun start() {
        if (isListening || accelerometer == null) return
        initialized = false
        confirmedPosture = Posture.UNKNOWN
        candidatePosture = Posture.UNKNOWN
        sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI)
        isListening = true
    }

    fun stop() {
        if (!isListening) return
        sensorManager?.unregisterListener(this)
        isListening = false
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

        // Yumuşak alçak geçiren filtre (el titremelerini eler)
        if (!initialized) {
            gx = event.values[0]
            gy = event.values[1]
            gz = event.values[2]
            initialized = true
        } else {
            val alpha = 0.22f
            gx += alpha * (event.values[0] - gx)
            gy += alpha * (event.values[1] - gy)
            gz += alpha * (event.values[2] - gz)
        }

        val detected = classifyPosture(gx, gy, gz)
        if (detected == Posture.UNKNOWN) return

        val now = SystemClock.elapsedRealtime()
        if (detected != candidatePosture) {
            candidatePosture = detected
            candidateSinceMs = now
            return
        }

        // Yanlış tetiklemeleri önlemek için kısa kararlılık süresi
        if (now - candidateSinceMs < STABILITY_MS) return

        // İlk açılıştaki mevcut duruşu referans al (tetikleme yapma)
        if (confirmedPosture == Posture.UNKNOWN) {
            confirmedPosture = detected
            return
        }

        if (detected == confirmedPosture) return

        val previous = confirmedPosture
        confirmedPosture = detected

        if (now - lastTriggerMs < COOLDOWN_MS) return

        when (detected) {
            Posture.LANDSCAPE_RIGHT -> {
                if (previous == Posture.UPRIGHT || previous == Posture.LANDSCAPE_LEFT) {
                    lastTriggerMs = now
                    listener.onNextModeGesture()
                }
            }
            Posture.LANDSCAPE_LEFT -> {
                if (previous == Posture.UPRIGHT || previous == Posture.LANDSCAPE_RIGHT) {
                    lastTriggerMs = now
                    listener.onPreviousModeGesture()
                }
            }
            Posture.UPSIDE_DOWN -> {
                if (previous == Posture.UPRIGHT) {
                    lastTriggerMs = now
                    listener.onToggleStartPauseGesture()
                }
            }
            Posture.FACE_DOWN -> {
                lastTriggerMs = now
                listener.onFaceDownStartGesture()
            }
            Posture.FACE_UP -> {
                if (previous == Posture.FACE_DOWN) {
                    lastTriggerMs = now
                    listener.onFaceUpPauseGesture()
                }
            }
            Posture.UPRIGHT, Posture.UNKNOWN -> Unit
        }
    }

    private fun classifyPosture(x: Float, y: Float, z: Float): Posture = when {
        z < -7.6f && abs(x) < 4.5f && abs(y) < 4.5f -> Posture.FACE_DOWN
        z > 7.6f && abs(x) < 4.5f && abs(y) < 4.5f -> Posture.FACE_UP
        x < -6.8f && abs(y) < 4.5f && abs(z) < 5.5f -> Posture.LANDSCAPE_RIGHT
        x > 6.8f && abs(y) < 4.5f && abs(z) < 5.5f -> Posture.LANDSCAPE_LEFT
        y < -6.8f && abs(x) < 4.5f && abs(z) < 5.5f -> Posture.UPSIDE_DOWN
        y > 6.5f && abs(x) < 4.5f && abs(z) < 6.0f -> Posture.UPRIGHT
        else -> Posture.UNKNOWN
    }

    companion object {
        private const val STABILITY_MS = 240L
        private const val COOLDOWN_MS = 850L
    }
}
