package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced

@Stable
class PillTracker {
    internal val slots = mutableStateMapOf<Any?, Rect>()
}

@Composable
fun rememberPillTracker(): PillTracker = remember { PillTracker() }

fun Modifier.pillSlot(tracker: PillTracker, key: Any?): Modifier = onPlaced { tracker.slots[key] = it.boundsInParent() }

@Composable
fun Modifier.slidingPill(tracker: PillTracker, selected: Any?, color: Color, track: PillTrack? = null): Modifier {
    val target = tracker.slots[selected]
    val pill = remember { Animatable(Rect.Zero, Rect.VectorConverter) }
    LaunchedEffect(target) {
        when {
            target == null -> Unit
            pill.value == Rect.Zero -> pill.snapTo(target)
            else -> pill.animateTo(target, spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
        }
    }
    return drawBehind {
        val rect = track?.let(tracker::rectAt) ?: pill.value.takeIf { target != null } ?: return@drawBehind
        drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(rect.height / 2))
    }
}

class PillTrack(val keys: List<Any?>, val position: () -> Float)

private fun PillTracker.rectAt(track: PillTrack): Rect? {
    val position = track.position().coerceIn(0f, (track.keys.size - 1).toFloat())
    val lower = position.toInt()
    val from = slots[track.keys[lower]] ?: return null
    val to = slots[track.keys[(lower + 1).coerceAtMost(track.keys.size - 1)]] ?: return from
    return lerp(from, to, position - lower)
}
