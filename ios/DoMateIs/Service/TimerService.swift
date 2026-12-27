import Combine
import Foundation

/// Single-responsibility Pomodoro timer state machine matching Android's `TimerService`.
/// Maintains accurate `Date`-based countdowns, 4-focus-to-long-break cycling,
/// background local notifications, and relaunch state recovery.
@MainActor
final class TimerService: ObservableObject {
    @Published private(set) var state: TimerState
    @Published private(set) var preset: DurationPreset

    private let prefs: PreferencesManager
    private let notifications: NotificationScheduling
    private let nowProvider: () -> Date
    private let playChimeOnFinish: Bool

    private var mode: PomodoroMode = .focus
    private var totalMs: Int64
    private var remainingMs: Int64
    private var isRunning = false
    private var endDate: Date?
    private var completedFocusInCycle: Int
    private var tickTimer: Timer?

    init(
        prefs: PreferencesManager,
        notifications: NotificationScheduling = UserNotificationScheduler.shared,
        nowProvider: @escaping () -> Date = { Date() },
        playChimeOnFinish: Bool = true
    ) {
        self.prefs = prefs
        self.notifications = notifications
        self.nowProvider = nowProvider
        self.playChimeOnFinish = playChimeOnFinish

        let initialPreset = prefs.durationPreset
        self.preset = initialPreset
        self.completedFocusInCycle = prefs.completedFocusToday % 4

        let initialTotal = initialPreset.durationMillis(for: .focus)
        self.totalMs = initialTotal
        self.remainingMs = initialTotal
        self.state = TimerState(
            mode: .focus,
            totalMs: initialTotal,
            remainingMs: initialTotal,
            isRunning: false,
            completedFocusInCycle: self.completedFocusInCycle
        )

        restoreSnapshotIfAvailable()
    }

    deinit {
        tickTimer?.invalidate()
    }

    // MARK: - Controls

    func toggleStartPause() {
        if isRunning {
            pauseTimer()
        } else {
            startTimer()
        }
    }

    func startTimer() {
        guard !isRunning else { return }
        if playChimeOnFinish {
            ChimePlayer.shared.stopPreview()
        }
        if remainingMs <= 0 {
            remainingMs = totalMs
        }

        isRunning = true
        let targetEnd = nowProvider().addingTimeInterval(Double(remainingMs) / 1000.0)
        endDate = targetEnd

        persistRunningSnapshot(endDate: targetEnd)
        scheduleNotification(remainingSeconds: Double(remainingMs) / 1000.0, finishedMode: mode)
        startTickLoop()
        publishState()
    }

    func pauseTimer() {
        guard isRunning else { return }
        if let endDate {
            let left = Int64(max(endDate.timeIntervalSince(nowProvider()) * 1000.0, 0.0))
            remainingMs = left
        }
        isRunning = false
        endDate = nil
        stopTickLoop()
        notifications.cancelPendingCompletion()
        persistPausedSnapshot()
        publishState()
    }

    func resetTimer() {
        if playChimeOnFinish {
            ChimePlayer.shared.stopPreview()
        }
        isRunning = false
        endDate = nil
        stopTickLoop()
        notifications.cancelPendingCompletion()
        totalMs = preset.durationMillis(for: mode)
        remainingMs = totalMs
        prefs.clearTimerSnapshot()
        publishState()
    }

    func selectMode(_ newMode: PomodoroMode) {
        if mode == newMode && !isRunning { return }
        if playChimeOnFinish {
            ChimePlayer.shared.stopPreview()
        }
        isRunning = false
        endDate = nil
        stopTickLoop()
        notifications.cancelPendingCompletion()
        mode = newMode
        totalMs = preset.durationMillis(for: mode)
        remainingMs = totalMs
        prefs.clearTimerSnapshot()
        publishState()
    }

    func skipToNext() {
        if playChimeOnFinish {
            ChimePlayer.shared.stopPreview()
        }
        isRunning = false
        endDate = nil
        stopTickLoop()
        notifications.cancelPendingCompletion()
        advanceMode(countAsCompleted: false)
        prefs.clearTimerSnapshot()
        publishState()
    }

    @discardableResult
    func cycleMode(step: Int) -> PomodoroMode {
        let modes = PomodoroMode.allCases
        guard let currentIndex = modes.firstIndex(of: mode) else { return mode }
        let count = modes.count
        let nextIndex = ((currentIndex + step) % count + count) % count
        let target = modes[nextIndex]
        selectMode(target)
        return target
    }

    func updatePreset(_ newPreset: DurationPreset) {
        guard preset != newPreset else { return }
        preset = newPreset
        prefs.durationPreset = newPreset
        isRunning = false
        endDate = nil
        stopTickLoop()
        notifications.cancelPendingCompletion()
        totalMs = preset.durationMillis(for: mode)
        remainingMs = totalMs
        prefs.clearTimerSnapshot()
        publishState()
    }

    /// Re-syncs timer state when returning to foreground from background/suspension.
    func syncWithClock() {
        guard isRunning, let endDate else { return }
        let leftMs = Int64(max(endDate.timeIntervalSince(nowProvider()) * 1000.0, 0.0))
        if leftMs <= 0 {
            completeTimer(playedInBackground: true)
        } else {
            remainingMs = leftMs
            startTickLoop()
            publishState()
        }
    }

