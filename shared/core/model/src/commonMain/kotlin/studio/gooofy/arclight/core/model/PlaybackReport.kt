package studio.gooofy.arclight.core.model

enum class PlaybackEvent { Started, Progress, Stopped }

data class PlaybackReport(
    val event: PlaybackEvent,
    val sessionId: String,
    val itemId: ItemId,
    val versionId: VersionId,
    val positionSeconds: Double,
    val isPaused: Boolean,
    val isTranscoded: Boolean,
    val durationSeconds: Double? = null,
)
