package studio.gooofy.arclight.core.player

data class DeviceCapabilities(
    val containers: Set<String>,
    val videoCodecs: Set<String>,
    val videoLimits: Map<String, VideoDecoderLimit>,
    val audioCodecs: Set<String>,
    val dolbyVisionProfiles: Set<Int>,
    val convertsProfileSeven: Boolean,
    val streamCopyVideoCodecs: Set<String>,
    val passthroughAudioCodecs: Set<String> = emptySet(),
)

data class VideoDecoderLimit(
    val maxWidth: Int,
    val maxHeight: Int,
    val decodesTenBit: Boolean,
)
