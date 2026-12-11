package studio.gooofy.arclight.core.player

data class DeviceCapabilities(
    val containers: Set<String>,
    val videoCodecs: Set<String>,
    val audioCodecs: Set<String>,
    val dolbyVisionProfiles: Set<Int>,
    val convertsProfileSeven: Boolean,
)