    /// Updates the pending notification sound immediately if user edits sound settings mid-session.
    func refreshScheduledNotificationSound() {
        guard isRunning, let endDate else { return }
        let leftSeconds = max(endDate.timeIntervalSince(nowProvider()), 0.0)
        guard leftSeconds > 0 else { return }
        scheduleNotification(remainingSeconds: leftSeconds, finishedMode: mode)
    }

    // MARK: - Internal State Transitions

    private func tick() {
        guard isRunning, let endDate else {
            stopTickLoop()
            return
        }
        let leftMs = Int64(max(endDate.timeIntervalSince(nowProvider()) * 1000.0, 0.0))
        remainingMs = leftMs
        if leftMs <= 0 {
            completeTimer(playedInBackground: false)
        } else {
            publishState()
        }
    }

    private func completeTimer(playedInBackground: Bool) {
        isRunning = false
        endDate = nil
        stopTickLoop()
        notifications.cancelPendingCompletion()

        let finishedMode = mode
        advanceMode(countAsCompleted: true)
        prefs.clearTimerSnapshot()
        publishState()

        if !playedInBackground {
            notifications.showImmediateCompletion(finishedMode: finishedMode)
            if playChimeOnFinish {
                let customURL = prefs.useCustomSound
                    ? AudioDocumentHelper.customSoundURL(forFileName: prefs.customSoundFileName)
                    : nil
                ChimePlayer.shared.playCompletionChime(
                    soundEnabled: prefs.soundEnabled,
                    sound: prefs.selectedChime,
                    volumePercent: prefs.soundVolume,
                    customFileURL: customURL
                )
            }
        }
    }

    private func advanceMode(countAsCompleted: Bool) {
        if mode == .focus {
            if countAsCompleted {
                prefs.completedFocusToday += 1
                completedFocusInCycle = (completedFocusInCycle + 1) % 4
            }
            mode = (countAsCompleted && completedFocusInCycle == 0) ? .longBreak : .shortBreak
        } else {
            mode = .focus
        }
        totalMs = preset.durationMillis(for: mode)
        remainingMs = totalMs
    }

    private func scheduleNotification(remainingSeconds: TimeInterval, finishedMode: PomodoroMode) {
        let soundFileName: String?
        if playChimeOnFinish {
            let customWavURL = prefs.useCustomSound ? AudioDocumentHelper.customNotificationWavURL() : nil
            soundFileName = ChimePlayer.shared.prepareNotificationSoundFile(
                soundEnabled: prefs.soundEnabled,
                sound: prefs.selectedChime,
                volumePercent: prefs.soundVolume,
                customConvertedWavURL: customWavURL
            )
        } else {
            soundFileName = prefs.soundEnabled ? ChimePlayer.notificationSoundFileName : nil
        }

        notifications.scheduleCompletion(
            after: remainingSeconds,
            finishedMode: finishedMode,
            soundFileName: soundFileName
        )
    }

    private func startTickLoop() {
        stopTickLoop()
        let timer = Timer(timeInterval: 0.1, repeats: true) { [weak self] _ in
            Task { @MainActor [weak self] in
                self?.tick()
            }
        }
        RunLoop.main.add(timer, forMode: .common)
        tickTimer = timer
    }

    private func stopTickLoop() {
        tickTimer?.invalidate()
        tickTimer = nil
    }

    private func publishState() {
        state = TimerState(
            mode: mode,
            totalMs: totalMs,
            remainingMs: remainingMs,
            isRunning: isRunning,
            completedFocusInCycle: completedFocusInCycle
        )
    }

    private func persistRunningSnapshot(endDate: Date) {
        prefs.runningModeKey = mode.rawValue
        prefs.runningEndTimestamp = endDate.timeIntervalSince1970
        prefs.pausedRemainingMs = nil
    }

    private func persistPausedSnapshot() {
        prefs.runningModeKey = mode.rawValue
        prefs.runningEndTimestamp = nil
        prefs.pausedRemainingMs = remainingMs
    }

    private func restoreSnapshotIfAvailable() {
        if let endTs = prefs.runningEndTimestamp,
           let savedModeKey = prefs.runningModeKey {
            let savedMode = PomodoroMode.fromKey(savedModeKey)
            mode = savedMode
            totalMs = preset.durationMillis(for: savedMode)
            let savedEnd = Date(timeIntervalSince1970: endTs)
            let leftMs = Int64(savedEnd.timeIntervalSince(nowProvider()) * 1000.0)
            if leftMs > 0 {
                remainingMs = min(leftMs, totalMs)
                isRunning = true
                endDate = savedEnd
                startTickLoop()
                publishState()
            } else {
                completeTimer(playedInBackground: true)
            }
            return
        }

        if let pausedMs = prefs.pausedRemainingMs,
           let savedModeKey = prefs.runningModeKey {
            let savedMode = PomodoroMode.fromKey(savedModeKey)
            mode = savedMode
            totalMs = preset.durationMillis(for: savedMode)
            remainingMs = min(max(pausedMs, 0), totalMs)
            isRunning = false
            publishState()
        }
    }
}
