package com.sadepomodoro.app.util

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Jiroskop ve Yerçekimi (Gravity) sensör füzyonu kullanan yalın hareket kontrolcüsü:
 * 1. Yüzüstü Masaya Bırakma (Flip to Focus): Telefon yüzüstü düz ve hareketsiz bırakıldığında başlatır,
 *    masadan kaldırıldığında (ekran yukarı) duraklatır.
 * 2. Jiroskop Bilek Çevirme (Wrist Tilt): Telefonu sağa/sola hafifçe yatırıp geri düzeltmek (flick)
 *    sonraki/önceki moda geçirir. Telefonu tamamen yatay (landscape) tutmakla çakışmaz.
 * 3. Dikeyde Ters Çevirme (180° Flip): Başlat / Duraklat.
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
        UPSIDE_DOWN,
        FACE_DOWN,
        FACE_UP
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    // Cihazda jiroskop tabanlı TYPE_GRAVITY varsa onu kullan, yoksa TYPE_ACCELEROMETER'a düş
    private val gravitySensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroSensor: Sensor? =
        sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private var isListening = false
    private var initialized = false
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    private var angularSpeed = 0f

    private var confirmedPosture = Posture.UNKNOWN
    private var candidatePosture = Posture.UNKNOWN
    private var candidateSinceMs = 0L
    private var lastTriggerMs = 0L

    // Jiroskop bilek hareketi (sağa/sola eğ-bırak) durumu
    private var pendingTiltDir = 0 // +1: sağa eğildi, -1: sola eğildi
    private var pendingTiltTimeMs = 0L

    fun start() {
        if (isListening || gravitySensor == null) return
        initialized = false
        confirmedPosture = Posture.UNKNOWN
        candidatePosture = Posture.UNKNOWN
        pendingTiltDir = 0
        angularSpeed = 0f

        sensorManager?.registerListener(this, gravitySensor, SensorManager.SENSOR_DELAY_UI)
        gyroSensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        isListening = true
    }

    fun stop() {
        if (!isListening) return
        sensorManager?.unregisterListener(this)
        isListening = false
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_GYROSCOPE -> handleGyro(event)
            Sensor.TYPE_GRAVITY, Sensor.TYPE_ACCELEROMETER -> handleGravity(event)
        }
    }

    private fun handleGyro(event: SensorEvent) {
        val wx = event.values[0]
        val wy = event.values[1]
        val wz = event.values[2]
        angularSpeed = sqrt(wx * wx + wy * wy + wz * wz)

        val now = SystemClock.elapsedRealtime()
        if (now - lastTriggerMs < COOLDOWN_MS) return

        // Telefon dik veya eldeyken (yüzüstü değilken) Y/Z eksenindeki hızlı bilek eğme hareketi
        if (confirmedPosture == Posture.FACE_DOWN) return

        // Sağ/sol roll açısal hızı (wy)
        if (abs(wy) > FLICK_RAD_PER_SEC && abs(wy) > abs(wx) * 1.4f) {
            val dir = if (wy > 0f) 1 else -1
            if (pendingTiltDir == 0) {
                // İlk eğme hareketi yakalandı
                pendingTiltDir = dir
                pendingTiltTimeMs = now
            } else if (pendingTiltDir == -dir && now - pendingTiltTimeMs in 80L..650L) {
                // Eğip geri düzeltme (tilt & return) tamamlandı -> Yatay ekranla çakışmadan mod değiştir
                val triggeredDir = pendingTiltDir
                pendingTiltDir = 0
                lastTriggerMs = now
                if (triggeredDir > 0) listener.onNextModeGesture() else listener.onPreviousModeGesture()
            }
        } else if (pendingTiltDir != 0 && now - pendingTiltTimeMs > 650L) {
            pendingTiltDir = 0
        }
    }

    private fun handleGravity(event: SensorEvent) {
        if (!initialized) {
            gx = event.values[0]
            gy = event.values[1]
            gz = event.values[2]
            initialized = true
        } else {
            // TYPE_GRAVITY zaten filtrelidir; TYPE_ACCELEROMETER için yumuşak filtre uygula
            val alpha = if (event.sensor.type == Sensor.TYPE_GRAVITY) 0.55f else 0.22f
            gx += alpha * (event.values[0] - gx)
            gy += alpha * (event.values[1] - gy)
            gz += alpha * (event.values[2] - gz)
        }

        val now = SystemClock.elapsedRealtime()

        // Jiroskop olmayan cihazlar için yedek: hafif sağa/sola eğip dik konuma geri getirme
        if (gyroSensor == null && now - lastTriggerMs >= COOLDOWN_MS) {
            if (gx < -6.2f && abs(gy) < 5.5f) {
                pendingTiltDir = 1
                pendingTiltTimeMs = now
            } else if (gx > 6.2f && abs(gy) < 5.5f) {
                pendingTiltDir = -1
                pendingTiltTimeMs = now
            } else if (pendingTiltDir != 0 && abs(gx) < 3.0f && gy > 5.5f) {
                if (now - pendingTiltTimeMs in 100L..900L) {
                    val dir = pendingTiltDir
                    pendingTiltDir = 0
                    lastTriggerMs = now
                    if (dir > 0) listener.onNextModeGesture() else listener.onPreviousModeGesture()
                    return
                }
                pendingTiltDir = 0
            }
        }

        val detected = classifyPosture(gx, gy, gz)
        if (detected == Posture.UNKNOWN) return

        // Yüzüstü (Face Down) algılaması için telefonun masada sabit/hareketsiz olmasını bekle
        if (detected == Posture.FACE_DOWN && angularSpeed > STILL_RAD_PER_SEC) {
            candidateSinceMs = now
            return
        }

        if (detected != candidatePosture) {
            candidatePosture = detected
            candidateSinceMs = now
            return
        }

        if (now - candidateSinceMs < STABILITY_MS) return

        if (confirmedPosture == Posture.UNKNOWN) {
            confirmedPosture = detected
            return
        }

        if (detected == confirmedPosture) return

        val previous = confirmedPosture
        confirmedPosture = detected

        if (now - lastTriggerMs < COOLDOWN_MS) return

        when (detected) {
            Posture.FACE_DOWN -> {
                lastTriggerMs = now
                listener.onFaceDownStartGesture()
            }
            Posture.FACE_UP, Posture.UPRIGHT -> {
                if (previous == Posture.FACE_DOWN) {
                    lastTriggerMs = now
                    listener.onFaceUpPauseGesture()
                }
            }
            Posture.UPSIDE_DOWN -> {
                if (previous == Posture.UPRIGHT) {
                    lastTriggerMs = now
                    listener.onToggleStartPauseGesture()
                }
            }
            Posture.UNKNOWN -> Unit
        }
    }

    private fun classifyPosture(x: Float, y: Float, z: Float): Posture = when {
        // Masaya tam yüzüstü bırakılma (daha hassas düzlem eşiği)
        z < -8.6f && abs(x) < 2.8f && abs(y) < 2.8f -> Posture.FACE_DOWN
        z > 7.5f && abs(x) < 4.5f && abs(y) < 4.5f -> Posture.FACE_UP
        y < -7.2f && abs(x) < 4.0f && abs(z) < 5.0f -> Posture.UPSIDE_DOWN
        y > 5.8f && abs(x) < 5.0f -> Posture.UPRIGHT
        else -> Posture.UNKNOWN
    }

    companion object {
        private const val STABILITY_MS = 280L
        private const val COOLDOWN_MS = 850L
        private const val FLICK_RAD_PER_SEC = 2.6f
        private const val STILL_RAD_PER_SEC = 0.35f
    }
}
