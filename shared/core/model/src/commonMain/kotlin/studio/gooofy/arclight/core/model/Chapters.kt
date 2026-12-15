package studio.gooofy.arclight.core.model

data class Chapter(
    val name: String?,
    val startSeconds: Double,
    val imageUrl: String?,
)

enum class MarkerKind { Intro, Credits }

data class MediaMarker(
    val kind: MarkerKind,
    val startSeconds: Double,
    val endSeconds: Double?,
)
