import SwiftUI

@main
struct DoMateIsApp: App {
    init() {
        // Ensure UNUserNotificationCenter delegate is registered early so foreground banners work.
        _ = UserNotificationScheduler.shared
    }

    var body: some Scene {
        WindowGroup {
            MainView()
        }
    }
}
