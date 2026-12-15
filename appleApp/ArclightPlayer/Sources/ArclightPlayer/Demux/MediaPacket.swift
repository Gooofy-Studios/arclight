import CoreMedia
import Foundation

struct MediaPacket {
    enum Kind { case video, audio, subtitle }

    let kind: Kind
    let data: Data
    let pts: CMTime
    let dts: CMTime
    let duration: CMTime
    let isKeyframe: Bool

    func shifted(by offset: CMTime) -> MediaPacket {
        guard offset != .zero else { return self }
        return MediaPacket(kind: kind, data: data, pts: pts + offset, dts: dts + offset, duration: duration, isKeyframe: isKeyframe)
    }
}
