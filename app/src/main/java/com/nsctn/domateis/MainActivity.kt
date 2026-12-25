package com.nsctn.domateis

import android.Manifest
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.nsctn.domateis.config.ClockFaceRepository
import com.nsctn.domateis.config.ThemeRepository
import com.nsctn.domateis.model.AppTheme
import com.nsctn.domateis.model.ClockFaceSpec
import com.nsctn.domateis.model.PomodoroMode
import com.nsctn.domateis.service.TimerService
import com.nsctn.domateis.service.TimerState
import com.nsctn.domateis.ui.CircularTimerView
import com.nsctn.domateis.ui.ClockStyleOverlay
import com.nsctn.domateis.ui.GifSplashOverlay
import com.nsctn.domateis.ui.InfoDialog
import com.nsctn.domateis.ui.SoundPreferenceDialog
import com.nsctn.domateis.ui.ThemePickerDialog
import com.nsctn.domateis.ui.UiEffects
import com.nsctn.domateis.util.AudioDocumentHelper
import com.nsctn.domateis.util.PreferencesManager
import com.nsctn.domateis.util.RotationGestureController
import com.nsctn.domateis.util.SystemBarHelper

/**
 * Sıfır harici kütüphane bağımlılığına sahip, yüksek performanslı ve sade ana aktivite.
 * Konfigürasyon yükleme, ses dosyası çözme ve sistem çubuğu yönetimi ayrı yardımcı birimlere devredilir.
 */
class MainActivity : Activity(), RotationGestureController.Listener {

    private lateinit var prefs: PreferencesManager
    private lateinit var activeTheme: AppTheme
    private lateinit var activeClockFace: ClockFaceSpec
    private lateinit var rotationController: RotationGestureController

    private val uiHandler = Handler(Looper.getMainLooper())
    private var timerService: TimerService? = null
    private var isBound = false
    private var latestState: TimerState? = null
    private var themeAnimator: ValueAnimator? = null
    private var startedByFaceDown = false
    private var onboardingDialogShowing = false
    private var activeClockOverlay: ClockStyleOverlay? = null
    private var pendingAudioPickCallback: ((uri: String, displayName: String) -> Unit)? = null

    // UI Bileşenleri
    private lateinit var hostContainer: FrameLayout
    private lateinit var rootLayout: LinearLayout
    private lateinit var titleView: TextView
    private lateinit var soundSummaryView: TextView
    private lateinit var infoButton: ImageButton
    private lateinit var soundButton: ImageButton
    private lateinit var themeButton: ImageButton
    private lateinit var bodyContainer: LinearLayout
    private lateinit var timerColumn: LinearLayout
    private lateinit var controlsColumn: LinearLayout
    private lateinit var modeBar: LinearLayout
    private val modeTabs = linkedMapOf<PomodoroMode, TextView>()
    private lateinit var timerView: CircularTimerView
    private lateinit var gestureFeedbackView: TextView
    private lateinit var resetButton: ImageButton
    private lateinit var primaryButton: LinearLayout
    private lateinit var primaryIcon: ImageView
    private lateinit var primaryLabel: TextView
    private lateinit var skipButton: ImageButton

    private val hideFeedbackRunnable = Runnable {
        gestureFeedbackView.animate()
            .alpha(0f)
            .setDuration(300L)
            .start()
    }

    private val showClockHintRunnable = Runnable {
        if (!isFinishing && !isDestroyed && !prefs.clockStyleHintShown && activeClockOverlay == null) {
            prefs.clockStyleHintShown = true
            showGestureFeedback(getString(R.string.clock_style_tip), durationMs = 3400L)
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? TimerService.LocalBinder ?: return
            timerService = binder.getService()
            isBound = true
            timerService?.setStateListener { state ->
                runOnUiThread { renderState(state) }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            timerService = null
            isBound = false
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)
        activeTheme = ThemeRepository.findById(this, prefs.selectedThemeId)
        activeClockFace = ClockFaceRepository.findById(this, prefs.selectedClockFaceId)
        rotationController = RotationGestureController(this, this)

        SystemBarHelper.configureEdgeToEdge(window)
        buildUi()
        timerView.applySpec(activeClockFace)
        applyOrientationLayout(resources.configuration.orientation)
        applyThemeInstant(activeTheme, PomodoroMode.FOCUS)
        refreshSoundUi()

        if (savedInstanceState == null) {
            GifSplashOverlay.attach(hostContainer) {
                if (!isFinishing && !isDestroyed) {
                    runInitialEntryFlow()
                }
            }
        } else {
            runInitialEntryFlow()
        }

        val serviceIntent = Intent(this, TimerService::class.java)
        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)
    }

