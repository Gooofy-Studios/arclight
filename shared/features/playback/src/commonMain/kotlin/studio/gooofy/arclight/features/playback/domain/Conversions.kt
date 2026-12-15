package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.Conversion
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.player.PlaybackPlan
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.core.player.StreamDelivery

fun conversion(plan: PlaybackPlan, quality: QualityOption, audioStreamIndex: Int?, burnedSubtitleIndex: Int?): Conversion {
    val audio = plan.version.audio.firstOrNull { it.index == audioStreamIndex }
    return when {
        quality.delivery != StreamDelivery.Remux -> Conversion(quality.maxBitrate, quality.maxHeight)
        burnedSubtitleIndex != null -> Conversion(BURN_IN_BITRATE, maxHeight = null, audioChannels = audio.convertedChannels)
        else -> Conversion(
            maxBitrate = null,
            maxHeight = null,
            copiedVideoCodec = plan.version.video?.codec,
            copiedAudioCodec = audio?.codec?.takeIf { plan.canCopyAudio(audio) },
            audioChannels = audio.convertedChannels,
        )
    }
}

private fun PlaybackPlan.canCopyAudio(audio: MediaStream): Boolean =
    audio.codec in STREAM_COPY_AUDIO_CODECS && audioTracks.any { it.streamIndex == audio.index && it.isPlayable }

private val MediaStream?.convertedChannels: Int
    get() = if ((this?.channels ?: 0) > Conversion.STEREO) Conversion.SURROUND else Conversion.STEREO

private val STREAM_COPY_AUDIO_CODECS = setOf("aac", "ac3", "eac3", "mp3")

private const val BURN_IN_BITRATE = 20_000_000L
