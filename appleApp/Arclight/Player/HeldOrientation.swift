import CoreMotion
import UIKit

@MainActor
final class HeldOrientation {
    private static let sampleInterval = 0.2
    private static let flatTilt = 0.35

    private let motion = CMMotionManager()

    func start() {
        guard motion.isAccelerometerAvailable else { return }
        motion.accelerometerUpdateInterval = Self.sampleInterval
        motion.startAccelerometerUpdates()
    }

    func stop() {
        motion.stopAccelerometerUpdates()
    }

    var current: UIInterfaceOrientationMask? {
        guard let gravity = motion.accelerometerData?.acceleration,
              hypot(gravity.x, gravity.y) > Self.flatTilt
        else { return nil }
        if abs(gravity.x) > abs(gravity.y) { return gravity.x < 0 ? .landscapeRight : .landscapeLeft }
        return PlayerOrientation.portrait
    }
}