    override fun onResume() {
        super.onResume()
        if (prefs.rotationGesturesEnabled) {
            rotationController.start()
        }
    }

    override fun onPause() {
        rotationController.stop()
        super.onPause()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        activeClockOverlay?.dismiss()
        applyOrientationLayout(newConfig.orientation)
    }

    override fun onDestroy() {
        uiHandler.removeCallbacks(hideFeedbackRunnable)
        uiHandler.removeCallbacks(showClockHintRunnable)
        activeClockOverlay?.dismiss()
        themeAnimator?.cancel()
        rotationController.stop()
        timerService?.setStateListener(null)
        if (isBound) {
            unbindService(serviceConnection)
            isBound = false
        }
        super.onDestroy()
    }

    /**
     * Uygulamaya ilk girişte önce zarif ses/titreşim tercih penceresini gösterir (varsayılan: sessiz titreşim),
     * ardından odaklanma sırasında veya sonunda bölünme olmaması için bildirim iznini en başta ister.
     */
    private fun runInitialEntryFlow() {
        if (!prefs.onboardingCompleted) {
            if (onboardingDialogShowing) return
            onboardingDialogShowing = true
            SoundPreferenceDialog.show(
                context = this,
                theme = activeTheme,
                prefs = prefs,
                isFirstLaunch = true,
                onPickCustomSound = { callback -> pickCustomAudio(callback) },
                onSaved = {
                    onboardingDialogShowing = false
                    refreshSoundUi()
                    showSoundStatusFeedback()
                    requestUpfrontNotificationPermission()
                    scheduleClockStyleHintIfNeeded(delayMs = 2800L)
                }
            )
        } else {
            if (!prefs.initialPermissionRequested) {
                requestUpfrontNotificationPermission()
            }
            scheduleClockStyleHintIfNeeded(delayMs = 900L)
        }
    }

    private fun scheduleClockStyleHintIfNeeded(delayMs: Long) {
        if (prefs.clockStyleHintShown) return
        uiHandler.removeCallbacks(showClockHintRunnable)
        uiHandler.postDelayed(showClockHintRunnable, delayMs)
    }

    private fun openClockStyleOverlay() {
        if (activeClockOverlay != null) return
        prefs.clockStyleHintShown = true
        uiHandler.removeCallbacks(showClockHintRunnable)

        val mode = latestState?.mode ?: PomodoroMode.FOCUS
        activeClockOverlay = ClockStyleOverlay.show(
            hostContainer = hostContainer,
            blurTarget = rootLayout,
            anchorTimerView = timerView,
            clockFaces = ClockFaceRepository.all(this),
            currentSpec = activeClockFace,
            theme = activeTheme,
            mode = mode,
            progress = timerView.progress,
            timeText = timerView.timeText,
            subtitleText = timerView.subtitleText,
            onSpecPreviewed = { selectedFace ->
                activeClockFace = selectedFace
                prefs.selectedClockFaceId = selectedFace.id
                timerView.applySpec(selectedFace)
            },
            onDismissed = { finalFace ->
                activeClockOverlay = null
                activeClockFace = finalFace
                prefs.selectedClockFaceId = finalFace.id
                timerView.applySpec(finalFace)
            }
        )
    }

    private fun openSoundSettingsModal() {
        SoundPreferenceDialog.show(
            context = this,
            theme = activeTheme,
            prefs = prefs,
            isFirstLaunch = false,
            onPickCustomSound = { callback -> pickCustomAudio(callback) },
            onSaved = {
                refreshSoundUi()
                showSoundStatusFeedback()
            }
        )
    }

