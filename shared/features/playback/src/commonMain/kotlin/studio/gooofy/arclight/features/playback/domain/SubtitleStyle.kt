package studio.gooofy.arclight.features.playback.domain

data class SubtitleStyle(
    val size: SubtitleSize = SubtitleSize.Medium,
    val color: SubtitleColor = SubtitleColor.White,
    val background: SubtitleBackground = SubtitleBackground.Box,
    val position: SubtitlePosition = SubtitlePosition.Bottom,
)

enum class SubtitleSize(val scale: Float) {
    Small(0.8f),
    Medium(1f),
    Large(1.25f),
    ExtraLarge(1.5f),
}

enum class SubtitleColor(val rgb: Int) {
    White(0xFFFFFF),
    Yellow(0xFFE14D),
    Cyan(0x6FE3F0),
    Green(0x8EE07A),
}

enum class SubtitleBackground { None, Outline, Box }

enum class SubtitlePosition(val lift: Float) {
    Bottom(0f),
    Raised(0.06f),
    Higher(0.12f),
    Highest(0.18f),
}
