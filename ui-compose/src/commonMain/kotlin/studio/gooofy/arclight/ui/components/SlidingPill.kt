package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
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
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.dp

@Stable
class PillTracker {
    internal val slots = mutableStateMapOf<Any?, Rect>()
}

@Composable
fun rememberPillTracker(): PillTracker = remember { PillTracker() }

fun Modifier.pillSlot(tracker: PillTracker, key: Any?): Modifier = onPlaced { tracker.slots[key] = it.boundsInParent() }

fun <T> pillSpring() = spring<T>(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)

@Composable
fun Modifier.slidingPill(tracker: PillTracker, selected: Any?, color: Color, track: PillTrack? = null, glow: PillGlow? = null): Modifier {
    val travel = remember { PillTravel(selected) }
    LaunchedEffect(selected) { travel.moveTo(selected) }
    return drawBehind {
        val rect = track?.let(tracker::rectAt) ?: travel.rectIn(tracker) ?: return@drawBehind
        glow?.let { drawPillGlow(it, rect) }
        drawRoundRect(color, rect.topLeft, rect.size, CornerRadius(rect.height / 2))
        glow?.let { drawLitEdge(it.edge, rect) }
    }
}

class PillGlow(val halo: Color, val edge: Color)

private val GlowDrop = 8.dp
private val GlowBlur = 12.dp
private val LitEdgeWidth = 2.dp
private const val LIT_EDGE_START = 0.55f

private fun DrawScope.drawPillGlow(glow: PillGlow, rect: Rect) {
    val halo = rect.translate(0f, GlowDrop.toPx())
    drawGlow(glow.halo, GlowBlur.toPx()) { drawRoundRect(halo, halo.height / 2, it) }
}

private fun DrawScope.drawLitEdge(edge: Color, rect: Rect) {
    val corner = CornerRadius(rect.height / 2)
    val pill = Path().apply { addRoundRect(RoundRect(rect, corner)) }
    val fade = Brush.verticalGradient(LIT_EDGE_START to Color.Transparent, 1f to edge, startY = rect.top, endY = rect.bottom)
    clipPath(pill) { drawRoundRect(fade, rect.topLeft, rect.size, corner, style = Stroke(LitEdgeWidth.toPx() * 2)) }
}

private class PillTravel(initial: Any?) {
    private var from: Any? = initial
    private var to: Any? = initial
    private val progress = Animatable(1f)

    suspend fun moveTo(key: Any?) {
        if (key == to) return
        from = to
        to = key
        progress.snapTo(0f)
        progress.animateTo(1f, pillSpring())
    }

    fun rectIn(tracker: PillTracker): Rect? {
        val target = tracker.slots[to] ?: return null
        val start = tracker.slots[from] ?: return target
        return lerp(start, target, progress.value)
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
