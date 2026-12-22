package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.VideoDecoderLimit

data class PlaybackTestGroup(val title: String, val formats: List<TestedFormat>)

data class TestedFormat(val name: String, val isDirect: Boolean, val detail: String? = null) {
    val result: String get() = if (isDirect) "Direct" else "Converted"
}

object PlaybackTestCopy {
    const val NOTE = "Direct formats play from the original file. The server converts the others so they still play."
}

fun playbackTest(capabilities: DeviceCapabilities): List<PlaybackTestGroup> = listOf(
    PlaybackTestGroup("Video", VIDEO_NAMES.map { (codec, name) -> videoFormat(codec, name, capabilities) }),
    PlaybackTestGroup("Dolby Vision", DOLBY_VISION_PROFILES.map { dolbyVisionFormat(it, capabilities) }),
    PlaybackTestGroup("Sound", AUDIO_NAMES.map { (codec, name) -> TestedFormat(name, codec in capabilities.audioCodecs) }),
    PlaybackTestGroup("Files", CONTAINER_NAMES.map { (container, name) -> TestedFormat(name, container in capabilities.containers) }),
)

private fun videoFormat(codec: String, name: String, capabilities: DeviceCapabilities) =
    TestedFormat(name, codec in capabilities.videoCodecs, capabilities.videoLimits[codec]?.label)

private fun dolbyVisionFormat(profile: Int, capabilities: DeviceCapabilities): TestedFormat {
    val name = "Profile $profile"
    return when {
        !capabilities.decodesTenBitHevc -> TestedFormat(name, isDirect = false)
        profile in capabilities.dolbyVisionProfiles -> TestedFormat(name, isDirect = true)
        profile == CONVERTIBLE_PROFILE && capabilities.convertsProfileSeven -> TestedFormat(name, isDirect = true, "Changed to profile 8.1 on this device")
        profile == PROFILE_WITHOUT_HDR10 -> TestedFormat(name, isDirect = false)
        else -> TestedFormat(name, isDirect = true, "Plays in HDR")
    }
}

private val DeviceCapabilities.decodesTenBitHevc: Boolean
    get() = HEVC in videoCodecs && videoLimits[HEVC]?.decodesTenBit != false

private val VideoDecoderLimit.label: String
    get() {
        val size = SIZE_NAMES.firstOrNull { (width, _) -> maxWidth >= width }?.second ?: "${maxHeight}p"
        return if (decodesTenBit) "Up to $size, 10-bit" else "Up to $size"
    }

private const val HEVC = "hevc"
private const val PROFILE_WITHOUT_HDR10 = 5
private const val CONVERTIBLE_PROFILE = 7
private val DOLBY_VISION_PROFILES = listOf(5, 7, 8)
private val SIZE_NAMES = listOf(7680 to "8K", 3840 to "4K")
private val VIDEO_NAMES = listOf(HEVC to "HEVC (H.265)", "h264" to "H.264", "av1" to "AV1", "vp9" to "VP9")
private val AUDIO_NAMES = listOf(
    "eac3" to "Dolby Digital Plus",
    "ac3" to "Dolby Digital",
    "truehd" to "Dolby TrueHD",
    "dts" to "DTS",
    "aac" to "AAC",
    "flac" to "FLAC",
    "alac" to "Apple Lossless",
    "opus" to "Opus",
    "vorbis" to "Vorbis",
    "mp3" to "MP3",
    "pcm_s24le" to "PCM",
)
private val CONTAINER_NAMES = listOf("mkv" to "MKV", "mp4" to "MP4", "mov" to "MOV", "webm" to "WebM", "ts" to "TS", "avi" to "AVI")
