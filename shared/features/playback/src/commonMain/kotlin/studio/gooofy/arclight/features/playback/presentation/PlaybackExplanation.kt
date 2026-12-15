package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.TranscodeRequest
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.features.playback.domain.blocksDirectPlay

data class PlaybackExplanation(val headline: String, val reasons: List<String>) {
    val text: String get() = (listOf(headline) + reasons).joinToString("\n")
}

fun playbackExplanation(plan: PlaybackPlan, stream: PlaybackStream? = null): PlaybackExplanation {
    val quality = stream?.quality ?: plan.qualities.first()
    return if (quality.isOriginal) {
        PlaybackExplanation(plan.directHeadline, plan.reasons.map { it.label })
    } else {
        PlaybackExplanation("Converted by the server", conversionReasons(plan, quality, stream?.burnedSubtitleIndex))
    }
}

private fun conversionReasons(plan: PlaybackPlan, quality: QualityOption, burnedSubtitleIndex: Int?): List<String> {
    val blocking = plan.reasons.filter { it.blocksDirectPlay }.map { it.label }
    val choice = "You chose ${quality.label} instead of the original file.".takeIf { plan.method == PlaybackMethod.DirectPlay }
    val burnedSubtitle = plan.subtitleTrack(burnedSubtitleIndex)?.let { "The ${it.label} subtitles are burned into the video." }
    return blocking + listOfNotNull(choice, conversionTarget(quality), burnedSubtitle)
}

private fun conversionTarget(quality: QualityOption): String {
    val video = codecLabel(TranscodeRequest.VIDEO_CODEC) + (quality.maxHeight?.let { " at up to ${it}p" } ?: "")
    return "The server converts the video to $video and the audio to ${channelsLabel(TranscodeRequest.AUDIO_CHANNELS)} ${codecLabel(TranscodeRequest.AUDIO_CODEC)}."
}

private val PlaybackPlan.directHeadline: String
    get() = when (videoPath) {
        VideoPath.DolbyVisionPassthrough -> "Plays directly in Dolby Vision"
        VideoPath.DolbyVisionConverted -> "Plays directly in Dolby Vision, converted on this device"
        VideoPath.BaseLayer -> "Plays directly in HDR10"
        VideoPath.Plain -> "Plays directly"
    }

private val PlanReason.label: String
    get() = when (this) {
        is PlanReason.ContainerUnsupported -> "This device can't open ${container.uppercase()} files."
        is PlanReason.VideoCodecUnsupported -> "This device can't decode ${codec.uppercase()} video."
        is PlanReason.VideoExceedsDecoder -> "The video is too large for this device's ${codec.uppercase()} decoder."
        is PlanReason.AudioCodecUnsupported -> "This device can't play ${codec.uppercase()} audio."
        is PlanReason.DolbyVisionProfileUnsupported -> "This device doesn't support Dolby Vision profile $profile."
        is PlanReason.DolbyVisionConverted -> "Dolby Vision profile $fromProfile is converted to profile 8.1 while it plays."
        is PlanReason.Hdr10Preferred -> "HDR10 is chosen over converting Dolby Vision profile $fromProfile."
    }

private fun codecLabel(codec: String): String = CODEC_LABELS[codec] ?: codec.uppercase()

private fun channelsLabel(channels: Int): String = if (channels == 2) "stereo" else "$channels-channel"

private val CODEC_LABELS = mapOf("h264" to "H.264", "aac" to "AAC")
