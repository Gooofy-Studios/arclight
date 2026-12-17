package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.player.PlanReason
import studio.gooofy.arclight.core.player.PlaybackMethod
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.PlaybackStream
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.VideoPath
import studio.gooofy.arclight.features.playback.domain.blocksDirectPlay
import studio.gooofy.arclight.features.playback.domain.conversion

data class PlaybackExplanation(val headline: String, val reasons: List<String>) {
    val text: String get() = (listOf(headline) + reasons).joinToString("\n")
}

fun playbackExplanation(plan: PlaybackPlan, stream: PlaybackStream? = null): PlaybackExplanation {
    val quality = stream?.quality ?: plan.qualities.first()
    if (quality.isOriginal) return PlaybackExplanation(plan.directHeadline, plan.reasons.map { it.label })
    val audioStreamIndex = stream?.audioStreamIndex ?: plan.audioStreamIndex
    val burnedSubtitleIndex = stream?.burnedSubtitleIndex
    val conversion = stream?.conversion ?: conversion(plan, quality, audioStreamIndex, burnedSubtitleIndex)
    val headline = if (conversion.copiesVideo) "Repackaged by the server" else "Converted by the server"
    return PlaybackExplanation(headline, conversionReasons(plan, quality, conversion, burnedSubtitleIndex))
}

private fun conversionReasons(plan: PlaybackPlan, quality: QualityOption, conversion: Conversion, burnedSubtitleIndex: Int?): List<String> {
    val blocking = plan.reasons.filter { it.blocksDirectPlay }.map { it.label }
    val choice = "You chose ${quality.label} instead of the original file.".takeIf { plan.method == PlaybackMethod.DirectPlay }
    val burnedSubtitle = plan.subtitleTrack(burnedSubtitleIndex)?.let { "The ${it.label} subtitles are burned into the video." }
    return blocking + listOfNotNull(choice, conversion.description, burnedSubtitle)
}

private val Conversion.description: String
    get() = when {
        copiesVideo && copiesAudio -> "The server repackages the file without converting it."
        copiesVideo -> "The server keeps the original video and converts the audio to $audioLabel."
        else -> "The server converts the video to $videoLabel and the audio to $audioLabel."
    }

private val Conversion.videoLabel: String
    get() = codecLabel(Conversion.VIDEO_CODEC) + (maxHeight?.let { " at up to ${it}p" } ?: "")

private val Conversion.audioLabel: String
    get() = "${channelsLabel(audioChannels)} ${codecLabel(Conversion.AUDIO_CODEC)}"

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

private fun channelsLabel(channels: Int): String = when (channels) {
    Conversion.STEREO -> "stereo"
    Conversion.SURROUND -> "5.1"
    else -> "$channels-channel"
}

private val CODEC_LABELS = mapOf("h264" to "H.264", "aac" to "AAC")
