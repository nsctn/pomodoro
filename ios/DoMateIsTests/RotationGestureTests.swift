import XCTest
@testable import DoMateIs

final class RotationGestureTests: XCTestCase {
    func testFaceDownAutoStartsAndFaceUpPauses() {
        var machine = GestureStateMachine()

        // Establish upright posture
        XCTAssertNil(machine.processGravity(x: 0, y: 9.8, z: 0, timestampMs: 0))
        XCTAssertNil(machine.processGravity(x: 0, y: 9.8, z: 0, timestampMs: 400))
        XCTAssertEqual(machine.confirmedPosture, .upright)

        // While moving fast, faceDown should not trigger yet
        XCTAssertNil(machine.processGyro(wx: 0, wy: 1.5, wz: 0, timestampMs: 500))
        XCTAssertNil(machine.processGravity(x: 0, y: 0, z: -9.8, timestampMs: 500))
        XCTAssertNil(machine.processGravity(x: 0, y: 0, z: -9.8, timestampMs: 900))

        // Become still and wait stabilityMs
        XCTAssertNil(machine.processGyro(wx: 0, wy: 0, wz: 0, timestampMs: 1000))
        XCTAssertNil(machine.processGravity(x: 0, y: 0, z: -9.8, timestampMs: 1000))
        XCTAssertEqual(machine.processGravity(x: 0, y: 0, z: -9.8, timestampMs: 1400), .faceDownStart)

        // Lift up after cooldown (multiple samples so low-pass filter converges to faceUp)
        XCTAssertNil(machine.processGravity(x: 0, y: 0, z: 9.8, timestampMs: 2400))
        XCTAssertNil(machine.processGravity(x: 0, y: 0, z: 9.8, timestampMs: 2440))
        XCTAssertNil(machine.processGravity(x: 0, y: 0, z: 9.8, timestampMs: 2480))
        XCTAssertNil(machine.processGravity(x: 0, y: 0, z: 9.8, timestampMs: 2520))
        XCTAssertEqual(machine.processGravity(x: 0, y: 0, z: 9.8, timestampMs: 2900), .faceUpPause)
    }

    func testUpsideDownFlipTogglesStartPause() {
        var machine = GestureStateMachine()
        XCTAssertNil(machine.processGravity(x: 0, y: 9.8, z: 0, timestampMs: 0))
        XCTAssertNil(machine.processGravity(x: 0, y: 9.8, z: 0, timestampMs: 400))

        XCTAssertNil(machine.processGravity(x: 0, y: -9.8, z: 0, timestampMs: 1000))
        XCTAssertNil(machine.processGravity(x: 0, y: -9.8, z: 0, timestampMs: 1040))
        XCTAssertNil(machine.processGravity(x: 0, y: -9.8, z: 0, timestampMs: 1080))
        XCTAssertNil(machine.processGravity(x: 0, y: -9.8, z: 0, timestampMs: 1120))
        XCTAssertEqual(machine.processGravity(x: 0, y: -9.8, z: 0, timestampMs: 1500), .toggleStartPause)
    }

    func testWristTiltRightAndLeftSwitchModes() {
        var machine = GestureStateMachine()
        XCTAssertNil(machine.processGyro(wx: 0, wy: 3.5, wz: 0, timestampMs: 100))
        XCTAssertEqual(machine.processGyro(wx: 0, wy: -3.5, wz: 0, timestampMs: 320), .nextMode)

        // Suppressed during cooldown
        XCTAssertNil(machine.processGyro(wx: 0, wy: -3.5, wz: 0, timestampMs: 500))
        XCTAssertNil(machine.processGyro(wx: 0, wy: 3.5, wz: 0, timestampMs: 700))

        // Works again after cooldown
        XCTAssertNil(machine.processGyro(wx: 0, wy: -3.5, wz: 0, timestampMs: 1300))
        XCTAssertEqual(machine.processGyro(wx: 0, wy: 3.5, wz: 0, timestampMs: 1500), .previousMode)
    }
}
