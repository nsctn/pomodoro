import Foundation
import UserNotifications

/// Lightweight test boundary for scheduling/canceling local completion notifications.
protocol NotificationScheduling: AnyObject {
    func requestAuthorization()
    func scheduleCompletion(after seconds: TimeInterval, finishedMode: PomodoroMode, soundFileName: String?)
    func cancelPendingCompletion()
    func showImmediateCompletion(finishedMode: PomodoroMode)
}

/// Concrete `UNUserNotificationCenter` implementation.
final class UserNotificationScheduler: NSObject, UNUserNotificationCenterDelegate, NotificationScheduling {
    static let shared = UserNotificationScheduler()

    private static let completionRequestId = "com.nsctn.domateis.timer_completed"
    private let center: UNUserNotificationCenter

    private override init() {
        self.center = UNUserNotificationCenter.current()
        super.init()
        self.center.delegate = self
    }

    func requestAuthorization() {
        center.requestAuthorization(options: [.alert, .sound, .badge]) { _, _ in }
    }

    func scheduleCompletion(after seconds: TimeInterval, finishedMode: PomodoroMode, soundFileName: String?) {
        cancelPendingCompletion()
        let interval = max(seconds, 1.0)

        let content = buildContent(for: finishedMode)
        if let soundFileName {
            content.sound = UNNotificationSound(named: UNNotificationSoundName(rawValue: soundFileName))
        } else {
            content.sound = nil
        }

        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: interval, repeats: false)
        let request = UNNotificationRequest(
            identifier: Self.completionRequestId,
            content: content,
            trigger: trigger
        )
        center.add(request) { _ in }
    }

    func cancelPendingCompletion() {
        center.removePendingNotificationRequests(withIdentifiers: [Self.completionRequestId])
    }

    func showImmediateCompletion(finishedMode: PomodoroMode) {
        let content = buildContent(for: finishedMode)
        // Foreground sound/haptics are played directly by `ChimePlayer` to avoid double-playing.
        content.sound = nil
        let request = UNNotificationRequest(
            identifier: Self.completionRequestId,
            content: content,
            trigger: nil
        )
        center.add(request) { _ in }
    }

    private func buildContent(for finishedMode: PomodoroMode) -> UNMutableNotificationContent {
        let content = UNMutableNotificationContent()
        content.title = NSLocalizedString("notif_done_title", comment: "")
        content.body = finishedMode == .focus
            ? NSLocalizedString("notif_done_focus", comment: "")
            : NSLocalizedString("notif_done_break", comment: "")
        content.interruptionLevel = .timeSensitive
        return content
    }

    // Show banner in foreground without playing a duplicate notification sound.
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list])
    }
}
