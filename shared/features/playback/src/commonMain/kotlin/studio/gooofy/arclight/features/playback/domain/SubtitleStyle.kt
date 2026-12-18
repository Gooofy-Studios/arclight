package studio.gooofy.arclight.features.playback.domain

data class SubtitleStyle(
    val size: SubtitleSize = SubtitleSize.Medium,
    val color: SubtitleColor = SubtitleColor.White,
    val background: SubtitleBackground = SubtitleBackground.None,
    val boxOpacity: SubtitleOpacity = SubtitleOpacity.Default,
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
    Yellow(0xFFFF00),
    Cyan(0x00FFFF),
    Green(0x00FF00),
}

enum class SubtitleBackground { None, Outline, Box }

data class SubtitleOpacity(val percent: Int) {
    val alpha: Float get() = percent / PERCENT

    companion object {
        val options: List<SubtitleOpacity> = listOf(20, 40, 60, 80, 100).map(::SubtitleOpacity)
        val Default = SubtitleOpacity(60)

        private const val PERCENT = 100f
    }
}

enum class SubtitlePosition(val lift: Float) {
    Bottom(0f),
    Raised(0.06f),
    Higher(0.12f),
    Highest(0.18f),
}
