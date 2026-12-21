package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val SWEEP_MILLIS = 300

@Stable
class RingSweep internal constructor(private val scope: CoroutineScope, private val reducesMotion: Boolean) {
    private val sweep = Animatable(0f)

    val value: Float get() = sweep.value

    fun run(action: () -> Unit) {
        if (reducesMotion) return action()
        if (sweep.isRunning) return
        scope.launch {
            sweep.animateTo(1f, tween(SWEEP_MILLIS, easing = FastOutSlowInEasing))
            action()
            sweep.snapTo(0f)
        }
    }
}

@Composable
fun rememberRingSweep(): RingSweep {
    val scope = rememberCoroutineScope()
    val reducesMotion = LocalReducesMotion.current
    return remember(reducesMotion) { RingSweep(scope, reducesMotion) }
}
