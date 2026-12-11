import Shared
import VideoToolbox

extension DeviceCapabilities {
    static var current: DeviceCapabilities {
        let dolbyVision = VTIsHardwareDecodeSupported(kCMVideoCodecType_DolbyVisionHEVC)
        return DeviceCapabilities(
            containers: ["mkv", "mp4", "mov", "m4v"],
            videoCodecs: ["hevc", "h264"],
            audioCodecs: ["eac3", "ac3", "aac"],
            dolbyVisionProfiles: dolbyVision ? [5, 8] : [],
            convertsProfileSeven: dolbyVision
        )
    }
}
