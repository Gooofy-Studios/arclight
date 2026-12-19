package studio.gooofy.arclight.features.playback.domain

enum class FrameGuide(val ratio: Double, val label: String, val rgb: Int) {
    Academy(4.0 / 3.0, "4:3", 0xFF453A),
    ImaxFull(1.43, "IMAX 1.43:1", 0xFF9F0A),
    Widescreen(16.0 / 9.0, "16:9", 0xFFD60A),
    Flat(1.85, "1.85:1", 0x30D158),
    ImaxDigital(1.90, "IMAX 1.90:1", 0x64D2FF),
    Scope(2.39, "2.39:1", 0xBF5AF2),
    ;

    fun fittedIn(width: Double, height: Double): FrameSize = fitFrame(ratio, width, height)
}

fun fitFrame(ratio: Double, width: Double, height: Double): FrameSize {
    if (width <= 0 || height <= 0) return FrameSize(0.0, 0.0)
    return if (width / height > ratio) FrameSize(height * ratio, height) else FrameSize(width, width / ratio)
}

data class FrameSize(val width: Double, val height: Double)

enum class PreviewBackground(val rgb: Int, val label: String) {
    White(0xFFFFFF, "White preview background"),
    Black(0x000000, "Black preview background"),
}
