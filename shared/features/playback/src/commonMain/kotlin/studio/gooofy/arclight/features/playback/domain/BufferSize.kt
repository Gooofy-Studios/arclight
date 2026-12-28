package studio.gooofy.arclight.features.playback.domain

data class BufferSize(val megabytes: Int?) {
    val bytes: Long? get() = megabytes?.let { it * BYTES_PER_MEGABYTE }

    fun allowedWhen(isAway: Boolean): BufferSize = if (isAway && this == WholeVideo) Default else this

    companion object {
        val Default = BufferSize(1024)
        val WholeVideo = BufferSize(null)
        val options: List<BufferSize> = listOf(256, 512, 1024, 2048, 4096).map(::BufferSize) + WholeVideo

        private const val BYTES_PER_MEGABYTE = 1L shl 20
    }
}
