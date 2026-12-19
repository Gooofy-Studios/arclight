package studio.gooofy.arclight.features.playback.domain

data class SubtitleStyle(
    val size: SubtitleSize = SubtitleSize.Medium,
    val color: SubtitleColor = SubtitleColor.White,
    val background: SubtitleBackground = SubtitleBackground.None,
    val boxOpacity: SubtitleOpacity = SubtitleOpacity.Default,
    val position: SubtitlePosition = SubtitlePosition.Default,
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

data class SubtitlePosition(val percent: Int) {
    val lift: Float get() = percent / PERCENT
    val imageLift: Float get() = maxOf(lift, 0f)

    fun bottomInset(screenWidth: Double, screenHeight: Double, safeBottom: Double): Double {
        val scopeLine = (screenHeight - FrameGuide.Scope.fittedIn(screenWidth, screenHeight).height) / 2
        val fromScreenBottom = scopeLine + ABOVE_SCOPE_LINE + screenHeight * lift
        return maxOf(MIN_BOTTOM_INSET, fromScreenBottom - safeBottom)
    }

    companion object {
        val options: List<SubtitlePosition> = (-15..15 step 5).map(::SubtitlePosition)
        val Default = SubtitlePosition(0)

        private const val PERCENT = 100f
        private const val ABOVE_SCOPE_LINE = 12.0
        private const val MIN_BOTTOM_INSET = 24.0
    }
}
