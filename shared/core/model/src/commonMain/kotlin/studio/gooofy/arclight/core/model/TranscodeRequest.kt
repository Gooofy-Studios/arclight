package studio.gooofy.arclight.core.model

data class TranscodeRequest(
    val playSessionId: String,
    val maxBitrate: Long,
    val maxHeight: Int?,
    val audioStreamIndex: Int?,
    val burnedSubtitleIndex: Int? = null,
)
