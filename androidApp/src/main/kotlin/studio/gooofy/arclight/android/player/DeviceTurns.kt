package studio.gooofy.arclight.android.player

import android.view.OrientationEventListener
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs

private const val SETTLED_DEGREES = 25

@Composable
internal fun rememberDeviceTurnedAway(): Boolean {
    val context = LocalContext.current
    var heldQuarter by remember { mutableStateOf<Int?>(null) }
    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(degrees: Int) {
                settledQuarter(degrees)?.let { heldQuarter = it }
            }
        }
        listener.enable()
        onDispose { listener.disable() }
    }
    val configuration = LocalConfiguration.current
    val view = LocalView.current
    val screenQuarter = remember(configuration) { view.display?.rotation } ?: return false
    return heldQuarter?.let { it % 2 != screenQuarter % 2 } ?: false
}

private fun settledQuarter(degrees: Int): Int? {
    if (degrees == OrientationEventListener.ORIENTATION_UNKNOWN) return null
    val quarter = Math.round(degrees / 90f) % 4
    return quarter.takeIf { abs(degrees - quarter * 90).let { minOf(it, 360 - it) } <= SETTLED_DEGREES }
}
