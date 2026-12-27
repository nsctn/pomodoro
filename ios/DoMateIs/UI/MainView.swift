import SwiftUI
import UIKit

/// Main DoMateIs screen matching Android's `MainActivity` layout, interactions,
/// adaptive portrait/landscape split, smooth theme transitions, and orbital dial picker.
struct MainView: View {
    @Environment(\.scenePhase) private var scenePhase

    private let prefs: PreferencesManager
    private let themes: [AppTheme]
    private let clockFaces: [ClockFaceSpec]
    private let rotationController = RotationGestureController()

    @StateObject private var timerService: TimerService

    @State private var activeTheme: AppTheme
    @State private var activeClockFace: ClockFaceSpec
    @State private var selectedPreset: DurationPreset
    @State private var soundEnabled: Bool
    @State private var soundSummaryText: String
    @State private var rotationGesturesEnabled: Bool

    @State private var startedByFaceDown = false
    @State private var showSplash = true
    @State private var showClockOverlay = false
    @State private var showInfoSheet = false
    @State private var showThemeSheet = false
    @State private var showSoundSheet = false
    @State private var soundSheetIsFirstLaunch = false
    @State private var pendingSoundSheetAfterThemeDismiss = false

    @State private var feedbackMessage = ""
    @State private var feedbackVisible = false
    @State private var hideFeedbackWorkItem: DispatchWorkItem?
    @State private var clockHintWorkItem: DispatchWorkItem?

    init() {
        let prefs = PreferencesManager()
        let themes = ThemeRepository.shared.all()
        let clockFaces = ClockFaceRepository.shared.all()
        let initialTheme = ThemeRepository.shared.findById(prefs.selectedThemeId)
        let initialFace = ClockFaceRepository.shared.findById(prefs.selectedClockFaceId)

        self.prefs = prefs
        self.themes = themes
        self.clockFaces = clockFaces

        _timerService = StateObject(wrappedValue: TimerService(prefs: prefs))
        _activeTheme = State(initialValue: initialTheme)
        _activeClockFace = State(initialValue: initialFace)
        _selectedPreset = State(initialValue: prefs.durationPreset)
        _soundEnabled = State(initialValue: prefs.soundEnabled)
        _soundSummaryText = State(initialValue: Self.buildSoundSummary(prefs: prefs))
        _rotationGesturesEnabled = State(initialValue: prefs.rotationGesturesEnabled)
    }