    @Suppress("DEPRECATION")
    private fun pickCustomAudio(onPicked: (uri: String, displayName: String) -> Unit) {
        pendingAudioPickCallback = onPicked
        runCatching {
            startActivityForResult(AudioDocumentHelper.createPickIntent(), REQ_PICK_AUDIO)
        }.onFailure {
            pendingAudioPickCallback = null
        }
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_PICK_AUDIO) {
            val callback = pendingAudioPickCallback
            pendingAudioPickCallback = null
            if (resultCode == RESULT_OK) {
                val uri = data?.data ?: return
                AudioDocumentHelper.persistReadPermission(this, uri)
                val displayName = AudioDocumentHelper.resolveDisplayName(this, uri)
                callback?.invoke(uri.toString(), displayName)
            }
        }
    }

    private fun activeSoundLabel(): String =
        if (prefs.useCustomSound && !prefs.customSoundName.isNullOrBlank()) {
            prefs.customSoundName!!
        } else {
            getString(prefs.selectedChime.titleResId)
        }

    private fun currentSoundSummaryText(): String =
        if (prefs.soundEnabled) {
            getString(
                R.string.sound_summary_audible,
                activeSoundLabel(),
                prefs.soundVolume
            )
        } else {
            getString(R.string.sound_summary_silent)
        }

    private fun refreshSoundUi() {
        val mode = latestState?.mode ?: PomodoroMode.FOCUS
        soundButton.setImageResource(
            if (prefs.soundEnabled) R.drawable.ic_sound_on else R.drawable.ic_vibrate
        )
        soundButton.setColorFilter(
            if (prefs.soundEnabled) activeTheme.accentFor(mode) else activeTheme.textSecondary
        )
        soundSummaryView.text = currentSoundSummaryText()
    }

    private fun showSoundStatusFeedback() {
        val message = if (prefs.soundEnabled) {
            getString(
                R.string.feedback_sound_audible,
                activeSoundLabel(),
                prefs.soundVolume
            )
        } else {
            getString(R.string.feedback_sound_silent)
        }
        showGestureFeedback(message)
    }

    // --- Döndürme Hareketleri (Yatay & Dikey) ---

    override fun onNextModeGesture() {
        val service = timerService ?: return
        if (service.getCurrentState().isRunning) return
        val nextMode = service.cycleMode(1)
        rootLayout.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        showGestureFeedback(getString(R.string.gesture_rotated_right, getString(nextMode.titleResId)))
    }

    override fun onPreviousModeGesture() {
        val service = timerService ?: return
        if (service.getCurrentState().isRunning) return
        val prevMode = service.cycleMode(-1)
        rootLayout.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        showGestureFeedback(getString(R.string.gesture_rotated_left, getString(prevMode.titleResId)))
    }

    override fun onToggleStartPauseGesture() {
        val service = timerService ?: return
        service.toggleStartPause()
        rootLayout.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        val running = service.getCurrentState().isRunning
        showGestureFeedback(
            getString(if (running) R.string.gesture_upside_down_started else R.string.gesture_upside_down_paused)
        )
    }

    override fun onFaceDownStartGesture() {
        val service = timerService ?: return
        if (!service.getCurrentState().isRunning) {
            service.startTimer()
            startedByFaceDown = true
            rootLayout.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            showGestureFeedback(getString(R.string.gesture_face_down_started))
        }
    }

    override fun onFaceUpPauseGesture() {
        val service = timerService ?: return
        if (startedByFaceDown && service.getCurrentState().isRunning) {
            service.pauseTimer()
            startedByFaceDown = false
            rootLayout.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            showGestureFeedback(getString(R.string.gesture_face_up_paused))
        }
    }

    private fun showGestureFeedback(message: String, durationMs: Long = 2100L) {
        uiHandler.removeCallbacks(hideFeedbackRunnable)
        gestureFeedbackView.text = message
        gestureFeedbackView.animate().cancel()
        gestureFeedbackView.animate()
            .alpha(1f)
            .setDuration(180L)
            .start()
        uiHandler.postDelayed(hideFeedbackRunnable, durationMs)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun buildUi() {
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(24), dp(24), dp(24))
        }

        // Sistem çubuklarına göre otomatik boşluk (edge-to-edge)
        rootLayout.setOnApplyWindowInsetsListener { view, insets ->
            val top = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars()).top
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetTop
            }
            val bottom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            val left = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars()).left
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetLeft
            }
            val right = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.getInsets(WindowInsets.Type.systemBars()).right
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetRight
            }
            view.setPadding(left + dp(24), top + dp(14), right + dp(24), bottom + dp(18))
            insets
        }

        // Üst Çubuk: Uygulama adı + aktif ses özeti + Bilgi, Ses & Tema/Ayar butonları
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val logoBadge = ImageView(this).apply {
            setImageResource(R.drawable.app_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFFFFFFFF.toInt())
            }
            clipToOutline = true
        }
        topBar.addView(logoBadge, LinearLayout.LayoutParams(dp(34), dp(34)).apply {
            marginEnd = dp(10)
        })

        val titleColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(48)
            setPadding(dp(4), 0, dp(4), 0)
            UiEffects.attachPressScale(this, 0.98f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                openSoundSettingsModal()
            }
        }

        titleView = TextView(this).apply {
            text = getString(R.string.app_name)
            textSize = 17.5f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            letterSpacing = 0.02f
        }
        titleColumn.addView(titleView)

        soundSummaryView = TextView(this).apply {
            text = currentSoundSummaryText()
            textSize = 11.5f
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(0, dp(1), 0, 0)
        }
        titleColumn.addView(soundSummaryView)

        topBar.addView(titleColumn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))

        infoButton = createIconButton(
            R.drawable.ic_info,
            getString(R.string.action_info),
            paddingDp = 13
        ) {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            InfoDialog.show(this, activeTheme)
        }.also { UiEffects.attachPressScale(it, 0.90f) }
        topBar.addView(infoButton, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            marginEnd = dp(4)
        })

        soundButton = createIconButton(
            if (prefs.soundEnabled) R.drawable.ic_sound_on else R.drawable.ic_vibrate,
            getString(R.string.action_sound_toggle),
            paddingDp = 13
        ) {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            openSoundSettingsModal()
        }.apply {
            UiEffects.attachPressScale(this, 0.90f)
            setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                prefs.soundEnabled = !prefs.soundEnabled
                refreshSoundUi()
                showSoundStatusFeedback()
                true
            }
        }
        topBar.addView(soundButton, LinearLayout.LayoutParams(dp(48), dp(48)).apply {
            marginEnd = dp(4)
        })

        themeButton = createIconButton(
            R.drawable.ic_palette,
            getString(R.string.action_theme_settings),
            paddingDp = 13
        ) {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            ThemePickerDialog.show(
                context = this,
                themes = ThemeRepository.all(this),
                clockFaces = ClockFaceRepository.all(this),
                currentTheme = activeTheme,
                currentClockFace = activeClockFace,
                currentPreset = prefs.durationPreset,
                soundSummaryText = currentSoundSummaryText(),
                rotationGesturesEnabled = prefs.rotationGesturesEnabled,
                onThemeSelected = { selected ->
                    val previous = activeTheme
                    activeTheme = selected
                    prefs.selectedThemeId = selected.id
                    animateThemeTransition(previous, selected, latestState?.mode ?: PomodoroMode.FOCUS)
                },
                onClockFaceSelected = { selectedFace ->
                    activeClockFace = selectedFace
                    prefs.selectedClockFaceId = selectedFace.id
                    timerView.applySpec(selectedFace)
                },
                onPresetSelected = { preset ->
                    timerService?.updatePreset(preset)
                },
                onOpenSoundSettings = {
                    openSoundSettingsModal()
                },
                onRotationGesturesToggled = { enabled ->
                    prefs.rotationGesturesEnabled = enabled
                    if (enabled) rotationController.start() else rotationController.stop()
                }
            )
        }.also { UiEffects.attachPressScale(it, 0.90f) }
        topBar.addView(themeButton, LinearLayout.LayoutParams(dp(48), dp(48)))

        rootLayout.addView(topBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        // Ana İçerik Konteyneri (Dikeyde üst-alt, yatayda yan yana)
        bodyContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        // Sayaç Sütunu (sade kadran + geçici hareket/durum geri bildirimi)
        timerColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        timerView = CircularTimerView(this).apply {
            accessibilityDelegate = object : View.AccessibilityDelegate() {
                override fun onInitializeAccessibilityNodeInfo(
                    host: View,
                    info: android.view.accessibility.AccessibilityNodeInfo
                ) {
                    super.onInitializeAccessibilityNodeInfo(host, info)
                    val state = latestState
                    val modeLabel = getString((state?.mode ?: PomodoroMode.FOCUS).titleResId)
                    val timeLabel = state?.formattedTime ?: timeText
                    info.contentDescription = "$modeLabel, $timeLabel, ${primaryLabel.text}"
                }
            }
            UiEffects.attachPressScale(this, 0.97f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                startedByFaceDown = false
                timerService?.toggleStartPause()
            }
            setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                openClockStyleOverlay()
                true
            }
        }
        timerColumn.addView(timerView, LinearLayout.LayoutParams(dp(296), dp(296)))

        // Geri bildirim etiketi (yalnızca hareket veya ses durumu değiştiğinde görünür)
        gestureFeedbackView = TextView(this).apply {
            textSize = 12f
            alpha = 0f
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        timerColumn.addView(gestureFeedbackView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(18)
        })

        // Kontrol Sütunu (Mod seçici + Butonlar)
        controlsColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
        }

        modeBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(4), dp(4), dp(4), dp(4))
        }

        PomodoroMode.entries.forEach { mode ->
            val tab = TextView(this).apply {
                text = getString(mode.titleResId)
                textSize = 13.5f
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                minHeight = dp(48)
                minimumHeight = dp(48)
                UiEffects.attachPressScale(this, 0.96f)
                setOnClickListener {
                    it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    timerService?.selectMode(mode)
                }
            }
            modeTabs[mode] = tab
            modeBar.addView(tab, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        controlsColumn.addView(modeBar, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        val controlsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        resetButton = createIconButton(R.drawable.ic_reset, getString(R.string.action_reset)) {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            startedByFaceDown = false
            timerService?.resetTimer()
        }.also { UiEffects.attachPressScale(it, 0.92f) }
        controlsRow.addView(resetButton, LinearLayout.LayoutParams(dp(52), dp(52)).apply {
            marginEnd = dp(16)
        })

        primaryButton = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(26), dp(16), dp(30), dp(16))
            UiEffects.attachPressScale(this, 0.96f)
            setOnClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                startedByFaceDown = false
                timerService?.toggleStartPause()
            }
        }

        primaryIcon = ImageView(this).apply {
            setImageResource(R.drawable.ic_play)
        }
        primaryButton.addView(primaryIcon, LinearLayout.LayoutParams(dp(22), dp(22)).apply {
            marginEnd = dp(8)
        })

        primaryLabel = TextView(this).apply {
            text = getString(R.string.action_start)
            textSize = 16f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        primaryButton.addView(primaryLabel, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ))

        controlsRow.addView(primaryButton, LinearLayout.LayoutParams(dp(166), dp(58)))

        skipButton = createIconButton(R.drawable.ic_skip, getString(R.string.action_skip)) {
            it.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            startedByFaceDown = false
            timerService?.skipToNext()
        }.also { UiEffects.attachPressScale(it, 0.92f) }
        controlsRow.addView(skipButton, LinearLayout.LayoutParams(dp(52), dp(52)).apply {
            marginStart = dp(16)
        })

        controlsColumn.addView(controlsRow, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply {
            topMargin = dp(28)
        })

        bodyContainer.addView(timerColumn)
        bodyContainer.addView(controlsColumn)

        rootLayout.addView(bodyContainer, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            0,
            1f
        ))

        hostContainer = FrameLayout(this).apply {
            addView(rootLayout, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
        }

        setContentView(hostContainer)
    }

    private fun applyOrientationLayout(orientation: Int) {
        val isLandscape = orientation == Configuration.ORIENTATION_LANDSCAPE
        bodyContainer.removeAllViews()

        if (isLandscape) {
            bodyContainer.orientation = LinearLayout.HORIZONTAL
            timerView.layoutParams = LinearLayout.LayoutParams(dp(228), dp(228))
            bodyContainer.addView(timerColumn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f))
            bodyContainer.addView(controlsColumn, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f).apply {
                marginStart = dp(20)
            })
            if (modeBar.parent != controlsColumn) {
                (modeBar.parent as? LinearLayout)?.removeView(modeBar)
                controlsColumn.addView(modeBar, 0, LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ))
            }
        } else {
            bodyContainer.orientation = LinearLayout.VERTICAL
            timerView.layoutParams = LinearLayout.LayoutParams(dp(296), dp(296))
            controlsColumn.removeView(modeBar)
            bodyContainer.addView(modeBar, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(18)
            })
            bodyContainer.addView(timerColumn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            ))
            bodyContainer.addView(controlsColumn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(6)
            })
        }
    }

    private fun createIconButton(
        iconRes: Int,
        description: String,
        paddingDp: Int = 10,
        onClick: (View) -> Unit
    ): ImageButton =
        ImageButton(this).apply {
            setImageResource(iconRes)
            scaleType = ImageView.ScaleType.CENTER_INSIDE
            contentDescription = description
            setPadding(dp(paddingDp), dp(paddingDp), dp(paddingDp), dp(paddingDp))
            setOnClickListener(onClick)
        }

    private fun renderState(state: TimerState) {
        val prevState = latestState
        latestState = state

        timerView.progress = state.progress
        timerView.timeText = state.formattedTime
        val modeSubtitle = getString(state.mode.titleResId).uppercase()
        if (prevState?.mode != state.mode) {
            timerView.subtitleText = modeSubtitle
        }
        activeClockOverlay?.updateLiveTimer(state.progress, state.formattedTime, modeSubtitle)

        if (prevState?.isRunning != state.isRunning) {
            if (state.isRunning) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }

        val isResume = !state.isRunning && state.remainingMs < state.totalMs && state.remainingMs > 0L
        val prevResume = prevState != null && !prevState.isRunning && prevState.remainingMs < prevState.totalMs && prevState.remainingMs > 0L

        if (prevState?.isRunning != state.isRunning || isResume != prevResume) {
            if (state.isRunning) {
                primaryIcon.setImageResource(R.drawable.ic_pause)
                primaryLabel.text = getString(R.string.action_pause)
            } else {
                primaryIcon.setImageResource(R.drawable.ic_play)
                primaryLabel.text = if (isResume) {
                    getString(R.string.action_resume)
                } else {
                    getString(R.string.action_start)
                }
            }
        }

        if (prevState?.mode != state.mode || prevState.isRunning != state.isRunning) {
            applyThemeInstant(activeTheme, state.mode)
        }
    }

    private fun animateThemeTransition(from: AppTheme, to: AppTheme, mode: PomodoroMode) {
        themeAnimator?.cancel()
        val evaluator = ArgbEvaluator()
        SystemBarHelper.updateSystemBars(window, to.isLight)

        themeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedValue as Float
                val blended = AppTheme(
                    id = to.id,
                    labels = to.labels,
                    isLight = to.isLight,
                    background = evaluator.evaluate(f, from.background, to.background) as Int,
                    surface = evaluator.evaluate(f, from.surface, to.surface) as Int,
                    surfaceElevated = evaluator.evaluate(f, from.surfaceElevated, to.surfaceElevated) as Int,
                    textPrimary = evaluator.evaluate(f, from.textPrimary, to.textPrimary) as Int,
                    textSecondary = evaluator.evaluate(f, from.textSecondary, to.textSecondary) as Int,
                    focusAccent = evaluator.evaluate(f, from.focusAccent, to.focusAccent) as Int,
                    breakAccent = evaluator.evaluate(f, from.breakAccent, to.breakAccent) as Int,
                    ringTrack = evaluator.evaluate(f, from.ringTrack, to.ringTrack) as Int,
                    onAccent = evaluator.evaluate(f, from.onAccent, to.onAccent) as Int
                )
                applyThemeColors(blended, mode)
            }
            start()
        }
    }

    private fun applyThemeInstant(theme: AppTheme, mode: PomodoroMode) {
        SystemBarHelper.updateSystemBars(window, theme.isLight)
        applyThemeColors(theme, mode)
    }

    private fun setRoundedBackground(view: View, color: Int, cornerRadius: Float) {
        val bg = view.background as? GradientDrawable
        if (bg != null) {
            bg.setColor(color)
            bg.cornerRadius = cornerRadius
        } else {
            view.background = GradientDrawable().apply {
                setColor(color)
                this.cornerRadius = cornerRadius
            }
        }
    }

    private fun applyThemeColors(theme: AppTheme, mode: PomodoroMode) {
        val accent = theme.accentFor(mode)
        val d = resources.displayMetrics.density
        val pillRadius = 999f * d
        val ripple = UiEffects.rippleColor(theme)

        rootLayout.setBackgroundColor(theme.background)
        titleView.setTextColor(theme.textPrimary)
        soundSummaryView.setTextColor(theme.textSecondary)

        val titleParent = titleView.parent as? View
        titleParent?.background = UiEffects.roundedRipple(Color.TRANSPARENT, 12f * d, ripple)

        // Üst çubuk butonları sakin ghost stil (dikkat sayaca odaklanır)
        infoButton.background = UiEffects.circleRipple(Color.TRANSPARENT, ripple)
        infoButton.setColorFilter(theme.textSecondary)

        soundButton.background = UiEffects.circleRipple(Color.TRANSPARENT, ripple)
        soundButton.setColorFilter(if (prefs.soundEnabled) accent else theme.textSecondary)

        themeButton.background = UiEffects.circleRipple(Color.TRANSPARENT, ripple)
        themeButton.setColorFilter(theme.textSecondary)

        resetButton.background = UiEffects.circleRipple(theme.surface, ripple)
        resetButton.setColorFilter(theme.textSecondary)

        skipButton.background = UiEffects.circleRipple(theme.surface, ripple)
        skipButton.setColorFilter(theme.textSecondary)

        setRoundedBackground(modeBar, theme.surface, pillRadius)

        modeTabs.forEach { (tabMode, tabView) ->
            val selected = tabMode == mode
            tabView.background = UiEffects.roundedRipple(
                fillColor = if (selected) theme.surfaceElevated else Color.TRANSPARENT,
                cornerRadiusPx = pillRadius,
                rippleColor = ripple
            )
            tabView.setTextColor(if (selected) theme.textPrimary else theme.textSecondary)
        }

        timerView.applyColors(
            trackColor = theme.ringTrack,
            accentColor = accent,
            primaryTextColor = theme.textPrimary,
            secondaryTextColor = theme.textSecondary
        )

        gestureFeedbackView.setTextColor(theme.textSecondary)
        setRoundedBackground(gestureFeedbackView, theme.surface, pillRadius)

        val isRunning = latestState?.isRunning == true
        if (isRunning) {
            primaryButton.background = UiEffects.roundedRipple(
                fillColor = theme.surface,
                cornerRadiusPx = pillRadius,
                rippleColor = ripple,
                strokeWidthPx = dp(1),
                strokeColor = theme.surfaceElevated
            )
            primaryIcon.setColorFilter(theme.textPrimary)
            primaryLabel.setTextColor(theme.textPrimary)
        } else {
            primaryButton.background = UiEffects.roundedRipple(
                fillColor = accent,
                cornerRadiusPx = pillRadius,
                rippleColor = ripple
            )
            primaryIcon.setColorFilter(theme.onAccent)
            primaryLabel.setTextColor(theme.onAccent)
        }
    }

    private fun requestUpfrontNotificationPermission() {
        prefs.initialPermissionRequested = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
            }
        }
    }

    companion object {
        private const val REQ_PICK_AUDIO = 201
    }
}
