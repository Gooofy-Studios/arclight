package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect

private const val BOLT_SHARE = 0.25f
private const val COLLAPSE_MILLIS = 250

@Composable
fun CollapsingWordmark(isCollapsed: Boolean, modifier: Modifier = Modifier) {
    val reducesMotion = LocalReducesMotion.current
    val share by animateFloatAsState(if (isCollapsed) BOLT_SHARE else 1f, if (reducesMotion) snap() else tween(COLLAPSE_MILLIS))
    val flicker = rememberGlitchPulse(isCollapsed)
    Wordmark(
        modifier
            .glitchTear({ flicker.value }, seed = 7)
            .drawWithContent { clipRect(right = size.width * share) { this@drawWithContent.drawContent() } },
    )
}
