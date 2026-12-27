import CoreMotion
import Foundation

/// Pure, unit-testable state machine matching Android's `RotationGestureController` thresholds:
/// 1. Face-down flat & still -> auto-start focus; lifted face-up/upright -> pause.
/// 2. Wrist tilt left/right and return within 80..650ms -> switch mode.
/// 3. Upside-down (180°) flip from upright -> toggle start/pause.
struct GestureStateMachine: Sendable {
    enum Event: Equatable, Sendable {
        case nextMode
        case previousMode
        case toggleStartPause
        case faceDownStart
        case faceUpPause
    }

    enum Posture: Equatable, Sendable {
        case unknown
        case upright
        case upsideDown
        case faceDown
        case faceUp
    }

    static let stabilityMs: Int64 = 280
    static let cooldownMs: Int64 = 850
    static let flickRadPerSec: Double = 2.6
    static let stillRadPerSec: Double = 0.35

    private(set) var initialized = false
    private(set) var gx: Double = 0
    private(set) var gy: Double = 0
    private(set) var gz: Double = 0
    private(set) var angularSpeed: Double = 0

    private(set) var confirmedPosture: Posture = .unknown
    private(set) var candidatePosture: Posture = .unknown
    private(set) var candidateSinceMs: Int64 = 0
    private(set) var lastTriggerMs: Int64 = -cooldownMs

    private(set) var pendingTiltDir: Int = 0
    private(set) var pendingTiltTimeMs: Int64 = 0

    mutating func reset() {
        initialized = false
        gx = 0
        gy = 0
        gz = 0
        angularSpeed = 0
        confirmedPosture = .unknown
        candidatePosture = .unknown
        candidateSinceMs = 0
        lastTriggerMs = -Self.cooldownMs
        pendingTiltDir = 0
        pendingTiltTimeMs = 0
    }

    /// Processes a rotation rate sample (`rad/s`).
    mutating func processGyro(wx: Double, wy: Double, wz: Double, timestampMs: Int64) -> Event? {
        angularSpeed = (wx * wx + wy * wy + wz * wz).squareRoot()

        if timestampMs - lastTriggerMs < Self.cooldownMs {
            return nil
        }

        if confirmedPosture == .faceDown {
            return nil
        }

        if abs(wy) > Self.flickRadPerSec && abs(wy) > abs(wx) * 1.4 {
            let dir = wy > 0 ? 1 : -1
            if pendingTiltDir == 0 {
                pendingTiltDir = dir
                pendingTiltTimeMs = timestampMs
            } else if pendingTiltDir == -dir {
                let dt = timestampMs - pendingTiltTimeMs
                if dt >= 80 && dt <= 650 {
                    let triggeredDir = pendingTiltDir
                    pendingTiltDir = 0
                    lastTriggerMs = timestampMs
                    return triggeredDir > 0 ? .nextMode : .previousMode
                }
            }
        } else if pendingTiltDir != 0 && (timestampMs - pendingTiltTimeMs) > 650 {
            pendingTiltDir = 0
        }

        return nil
    }

    /// Processes a gravity sample expressed in Android-compatible `m/s²` (`-9.81 * CMGravity`).
    mutating func processGravity(x: Double, y: Double, z: Double, timestampMs: Int64) -> Event? {
        if !initialized {
            gx = x
            gy = y
            gz = z
            initialized = true
        } else {
            let alpha = 0.55
            gx += alpha * (x - gx)
            gy += alpha * (y - gy)
            gz += alpha * (z - gz)
        }

        let detected = Self.classifyPosture(x: gx, y: gy, z: gz)
        if detected == .unknown {
            return nil
        }

        if detected == .faceDown && angularSpeed > Self.stillRadPerSec {
            candidateSinceMs = timestampMs
            return nil
        }

        if detected != candidatePosture {
            candidatePosture = detected
            candidateSinceMs = timestampMs
            return nil
        }

        if timestampMs - candidateSinceMs < Self.stabilityMs {
            return nil
        }

        if confirmedPosture == .unknown {
            confirmedPosture = detected
            return nil
        }

        if detected == confirmedPosture {
            return nil
        }

        let previous = confirmedPosture
        confirmedPosture = detected

        if timestampMs - lastTriggerMs < Self.cooldownMs {
            return nil
        }

        switch detected {
        case .faceDown:
            lastTriggerMs = timestampMs
            return .faceDownStart
        case .faceUp, .upright:
            if previous == .faceDown {
                lastTriggerMs = timestampMs
                return .faceUpPause
            }
        case .upsideDown:
            if previous == .upright {
                lastTriggerMs = timestampMs
                return .toggleStartPause
            }
        case .unknown:
            break
        }

        return nil
    }

    static func classifyPosture(x: Double, y: Double, z: Double) -> Posture {
        if z < -8.6 && abs(x) < 2.8 && abs(y) < 2.8 {
            return .faceDown
        } else if z > 7.5 && abs(x) < 4.5 && abs(y) < 4.5 {
            return .faceUp
        } else if y < -7.2 && abs(x) < 4.0 && abs(z) < 5.0 {
            return .upsideDown
        } else if y > 5.8 && abs(x) < 5.0 {
            return .upright
        } else {
            return .unknown
        }
    }
}

/// CoreMotion wrapper executing `GestureStateMachine` in real time in device memory (never recorded).
final class RotationGestureController {
    var onEvent: ((GestureStateMachine.Event) -> Void)?

    private let motionManager = CMMotionManager()
    private let queue: OperationQueue = {
        let q = OperationQueue()
        q.name = "com.nsctn.domateis.motion"
        q.maxConcurrentOperationCount = 1
        return q
    }()
    private var stateMachine = GestureStateMachine()
    private var isListening = false

    func start() {
        guard !isListening, motionManager.isDeviceMotionAvailable else { return }
        motionManager.deviceMotionUpdateInterval = 1.0 / 30.0
        isListening = true

        queue.addOperation { [weak self] in
            self?.stateMachine.reset()
        }

        motionManager.startDeviceMotionUpdates(to: queue) { [weak self] motion, _ in
            guard let self, let motion else { return }
            let nowMs = Int64(ProcessInfo.processInfo.systemUptime * 1000.0)

            let gyroEvent = self.stateMachine.processGyro(
                wx: motion.rotationRate.x,
                wy: motion.rotationRate.y,
                wz: motion.rotationRate.z,
                timestampMs: nowMs
            )
            // Convert CoreMotion gravity (G) to Android Sensor.TYPE_GRAVITY sign & units (m/s²).
            let gravityEvent = self.stateMachine.processGravity(
                x: -motion.gravity.x * 9.81,
                y: -motion.gravity.y * 9.81,
                z: -motion.gravity.z * 9.81,
                timestampMs: nowMs
            )

            let events = [gyroEvent, gravityEvent].compactMap { $0 }
            if !events.isEmpty {
                DispatchQueue.main.async { [weak self] in
                    guard let self else { return }
                    for event in events {
                        self.onEvent?(event)
                    }
                }
            }
        }
    }

    func stop() {
        guard isListening else { return }
        motionManager.stopDeviceMotionUpdates()
        queue.cancelAllOperations()
        isListening = false
    }
}
