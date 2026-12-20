import Foundation

final class VolumeBoost: @unchecked Sendable {
    private static let kneeLevel: Float = 0.8

    private let lock = NSLock()
    private var storedGain: Float = 1
    private var storedIsOn = false

    var gain: Float { lock.withLock { storedGain } }
    var isOn: Bool { lock.withLock { storedIsOn } }

    func set(gain: Double?) {
        lock.withLock {
            storedIsOn = gain != nil
            storedGain = Float(gain ?? 1)
        }
    }

    static func limited(_ sample: Float, gain: Float) -> Float {
        let boosted = sample * gain
        let size = abs(boosted)
        guard size > kneeLevel else { return boosted }
        let headroom = 1 - kneeLevel
        let softened = kneeLevel + headroom * tanh((size - kneeLevel) / headroom)
        return boosted < 0 ? -softened : softened
    }
}
