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
}
