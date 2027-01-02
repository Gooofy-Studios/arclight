import Shared
import VideoToolbox

extension DeviceCapabilities {
    static var current: DeviceCapabilities {
        let dolbyVision = VTIsHardwareDecodeSupported(kCMVideoCodecType_DolbyVisionHEVC)
        return DeviceCapabilities(
            containers: ["mkv", "mp4", "mov", "m4v", "webm", "ts", "m2ts", "mpegts", "avi"],
            videoCodecs: ["hevc", "h264"],
            videoLimits: [:],
            audioCodecs: [
                "eac3", "ac3", "aac", "opus", "dts", "truehd", "flac", "mp3", "vorbis",
                "pcm_s16le", "pcm_s16be", "pcm_s24le", "pcm_s32le", "pcm_f32le",
            ],
            dolbyVisionProfiles: dolbyVision ? [5, 8] : [],
            convertsProfileSeven: dolbyVision,
            streamCopyVideoCodecs: ["h264", "hevc"],
            passthroughAudioCodecs: []
        )
    }
}
