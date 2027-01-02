package studio.gooofy.arclight.android.player

import android.content.Context
import android.hardware.display.DisplayManager
import android.media.MediaCodecInfo
import android.media.MediaCodecInfo.CodecProfileLevel
import android.media.MediaCodecList
import android.os.Build
import android.view.Display
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.decoder.ffmpeg.FfmpegLibrary
import studio.gooofy.arclight.core.player.DeviceCapabilities
import studio.gooofy.arclight.core.player.VideoDecoderLimit

@Composable
fun rememberDeviceCapabilities(passesSoundThrough: Boolean = false): DeviceCapabilities {
    val context = LocalContext.current
    return remember(passesSoundThrough) {
        detectDeviceCapabilities(context).copy(passthroughAudioCodecs = if (passesSoundThrough) passthroughCodecs(context) else emptySet())
    }
}

private val containers = setOf("mkv", "mp4", "m4v", "mov", "webm", "ts", "avi")

private val videoMimes = mapOf(
    "hevc" to MimeTypes.VIDEO_H265,
    "h264" to MimeTypes.VIDEO_H264,
    "av1" to MimeTypes.VIDEO_AV1,
    "vp9" to MimeTypes.VIDEO_VP9,
)

private val audioMimes = mapOf(
    "aac" to MimeTypes.AUDIO_AAC,
    "ac3" to MimeTypes.AUDIO_AC3,
    "eac3" to MimeTypes.AUDIO_E_AC3,
    "dts" to MimeTypes.AUDIO_DTS,
    "truehd" to MimeTypes.AUDIO_TRUEHD,
    "mp3" to MimeTypes.AUDIO_MPEG,
    "opus" to MimeTypes.AUDIO_OPUS,
    "flac" to MimeTypes.AUDIO_FLAC,
    "vorbis" to MimeTypes.AUDIO_VORBIS,
    "alac" to MimeTypes.AUDIO_ALAC,
)

private val passthroughEncodings = mapOf(
    "ac3" to C.ENCODING_AC3,
    "eac3" to C.ENCODING_E_AC3,
    "dts" to C.ENCODING_DTS,
    "truehd" to C.ENCODING_DOLBY_TRUEHD,
)

private val tenBitProfiles = mapOf(
    MimeTypes.VIDEO_H265 to CodecProfileLevel.HEVCProfileMain10,
    MimeTypes.VIDEO_H264 to CodecProfileLevel.AVCProfileHigh10,
    MimeTypes.VIDEO_AV1 to CodecProfileLevel.AV1ProfileMain10,
    MimeTypes.VIDEO_VP9 to CodecProfileLevel.VP9Profile2,
)

private val standardSizes = listOf(7680 to 4320, 3840 to 2160, 2560 to 1440, 1920 to 1080, 1280 to 720)

private val streamCopyVideoCodecs = setOf("h264", "hevc")

private val pcmCodecs = setOf("pcm_s16le", "pcm_s16be", "pcm_s24le", "pcm_s32le", "pcm_f32le")

private val dolbyVisionProfiles = mapOf(
    CodecProfileLevel.DolbyVisionProfileDvheStn to 5,
    CodecProfileLevel.DolbyVisionProfileDvheDtb to 7,
    CodecProfileLevel.DolbyVisionProfileDvheSt to 8,
)

private fun detectDeviceCapabilities(context: Context): DeviceCapabilities {
    val decoders = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filterNot { it.isEncoder }
    val decoderMimes = decoders.flatMap { it.supportedTypes.asList() }.toSet()
    val videoLimits = videoMimes.mapNotNull { (codec, mime) -> videoLimit(decoders, mime)?.let { codec to it } }.toMap()
    return DeviceCapabilities(
        containers = containers,
        videoCodecs = videoLimits.keys,
        videoLimits = videoLimits,
        audioCodecs = audioMimes.filterValues { it in decoderMimes || FfmpegLibrary.supportsFormat(it) }.keys + pcmCodecs,
        dolbyVisionProfiles = if (displaySupportsDolbyVision(context)) dolbyVisionDecoderProfiles(decoders) else emptySet(),
        convertsProfileSeven = false,
        streamCopyVideoCodecs = videoLimits.keys intersect streamCopyVideoCodecs,
    )
}

private fun videoLimit(decoders: List<MediaCodecInfo>, mime: String): VideoDecoderLimit? {
    val capabilities = decoders.filter { mime in it.supportedTypes }.map { it.getCapabilitiesForType(mime) }
    val (width, height) = standardSizes.firstOrNull { (width, height) ->
        capabilities.any { it.videoCapabilities?.isSizeSupported(width, height) == true }
    } ?: return null
    val decodesTenBit = capabilities.any { codec -> codec.profileLevels.any { it.profile == tenBitProfiles[mime] } }
    return VideoDecoderLimit(width, height, decodesTenBit)
}

private fun dolbyVisionDecoderProfiles(decoders: List<MediaCodecInfo>): Set<Int> = decoders
    .filter { MimeTypes.VIDEO_DOLBY_VISION in it.supportedTypes }
    .flatMap { it.getCapabilitiesForType(MimeTypes.VIDEO_DOLBY_VISION).profileLevels.asList() }
    .mapNotNull { dolbyVisionProfiles[it.profile] }
    .toSet()

private fun passthroughCodecs(context: Context): Set<String> {
    val output = soundOutput(context)
    return passthroughEncodings.filterValues(output::supportsEncoding).keys
}

private fun displaySupportsDolbyVision(context: Context): Boolean {
    val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    return Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION in display.supportedHdrTypes
}

internal val Display.supportedHdrTypes: IntArray
    @Suppress("DEPRECATION")
    get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) mode.supportedHdrTypes else hdrCapabilities?.supportedHdrTypes ?: IntArray(0)
