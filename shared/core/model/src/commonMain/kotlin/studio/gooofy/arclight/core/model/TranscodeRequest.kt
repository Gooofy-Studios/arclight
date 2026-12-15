package studio.gooofy.arclight.core.model

data class TranscodeRequest(
    val playSessionId: String,
    val conversion: Conversion,
    val audioStreamIndex: Int?,
    val burnedSubtitleIndex: Int? = null,
)

data class Conversion(
    val maxBitrate: Long?,
    val maxHeight: Int?,
    val copiedVideoCodec: String? = null,
    val copiedAudioCodec: String? = null,
    val audioChannels: Int = STEREO,
) {
    val copiesVideo: Boolean get() = copiedVideoCodec != null

    val copiesAudio: Boolean get() = copiedAudioCodec != null

    companion object {
        const val VIDEO_CODEC = "h264"
        const val AUDIO_CODEC = "aac"
        const val STEREO = 2
        const val SURROUND = 6
    }
}
