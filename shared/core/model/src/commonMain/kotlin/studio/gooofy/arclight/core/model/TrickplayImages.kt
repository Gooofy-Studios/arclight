package studio.gooofy.arclight.core.model

sealed interface TrickplayImages {
    class Bif(val bytes: ByteArray) : TrickplayImages

    class Sheets(val sheets: List<ByteArray?>, val layout: SheetLayout) : TrickplayImages
}

data class SheetLayout(
    val columns: Int,
    val rows: Int,
    val frameWidth: Int,
    val frameHeight: Int,
    val frameCount: Int,
    val intervalSeconds: Double,
) {
    val framesPerSheet: Int get() = columns * rows
    val sheetCount: Int get() = (frameCount + framesPerSheet - 1) / framesPerSheet
}
