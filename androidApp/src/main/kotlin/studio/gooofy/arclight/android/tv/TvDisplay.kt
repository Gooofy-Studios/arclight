package studio.gooofy.arclight.android.tv

import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import studio.gooofy.arclight.android.player.supportedHdrTypes

private const val CLOSE_ENOUGH = 0.002
private const val EXACT = 0.0003
private val SwitchTimeout = 2.seconds
private val SwitchPoll = 50.milliseconds
private val PictureReturns = 2.seconds

// shortcut: only the first title waits for the TV to switch, pause here too if an episode's frame rate differs from the last one
@Composable
fun rememberMatchedDisplay(frameRate: Double?, isEnabled: Boolean): Boolean {
    val window = checkNotNull(LocalActivity.current).window
    val display = LocalView.current.display
    var isReady by remember { mutableStateOf(false) }
    LaunchedEffect(frameRate, isEnabled) {
        val mode = if (isEnabled && frameRate != null) display.modeFor(frameRate) else null
        window.prefer(mode)
        if (mode != null) display.awaitSwitchTo(mode)
        isReady = true
    }
    DisposableEffect(window) { onDispose { window.prefer(null) } }
    return isReady
}

private fun Window.prefer(mode: Display.Mode?) {
    attributes = attributes.apply { preferredDisplayModeId = mode?.modeId ?: 0 }
}

private suspend fun Display.awaitSwitchTo(target: Display.Mode) {
    if (mode.modeId == target.modeId) return
    val hasSwitched = withTimeoutOrNull(SwitchTimeout) {
        while (mode.modeId != target.modeId) delay(SwitchPoll)
        true
    }
    if (hasSwitched == true) delay(PictureReturns)
}

private fun Display.modeFor(frameRate: Double): Display.Mode? {
    val current = mode
    val sameSize = supportedModes.filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
    val rate = matchingRefreshRate(frameRate, current.refreshRate, sameSize.map { it.refreshRate }) ?: return null
    return sameSize.first { it.refreshRate == rate }
}

internal fun matchingRefreshRate(frameRate: Double, current: Float, available: List<Float>): Float? = available
    .filter { mismatch(it, frameRate) <= CLOSE_ENOUGH }
    .minWithOrNull(compareBy({ mismatch(it, frameRate) > EXACT }, { abs(it - current) }))

private fun mismatch(refreshRate: Float, frameRate: Double): Double {
    val repeats = (refreshRate / frameRate).roundToInt().coerceAtLeast(1)
    return abs(refreshRate / (repeats * frameRate) - 1)
}

internal val Display.summary: String
    get() {
        val hdr = supportedHdrTypes.toList().mapNotNull(hdrNames::get)
        val picture = "${mode.physicalWidth}x${mode.physicalHeight} @ ${"%.3f".format(mode.refreshRate)} Hz"
        return "$picture, ${if (hdr.isEmpty()) "no HDR" else "supports ${hdr.joinToString(", ")}"}"
    }

private val hdrNames = mapOf(
    Display.HdrCapabilities.HDR_TYPE_DOLBY_VISION to "Dolby Vision",
    Display.HdrCapabilities.HDR_TYPE_HDR10 to "HDR10",
    Display.HdrCapabilities.HDR_TYPE_HDR10_PLUS to "HDR10+",
    Display.HdrCapabilities.HDR_TYPE_HLG to "HLG",
)