    var body: some View {
        let state = timerService.state
        let accent = activeTheme.accent(for: state.mode)

        ZStack {
            activeTheme.background.color
                .ignoresSafeArea()

            GeometryReader { proxy in
                let isLandscape = proxy.size.width > proxy.size.height

                VStack(spacing: 0) {
                    topBar(mode: state.mode, accent: accent)
                        .padding(.top, 14)

                    if isLandscape {
                        HStack(spacing: 20) {
                            timerColumn(state: state, size: min(proxy.size.height * 0.68, 228))
                                .frame(maxWidth: .infinity, maxHeight: .infinity)

                            VStack(spacing: 28) {
                                modeBar(selectedMode: state.mode)
                                controlsRow(state: state, accent: accent)
                            }
                            .frame(maxWidth: .infinity, maxHeight: .infinity)
                        }
                        .padding(.bottom, 12)
                    } else {
                        modeBar(selectedMode: state.mode)
                            .padding(.top, 18)

                        Spacer(minLength: 8)

                        timerColumn(state: state, size: min(proxy.size.width - 48, 296))

                        Spacer(minLength: 8)

                        controlsRow(state: state, accent: accent)
                            .padding(.bottom, 18)
                    }
                }
                .padding(.horizontal, 24)
            }
            .blur(radius: showClockOverlay ? 20 : 0)
            .accessibilityHidden(showClockOverlay)
            .animation(.easeOut(duration: 0.22), value: showClockOverlay)

            if showClockOverlay {
                ClockStyleOverlay(
                    clockFaces: clockFaces,
                    selectedSpec: $activeClockFace,
                    theme: activeTheme,
                    mode: state.mode,
                    progress: state.progress,
                    timeText: state.formattedTime,
                    subtitleText: state.mode.localizedTitle.uppercased(),
                    onSpecSelected: { face in
                        activeClockFace = face
                        prefs.selectedClockFaceId = face.id
                    },
                    onDismiss: {
                        showClockOverlay = false
                    }
                )
                .zIndex(10)
            }

            if showSplash {
                SplashOverlayView(theme: activeTheme) {
                    showSplash = false
                    runInitialEntryFlow()
                }
                .zIndex(20)
            }
        }
        .preferredColorScheme(activeTheme.isLight ? .light : .dark)
        .animation(.easeOut(duration: 0.32), value: activeTheme.id)
        .sheet(isPresented: $showInfoSheet) {
            InfoSheet(theme: activeTheme)
        }
        .sheet(isPresented: $showThemeSheet, onDismiss: {
            if pendingSoundSheetAfterThemeDismiss {
                pendingSoundSheetAfterThemeDismiss = false
                openSoundSettingsModal()
            }
        }) {
            ThemePickerSheet(
                themes: themes,
                clockFaces: clockFaces,
                selectedTheme: $activeTheme,
                selectedClockFace: $activeClockFace,
                selectedPreset: $selectedPreset,
                soundSummaryText: soundSummaryText,
                rotationGesturesEnabled: $rotationGesturesEnabled,
                onThemeSelected: { selected in
                    activeTheme = selected
                    prefs.selectedThemeId = selected.id
                },
                onClockFaceSelected: { selected in
                    activeClockFace = selected
                    prefs.selectedClockFaceId = selected.id
                },
                onPresetSelected: { preset in
                    selectedPreset = preset
                    timerService.updatePreset(preset)
                },
                onOpenSoundSettings: {
                    pendingSoundSheetAfterThemeDismiss = true
                    showThemeSheet = false
                },
                onRotationGesturesToggled: { enabled in
                    prefs.rotationGesturesEnabled = enabled
                    if enabled {
                        rotationController.start()
                    } else {
                        rotationController.stop()
                    }
                }
            )
        }
        .sheet(isPresented: $showSoundSheet) {
            SoundPreferenceSheet(
                theme: activeTheme,
                prefs: prefs,
                isFirstLaunch: soundSheetIsFirstLaunch,
                onSaved: {
                    refreshSoundUI()
                    timerService.refreshScheduledNotificationSound()
                    showSoundStatusFeedback()
                    if soundSheetIsFirstLaunch {
                        requestUpfrontNotificationPermission()
                        scheduleClockStyleHintIfNeeded(delay: 2.8)
                    }
                }
            )
        }
        .onAppear {
            configureRotationController()
            if rotationGesturesEnabled {
                rotationController.start()
            }
            UIApplication.shared.isIdleTimerDisabled = timerService.state.isRunning
        }
        .onDisappear {
            rotationController.stop()
            hideFeedbackWorkItem?.cancel()
            clockHintWorkItem?.cancel()
            UIApplication.shared.isIdleTimerDisabled = false
        }
        .onChange(of: timerService.state.isRunning) { _, running in
            UIApplication.shared.isIdleTimerDisabled = running
        }
        .onChange(of: scenePhase) { _, phase in
            switch phase {
            case .active:
                timerService.syncWithClock()
                if rotationGesturesEnabled {
                    rotationController.start()
                }
            case .background, .inactive:
                rotationController.stop()
            @unknown default:
                break
            }
        }
    }

    // MARK: - Subviews

