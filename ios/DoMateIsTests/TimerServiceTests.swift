import XCTest
@testable import DoMateIs

private final class MockNotificationScheduler: NotificationScheduling {
    var scheduledCount = 0
    var canceledCount = 0
    var immediateCount = 0
    var lastScheduledMode: PomodoroMode?
    var lastSoundFileName: String?

    func requestAuthorization() {}

    func scheduleCompletion(after seconds: TimeInterval, finishedMode: PomodoroMode, soundFileName: String?) {
        scheduledCount += 1
        lastScheduledMode = finishedMode
        lastSoundFileName = soundFileName
    }

    func cancelPendingCompletion() {
        canceledCount += 1
    }

    func showImmediateCompletion(finishedMode: PomodoroMode) {
        immediateCount += 1
    }
}

@MainActor
final class TimerServiceTests: XCTestCase {
    private var suiteName: String!
    private var defaults: UserDefaults!
    private var prefs: PreferencesManager!
    private var mockNotifications: MockNotificationScheduler!
    private var fakeNow: Date!

    override func setUp() {
        super.setUp()
        suiteName = "com.nsctn.domateis.tests.\(UUID().uuidString)"
        defaults = UserDefaults(suiteName: suiteName)!
        prefs = PreferencesManager(defaults: defaults)
        mockNotifications = MockNotificationScheduler()
        fakeNow = Date(timeIntervalSince1970: 1_700_000_000)
    }

    override func tearDown() {
        defaults.removePersistentDomain(forName: suiteName)
        super.tearDown()
    }

    private func makeService() -> TimerService {
        TimerService(
            prefs: prefs,
            notifications: mockNotifications,
            nowProvider: { [unowned self] in self.fakeNow },
            playChimeOnFinish: false
        )
    }

    func testStartPauseResumeAndReset() {
        let service = makeService()
        XCTAssertEqual(service.state.mode, .focus)
        XCTAssertEqual(service.state.formattedTime, "25:00")
        XCTAssertFalse(service.state.isRunning)

        service.startTimer()
        XCTAssertTrue(service.state.isRunning)
        XCTAssertEqual(mockNotifications.scheduledCount, 1)
        XCTAssertEqual(mockNotifications.lastScheduledMode, .focus)

        fakeNow = fakeNow.addingTimeInterval(65)
        service.pauseTimer()
        XCTAssertFalse(service.state.isRunning)
        XCTAssertTrue(service.state.isResume)
        XCTAssertEqual(service.state.formattedTime, "23:55")
        XCTAssertEqual(mockNotifications.canceledCount, 1)

        service.resetTimer()
        XCTAssertFalse(service.state.isResume)
        XCTAssertEqual(service.state.formattedTime, "25:00")
    }

    func testCycleModeWrapsAround() {
        let service = makeService()
        XCTAssertEqual(service.cycleMode(step: 1), .shortBreak)
        XCTAssertEqual(service.cycleMode(step: 1), .longBreak)
        XCTAssertEqual(service.cycleMode(step: 1), .focus)
        XCTAssertEqual(service.cycleMode(step: -1), .longBreak)
    }

    func testFourCompletedFocusSessionsTriggerLongBreak() {
        let service = makeService()
        for cycle in 1...4 {
            XCTAssertEqual(service.state.mode, .focus)
            service.startTimer()
            fakeNow = fakeNow.addingTimeInterval(26 * 60)
            service.syncWithClock()
            if cycle < 4 {
                XCTAssertEqual(service.state.mode, .shortBreak)
                service.skipToNext()
            } else {
                XCTAssertEqual(service.state.mode, .longBreak)
            }
        }
        XCTAssertEqual(prefs.completedFocusToday, 4)
    }

    func testUpdatePresetResetsRemainingDuration() {
        let service = makeService()
        service.updatePreset(.deepWork)
        XCTAssertEqual(service.state.formattedTime, "50:00")
        XCTAssertEqual(prefs.durationPreset, .deepWork)

        service.selectMode(.shortBreak)
        XCTAssertEqual(service.state.formattedTime, "10:00")
    }
}
