package studio.gooofy.arclight.features.library.presentation

private const val LAPS = 200

class PickLoop(private val count: Int) {
    val pageCount: Int = if (count > 1) count * LAPS else count
    val startPage: Int = if (count > 1) count * (LAPS / 2) else 0

    fun nextPage(page: Int): Int = if (page + 1 < pageCount) page + 1 else startPage + pickAt(page + 1)

    fun pickAt(page: Int): Int = page.mod(count)

    fun dialAt(position: Double): Double = if (count > 1) position.mod(count.toDouble()) else 0.0
}
