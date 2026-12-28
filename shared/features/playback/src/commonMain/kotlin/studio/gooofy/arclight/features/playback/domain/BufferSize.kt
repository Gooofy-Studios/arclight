package studio.gooofy.arclight.features.playback.domain

data class BufferSize(val minutes: Int?) {
    val seconds: Int? get() = minutes?.let { it * SECONDS_PER_MINUTE }

    fun allowedWhen(isAway: Boolean): BufferSize = if (isAway && this == WholeVideo) Default else this

    companion object {
        val Default = BufferSize(2)
        val WholeVideo = BufferSize(null)
        val options: List<BufferSize> = listOf(1, 2, 5, 10).map(::BufferSize) + WholeVideo

        private const val SECONDS_PER_MINUTE = 60
    }
}
