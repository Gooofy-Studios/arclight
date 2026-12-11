package studio.gooofy.arclight.android.player

import android.media.MediaCodecList
import android.media.MediaFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import studio.gooofy.arclight.core.player.DeviceCapabilities

@Composable
fun rememberDeviceCapabilities(): DeviceCapabilities = remember { detectDeviceCapabilities() }

private val videoMimes = mapOf(
    "hevc" to MediaFormat.MIMETYPE_VIDEO_HEVC,
    "h264" to MediaFormat.MIMETYPE_VIDEO_AVC,
    "av1" to MediaFormat.MIMETYPE_VIDEO_AV1,
    "vp9" to MediaFormat.MIMETYPE_VIDEO_VP9,
)

private val audioMimes = mapOf(
    "aac" to MediaFormat.MIMETYPE_AUDIO_AAC,
    "ac3" to MediaFormat.MIMETYPE_AUDIO_AC3,
    "eac3" to MediaFormat.MIMETYPE_AUDIO_EAC3,
    "mp3" to MediaFormat.MIMETYPE_AUDIO_MPEG,
    "opus" to MediaFormat.MIMETYPE_AUDIO_OPUS,
    "flac" to MediaFormat.MIMETYPE_AUDIO_FLAC,
    "vorbis" to MediaFormat.MIMETYPE_AUDIO_VORBIS,
)

private fun detectDeviceCapabilities(): DeviceCapabilities {
    val decoderMimes = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
        .filterNot { it.isEncoder }
        .flatMap { it.supportedTypes.asList() }
        .toSet()
    val hasDolbyVision = MediaFormat.MIMETYPE_VIDEO_DOLBY_VISION in decoderMimes
    return DeviceCapabilities(
        containers = setOf("mkv", "mp4", "mov", "webm", "ts"),
        videoCodecs = videoMimes.filterValues { it in decoderMimes }.keys,
        audioCodecs = audioMimes.filterValues { it in decoderMimes }.keys,
        dolbyVisionProfiles = if (hasDolbyVision) setOf(5, 8) else emptySet(),
        convertsProfileSeven = false,
    )
}