    private func topBar(mode: PomodoroMode, accent: Color) -> some View {
        HStack(spacing: 4) {
            BrandMarkView()
                .frame(width: 32, height: 32)
                .padding(.trailing, 4)

            Button {
                Haptics.tick()
                openSoundSettingsModal()
            } label: {
                VStack(alignment: .leading, spacing: 1) {
                    Text(NSLocalizedString("app_name", comment: ""))
                        .font(.system(size: 17.5, weight: .medium))
                        .tracking(0.35)
                        .foregroundStyle(activeTheme.textPrimary.color)
                    Text(soundSummaryText)
                        .font(.system(size: 11.5))
                        .foregroundStyle(activeTheme.textSecondary.color)
                        .lineLimit(1)
                        .truncationMode(.tail)
                }
                .padding(.horizontal, 4)
                .frame(minHeight: 48, alignment: .leading)
                .contentShape(Rectangle())
            }
            .buttonStyle(TactilePressButtonStyle(pressedScale: 0.98))

            Spacer(minLength: 4)

            // Info button
            Button {
                Haptics.tick()
                showInfoSheet = true
            } label: {
                Image(systemName: "info.circle")
                    .font(.system(size: 19, weight: .regular))
                    .foregroundStyle(activeTheme.textSecondary.color)
                    .frame(width: 48, height: 48)
                    .contentShape(Circle())
            }
            .buttonStyle(TactilePressButtonStyle(pressedScale: 0.90))
            .accessibilityLabel(NSLocalizedString("action_info", comment: ""))

            // Sound button (tap opens modal, long-press toggles silent/sound)
            Image(systemName: soundEnabled ? "speaker.wave.2" : "iphone.radiowaves.left.and.right")
                .font(.system(size: 18, weight: .regular))
                .foregroundStyle(soundEnabled ? accent : activeTheme.textSecondary.color)
                .frame(width: 48, height: 48)
                .contentShape(Circle())
                .onTapGesture {
                    Haptics.tick()
                    openSoundSettingsModal()
                }
                .onLongPressGesture(minimumDuration: 0.45) {
                    Haptics.longPress()
                    prefs.soundEnabled.toggle()
                    refreshSoundUI()
                    timerService.refreshScheduledNotificationSound()
                    showSoundStatusFeedback()
                }
                .accessibilityElement(children: .ignore)
                .accessibilityAddTraits(.isButton)
                .accessibilityLabel(NSLocalizedString("action_sound_toggle", comment: ""))

            // Theme & Settings button
            Button {
                Haptics.tick()
                showThemeSheet = true
            } label: {
                Image(systemName: "paintpalette")
                    .font(.system(size: 18, weight: .regular))
                    .foregroundStyle(activeTheme.textSecondary.color)
                    .frame(width: 48, height: 48)
                    .contentShape(Circle())
            }
            .buttonStyle(TactilePressButtonStyle(pressedScale: 0.90))
            .accessibilityLabel(NSLocalizedString("action_theme_settings", comment: ""))
        }
    }

