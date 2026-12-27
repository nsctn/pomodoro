import Foundation

/// Immutable snapshot of the active Pomodoro timer state.
struct TimerState: Equatable, Sendable {
    let mode: PomodoroMode
    let totalMs: Int64
    let remainingMs: Int64
    let isRunning: Bool
    let completedFocusInCycle: Int

    var progress: Double {
        guard totalMs > 0 else { return 0.0 }
        return min(max(Double(remainingMs) / Double(totalMs), 0.0), 1.0)
    }

    var formattedTime: String {
        let totalSeconds = max((remainingMs + 999) / 1000, 0)
        let minutes = totalSeconds / 60
        let seconds = totalSeconds % 60
        return String(format: "%02d:%02d", minutes, seconds)
    }

    var isResume: Bool {
        !isRunning && remainingMs < totalMs && remainingMs > 0
    }
}
