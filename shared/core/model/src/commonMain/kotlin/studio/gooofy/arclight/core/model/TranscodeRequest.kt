package studio.gooofy.arclight.core.model

data class TranscodeRequest(
    val playSessionId: String,
    val maxBitrate: Long,
    val maxHeight: Int?,
    val audioStreamIndex: Int?,
    val burnedSubtitleIndex: Int? = null,
) {
    companion object {
        const val VIDEO_CODEC = "h264"
        const val AUDIO_CODEC = "aac"
        const val AUDIO_CHANNELS = 2
    }
}