    private func modeBar(selectedMode: PomodoroMode) -> some View {
        HStack(spacing: 0) {
            ForEach(PomodoroMode.allCases) { mode in
                let isSelected = mode == selectedMode
                Button {
                    Haptics.tick()
                    startedByFaceDown = false
                    timerService.selectMode(mode)
                } label: {
                    Text(mode.localizedTitle)
                        .font(.system(size: 13.5, weight: .medium))
                        .foregroundStyle(isSelected ? activeTheme.textPrimary.color : activeTheme.textSecondary.color)
                        .lineLimit(1)
                        .minimumScaleFactor(0.85)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .background(
                            Capsule()
                                .fill(isSelected ? activeTheme.surfaceElevated.color : .clear)
                        )
                        .contentShape(Capsule())
                }
                .buttonStyle(TactilePressButtonStyle(pressedScale: 0.96))
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
        .padding(4)
        .background(Capsule().fill(activeTheme.surface.color))
    }

    private func timerColumn(state: TimerState, size: CGFloat) -> some View {
        VStack(spacing: 18) {
            CircularTimerView(
                spec: activeClockFace,
                theme: activeTheme,
                mode: state.mode,
                progress: state.progress,
                timeText: state.formattedTime,
                subtitleText: state.mode.localizedTitle.uppercased()
            )
            .frame(width: size, height: size)
            .contentShape(Rectangle())
            .onTapGesture {
                Haptics.tick()
                startedByFaceDown = false
                timerService.toggleStartPause()
            }
            .onLongPressGesture(minimumDuration: 0.45) {
                Haptics.longPress()
                openClockStyleOverlay()
            }
            .accessibilityElement(children: .ignore)
            .accessibilityAddTraits(.isButton)
            .accessibilityLabel("\(state.mode.localizedTitle), \(state.formattedTime), \(primaryActionLabel(for: state))")

            Text(feedbackMessage.isEmpty ? " " : feedbackMessage)
                .font(.system(size: 12, weight: .medium))
                .foregroundStyle(activeTheme.textSecondary.color)
                .padding(.horizontal, 12)
                .padding(.vertical, 5)
                .background(Capsule().fill(activeTheme.surface.color))
                .opacity(feedbackVisible ? 1.0 : 0.0)
                .animation(.easeOut(duration: feedbackVisible ? 0.18 : 0.30), value: feedbackVisible)
                .accessibilityHidden(!feedbackVisible)
        }
    }

    private func controlsRow(state: TimerState, accent: Color) -> some View {
        HStack(spacing: 16) {
            // Reset
            Button {
                Haptics.tick()
                startedByFaceDown = false
                timerService.resetTimer()
            } label: {
                Image(systemName: "arrow.counterclockwise")
                    .font(.system(size: 18, weight: .medium))
                    .foregroundStyle(activeTheme.textSecondary.color)
                    .frame(width: 52, height: 52)
                    .background(Circle().fill(activeTheme.surface.color))
            }
            .buttonStyle(TactilePressButtonStyle(pressedScale: 0.92))
            .accessibilityLabel(NSLocalizedString("action_reset", comment: ""))

            // Primary Start / Pause / Resume
            Button {
                Haptics.tick()
                startedByFaceDown = false
                timerService.toggleStartPause()
            } label: {
                HStack(spacing: 8) {
                    Image(systemName: state.isRunning ? "pause.fill" : "play.fill")
                        .font(.system(size: 15, weight: .semibold))
                        .foregroundStyle(state.isRunning ? activeTheme.textPrimary.color : activeTheme.onAccent.color)
                    Text(primaryActionLabel(for: state))
                        .font(.system(size: 16, weight: .medium))
                        .foregroundStyle(state.isRunning ? activeTheme.textPrimary.color : activeTheme.onAccent.color)
                }
                .frame(width: 166, height: 58)
                .background(
                    Capsule()
                        .fill(state.isRunning ? activeTheme.surface.color : accent)
                        .overlay(
                            Capsule()
                                .strokeBorder(activeTheme.surfaceElevated.color, lineWidth: state.isRunning ? 1 : 0)
                        )
                )
            }
            .buttonStyle(TactilePressButtonStyle(pressedScale: 0.96))

            // Skip / Next
            Button {
                Haptics.tick()
                startedByFaceDown = false
                timerService.skipToNext()
            } label: {
                Image(systemName: "forward.end.fill")
                    .font(.system(size: 16, weight: .medium))
                    .foregroundStyle(activeTheme.textSecondary.color)
                    .frame(width: 52, height: 52)
                    .background(Circle().fill(activeTheme.surface.color))
            }
            .buttonStyle(TactilePressButtonStyle(pressedScale: 0.92))
            .accessibilityLabel(NSLocalizedString("action_skip", comment: ""))
        }
    }

    // MARK: - Flows & Actions

    private func primaryActionLabel(for state: TimerState) -> String {
        if state.isRunning {
            return NSLocalizedString("action_pause", comment: "")
        } else if state.isResume {
            return NSLocalizedString("action_resume", comment: "")
        } else {
            return NSLocalizedString("action_start", comment: "")
        }
    }

    private func runInitialEntryFlow() {
        if !prefs.onboardingCompleted {
            soundSheetIsFirstLaunch = true
            showSoundSheet = true
        } else {
            if !prefs.initialPermissionRequested {
                requestUpfrontNotificationPermission()
            }
            scheduleClockStyleHintIfNeeded(delay: 0.9)
        }
    }

    private func requestUpfrontNotificationPermission() {
        prefs.initialPermissionRequested = true
        UserNotificationScheduler.shared.requestAuthorization()
    }

    private func openSoundSettingsModal() {
        soundSheetIsFirstLaunch = false
        showSoundSheet = true
    }

    private func openClockStyleOverlay() {
        guard !showClockOverlay else { return }
        prefs.clockStyleHintShown = true
        clockHintWorkItem?.cancel()
        showClockOverlay = true
    }

    private func scheduleClockStyleHintIfNeeded(delay: TimeInterval) {
        guard !prefs.clockStyleHintShown else { return }
        clockHintWorkItem?.cancel()
        let work = DispatchWorkItem {
            guard !prefs.clockStyleHintShown, !showClockOverlay else { return }
            prefs.clockStyleHintShown = true
            showFeedback(NSLocalizedString("clock_style_tip", comment: ""), duration: 3.4)
        }
        clockHintWorkItem = work
        DispatchQueue.main.asyncAfter(deadline: .now() + delay, execute: work)
    }

    private func refreshSoundUI() {
        soundEnabled = prefs.soundEnabled
        soundSummaryText = Self.buildSoundSummary(prefs: prefs)
    }

    private func showSoundStatusFeedback() {
        let message: String
        if prefs.soundEnabled {
            message = String(
                format: NSLocalizedString("feedback_sound_audible", comment: ""),
                Self.activeSoundLabel(prefs: prefs),
                prefs.soundVolume
            )
        } else {
            message = NSLocalizedString("feedback_sound_silent", comment: "")
        }
        showFeedback(message)
    }

    private func showFeedback(_ message: String, duration: TimeInterval = 2.1) {
        hideFeedbackWorkItem?.cancel()
        feedbackMessage = message
        feedbackVisible = true
        let work = DispatchWorkItem {
            feedbackVisible = false
        }
        hideFeedbackWorkItem = work
        DispatchQueue.main.asyncAfter(deadline: .now() + duration, execute: work)
    }

    private func configureRotationController() {
        rotationController.onEvent = { event in
            switch event {
            case .nextMode:
                guard !timerService.state.isRunning else { return }
                let mode = timerService.cycleMode(step: 1)
                Haptics.tick()
                showFeedback(String(format: NSLocalizedString("gesture_rotated_right", comment: ""), mode.localizedTitle))
            case .previousMode:
                guard !timerService.state.isRunning else { return }
                let mode = timerService.cycleMode(step: -1)
                Haptics.tick()
                showFeedback(String(format: NSLocalizedString("gesture_rotated_left", comment: ""), mode.localizedTitle))
            case .toggleStartPause:
                timerService.toggleStartPause()
                Haptics.longPress()
                let key = timerService.state.isRunning ? "gesture_upside_down_started" : "gesture_upside_down_paused"
                showFeedback(NSLocalizedString(key, comment: ""))
            case .faceDownStart:
                guard !timerService.state.isRunning else { return }
                timerService.startTimer()
                startedByFaceDown = true
                Haptics.longPress()
                showFeedback(NSLocalizedString("gesture_face_down_started", comment: ""))
            case .faceUpPause:
                guard startedByFaceDown && timerService.state.isRunning else { return }
                timerService.pauseTimer()
                startedByFaceDown = false
                Haptics.tick()
                showFeedback(NSLocalizedString("gesture_face_up_paused", comment: ""))
            }
        }
    }

    private static func activeSoundLabel(prefs: PreferencesManager) -> String {
        if prefs.useCustomSound, let name = prefs.customSoundName, !name.isEmpty {
            return name
        }
        return prefs.selectedChime.localizedTitle
    }

    private static func buildSoundSummary(prefs: PreferencesManager) -> String {
        if prefs.soundEnabled {
            return String(
                format: NSLocalizedString("sound_summary_audible", comment: ""),
                activeSoundLabel(prefs: prefs),
                prefs.soundVolume
            )
        }
        return NSLocalizedString("sound_summary_silent", comment: "")
    }
}
