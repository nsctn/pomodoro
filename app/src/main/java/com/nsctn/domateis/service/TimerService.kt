package com.nsctn.domateis.service

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import com.nsctn.domateis.MainActivity
import com.nsctn.domateis.R
import com.nsctn.domateis.model.DurationPreset
import com.nsctn.domateis.model.PomodoroMode
import com.nsctn.domateis.util.ChimePlayer
import com.nsctn.domateis.util.PreferencesManager
import java.util.Locale

data class TimerState(
    val mode: PomodoroMode,
    val totalMs: Long,
    val remainingMs: Long,
    val isRunning: Boolean,
    val completedFocusInCycle: Int
) {
    val progress: Float
        get() = if (totalMs > 0L) (remainingMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f

    val formattedTime: String
        get() {
            val totalSeconds = ((remainingMs + 999L) / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
}

class TimerService : Service() {

    inner class LocalBinder : Binder() {
        fun getService(): TimerService = this@TimerService
    }

    private val binder = LocalBinder()
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: PreferencesManager
    private lateinit var notificationManager: NotificationManager
    private lateinit var alarmManager: AlarmManager

    private var mode: PomodoroMode = PomodoroMode.FOCUS
    private var preset: DurationPreset = DurationPreset.CLASSIC
    private var totalMs: Long = preset.durationMillis(mode)
    private var remainingMs: Long = totalMs
    private var isRunning: Boolean = false
    private var isBound: Boolean = false
    private var endTimeElapsedMs: Long = 0L
    private var completedFocusInCycle: Int = 0
    private var lastNotifiedSecond: Long = -1L

    private var stateListener: ((TimerState) -> Unit)? = null

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            val now = SystemClock.elapsedRealtime()
            val left = (endTimeElapsedMs - now).coerceAtLeast(0L)
            remainingMs = left

            val currentSecond = (left + 999L) / 1000L
            if (currentSecond != lastNotifiedSecond) {
                lastNotifiedSecond = currentSecond
                updateOngoingNotification()
            }

            if (left <= 0L) {
                onTimerFinished()
            } else {
                notifyListener()
                // UI bağlı iken 100ms (akıcı yay hareketi), arka planda iken 1000ms (pil tasarrufu)
                val delay = if (stateListener != null) 100L else 1000L
                handler.postDelayed(this, delay)
            }
        }
    }

    private val delayedStopRunnable = Runnable {
        if (!isRunning && !isBound) {
            stopSelf()
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = PreferencesManager(this)
        preset = prefs.durationPreset
        totalMs = preset.durationMillis(mode)
        remainingMs = totalMs
        completedFocusInCycle = prefs.completedFocusToday % 4
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        ensureNotificationChannels()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> toggleStartPause()
            ACTION_RESET -> resetTimer()
            ACTION_ALARM_CHECK -> {
                if (isRunning) {
                    val left = (endTimeElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                    remainingMs = left
                    if (left <= 0L) {
                        onTimerFinished()
                    } else {
                        scheduleCompletionWakeup(endTimeElapsedMs)
                        handler.removeCallbacks(tickRunnable)
                        handler.post(tickRunnable)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder {
        isBound = true
        handler.removeCallbacks(delayedStopRunnable)
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        isBound = false
        if (!isRunning) stopSelf()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(delayedStopRunnable)
        cancelCompletionWakeup()
        super.onDestroy()
    }

    fun setStateListener(listener: ((TimerState) -> Unit)?) {
        stateListener = listener
        notifyListener()
        if (isRunning) {
            handler.removeCallbacks(tickRunnable)
            handler.post(tickRunnable)
        }
    }

    fun getCurrentState(): TimerState = TimerState(
        mode = mode,
        totalMs = totalMs,
        remainingMs = remainingMs,
        isRunning = isRunning,
        completedFocusInCycle = completedFocusInCycle
    )

    fun toggleStartPause() {
        if (isRunning) pauseTimer() else startTimer()
    }

    fun startTimer() {
        if (isRunning) return
        ChimePlayer.stopPreview()
        handler.removeCallbacks(delayedStopRunnable)
        if (remainingMs <= 0L) {
            remainingMs = totalMs
        }
        isRunning = true
        endTimeElapsedMs = SystemClock.elapsedRealtime() + remainingMs
        lastNotifiedSecond = -1L
        val serviceIntent = Intent(this, TimerService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }
        startForegroundSafely()
        scheduleCompletionWakeup(endTimeElapsedMs)
        handler.removeCallbacks(tickRunnable)
        handler.post(tickRunnable)
        notifyListener()
    }

    fun pauseTimer() {
        if (!isRunning) return
        remainingMs = (endTimeElapsedMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        cancelCompletionWakeup()
        stopForegroundSafely()
        notifyListener()
        if (!isBound) {
            stopSelf()
        }
    }

    fun resetTimer() {
        ChimePlayer.stopPreview()
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(delayedStopRunnable)
        cancelCompletionWakeup()
        totalMs = preset.durationMillis(mode)
        remainingMs = totalMs
        stopForegroundSafely()
        notifyListener()
        if (!isBound) {
            stopSelf()
        }
    }

    fun selectMode(newMode: PomodoroMode) {
        if (mode == newMode && !isRunning) return
        ChimePlayer.stopPreview()
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(delayedStopRunnable)
        cancelCompletionWakeup()
        mode = newMode
        totalMs = preset.durationMillis(mode)
        remainingMs = totalMs
        stopForegroundSafely()
        notifyListener()
        if (!isBound) {
            stopSelf()
        }
    }

    fun skipToNext() {
        ChimePlayer.stopPreview()
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        handler.removeCallbacks(delayedStopRunnable)
        cancelCompletionWakeup()
        advanceMode(countAsCompleted = false)
        stopForegroundSafely()
        notifyListener()
        if (!isBound) {
            stopSelf()
        }
    }

    fun cycleMode(step: Int): PomodoroMode {
        val modes = PomodoroMode.entries
        val nextIndex = (modes.indexOf(mode) + step).mod(modes.size)
        val target = modes[nextIndex]
        selectMode(target)
        return target
    }

    fun updatePreset(newPreset: DurationPreset) {
        if (preset == newPreset) return
        preset = newPreset
        prefs.durationPreset = newPreset
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        cancelCompletionWakeup()
        totalMs = preset.durationMillis(mode)
        remainingMs = totalMs
        stopForegroundSafely()
        notifyListener()
        if (!isBound) {
            stopSelf()
        }
    }

    private fun onTimerFinished() {
        isRunning = false
        handler.removeCallbacks(tickRunnable)
        cancelCompletionWakeup()
        val finishedMode = mode

        advanceMode(countAsCompleted = true)
        stopForegroundSafely()
        showCompletionNotification(finishedMode)
        notifyListener()

        val customUri = if (prefs.useCustomSound) prefs.customSoundUri else null
        if (!isBound && prefs.soundEnabled) {
            // Ses çalarken servisin hemen sonlandırılıp sürecin öldürülmesini önle
            handler.removeCallbacks(delayedStopRunnable)
            handler.postDelayed(delayedStopRunnable, 14_000L)
        }

        ChimePlayer.playCompletionChime(
            context = applicationContext,
            soundEnabled = prefs.soundEnabled,
            sound = prefs.selectedChime,
            volumePercent = prefs.soundVolume,
            customUri = customUri,
            onPlaybackFinished = {
                if (!isRunning && !isBound) {
                    handler.removeCallbacks(delayedStopRunnable)
                    stopSelf()
                }
            }
        )

        if (!isBound && !prefs.soundEnabled) {
            handler.removeCallbacks(delayedStopRunnable)
            handler.postDelayed(delayedStopRunnable, 450L)
        }
    }

    private fun scheduleCompletionWakeup(triggerElapsedMs: Long) {
        runCatching {
            val pi = completionWakeupPendingIntent()
            alarmManager.cancel(pi)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.ELAPSED_REALTIME_WAKEUP,
                triggerElapsedMs,
                pi
            )
        }
    }

    private fun cancelCompletionWakeup() {
        runCatching {
            alarmManager.cancel(completionWakeupPendingIntent())
        }
    }

    private fun completionWakeupPendingIntent(): PendingIntent =
        PendingIntent.getService(
            this,
            4,
            Intent(this, TimerService::class.java).apply { action = ACTION_ALARM_CHECK },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun advanceMode(countAsCompleted: Boolean) {
        if (mode == PomodoroMode.FOCUS) {
            if (countAsCompleted) {
                prefs.completedFocusToday += 1
                completedFocusInCycle = (completedFocusInCycle + 1) % 4
            }
            mode = if (countAsCompleted && completedFocusInCycle == 0) {
                PomodoroMode.LONG_BREAK
            } else {
                PomodoroMode.SHORT_BREAK
            }
        } else {
            mode = PomodoroMode.FOCUS
        }
        totalMs = preset.durationMillis(mode)
        remainingMs = totalMs
    }

    private fun notifyListener() {
        stateListener?.invoke(getCurrentState())
    }

    private fun ensureNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ongoingChannel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notif_channel_desc)
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(ongoingChannel)

            val doneChannel = NotificationChannel(
                CHANNEL_DONE_ID,
                getString(R.string.notif_done_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = getString(R.string.notif_done_channel_desc)
                setSound(null, null)
                enableVibration(false)
            }
            notificationManager.createNotificationChannel(doneChannel)
        }
    }

    private fun startForegroundSafely() {
        runCatching {
            val notification = buildOngoingNotification()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIF_ID_ONGOING,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIF_ID_ONGOING, notification)
            }
        }
    }

    private fun stopForegroundSafely() {
        runCatching {
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
    }

    private fun updateOngoingNotification() {
        if (!isRunning) return
        runCatching {
            notificationManager.notify(NOTIF_ID_ONGOING, buildOngoingNotification())
        }
    }

    private fun buildOngoingNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val pauseIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, TimerService::class.java).apply { action = ACTION_TOGGLE },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val resetIntent = PendingIntent.getService(
            this,
            3,
            Intent(this, TimerService::class.java).apply { action = ACTION_RESET },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val state = getCurrentState()
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        return builder
            .setSmallIcon(R.drawable.ic_stat_timer)
            .setContentTitle("${getString(state.mode.titleResId)} · ${state.formattedTime}")
            .setContentText(getString(R.string.app_name))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.action_pause),
                    pauseIntent
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    getString(R.string.action_reset),
                    resetIntent
                ).build()
            )
            .build()
    }

    private fun showCompletionNotification(finishedMode: PomodoroMode) {
        runCatching {
            val openIntent = PendingIntent.getActivity(
                this,
                2,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val body = if (finishedMode == PomodoroMode.FOCUS) {
                getString(R.string.notif_done_focus)
            } else {
                getString(R.string.notif_done_break)
            }
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, CHANNEL_DONE_ID)
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
            }
            val notif = builder
                .setSmallIcon(R.drawable.ic_stat_timer)
                .setContentTitle(getString(R.string.notif_done_title))
                .setContentText(body)
                .setContentIntent(openIntent)
                .setAutoCancel(true)
                .build()
            notificationManager.notify(NOTIF_ID_DONE, notif)
        }
    }

    companion object {
        private const val CHANNEL_ID = "pomodoro_timer_channel"
        private const val CHANNEL_DONE_ID = "pomodoro_done_channel"
        private const val NOTIF_ID_ONGOING = 1001
        private const val NOTIF_ID_DONE = 1002
        const val ACTION_TOGGLE = "com.nsctn.domateis.ACTION_TOGGLE"
        const val ACTION_RESET = "com.nsctn.domateis.ACTION_RESET"
        const val ACTION_ALARM_CHECK = "com.nsctn.domateis.ACTION_ALARM_CHECK"
    }
}
