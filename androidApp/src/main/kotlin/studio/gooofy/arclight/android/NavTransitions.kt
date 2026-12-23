package studio.gooofy.arclight.android

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigationevent.NavigationEvent
import studio.gooofy.arclight.ui.components.DenBackground
import studio.gooofy.arclight.ui.components.LocalTitleZoom
import studio.gooofy.arclight.ui.components.TitleZoom
import studio.gooofy.arclight.ui.components.WithoutGlitches
import studio.gooofy.arclight.ui.components.ZoomMove
import studio.gooofy.arclight.ui.components.ZoomOrigin

private const val PUSH_MS = 350
private const val PARALLAX = 0.3f
private const val ZOOM_MS = 320
private const val ZOOM_FADE = 0.25f
private const val MIN_ZOOM = 0.05f
private val PageRadius = 28.dp
private val pushEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
private val pushSpec = tween<IntOffset>(PUSH_MS, easing = pushEasing)
private val swipeSpec = tween<IntOffset>(PUSH_MS, easing = LinearEasing)

typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

class NavTransitions(
    private val titleZoom: TitleZoom? = null,
    private val opensTitle: NavScope.(NavBackStackEntry) -> Boolean = { false },
    private val isInstant: NavScope.() -> Boolean,
) {
    val enter: NavScope.() -> EnterTransition = {
        if (staysPut() || zooms(targetState, pushEasing)) EnterTransition.None else slideInHorizontally(pushSpec) { it }
    }
    val exit: NavScope.() -> ExitTransition = {
        when {
            isInstant() -> ExitTransition.None
            zoomOrigin(targetState) != null -> ExitTransition.KeepUntilTransitionsFinished
            else -> slideOutHorizontally(pushSpec) { -(it * PARALLAX).toInt() }
        }
    }
    val popEnter: NavScope.() -> EnterTransition = { uncover(pushSpec) }
    val popExit: NavScope.() -> ExitTransition = { leave(pushEasing, pushSpec) }
    val swipeEnter: NavScope.(Int) -> EnterTransition = { edge -> uncover(swipeSpec, direction(edge)) }
    val swipeExit: NavScope.(Int) -> ExitTransition = { edge -> leave(LinearEasing, swipeSpec, direction(edge)) }

    private fun NavScope.staysPut(): Boolean = isInstant().also { if (it) titleZoom?.move = null }

    private fun NavScope.uncover(spec: FiniteAnimationSpec<IntOffset>, direction: Int = 1): EnterTransition =
        if (staysPut() || zoomOrigin(initialState) != null) EnterTransition.None else slideInHorizontally(spec) { -(it * PARALLAX * direction).toInt() }

    private fun NavScope.leave(easing: Easing, spec: FiniteAnimationSpec<IntOffset>, direction: Int = 1): ExitTransition =
        if (staysPut() || zooms(initialState, easing)) ExitTransition.None else slideOutHorizontally(spec) { it * direction }

    private fun NavScope.zooms(entry: NavBackStackEntry, easing: Easing): Boolean {
        val origin = zoomOrigin(entry)
        titleZoom?.move = origin?.let { ZoomMove(entry.id, it, easing) }
        return origin != null
    }

    private fun NavScope.zoomOrigin(entry: NavBackStackEntry): ZoomOrigin? =
        if (opensTitle(entry)) titleZoom?.claim(entry.id) else null
}

private fun direction(swipeEdge: Int) = if (swipeEdge == NavigationEvent.EDGE_RIGHT) -1 else 1

@Composable
private fun AnimatedVisibilityScope.zoomsFromCard(entryId: String): Modifier {
    val titleZoom = LocalTitleZoom.current
    val move = titleZoom.move?.takeIf { it.destinationId == entryId }
    val growth by transition.animateFloat({ move?.let { tween(ZOOM_MS, easing = it.easing) } ?: snap() }) { if (it == EnterExitState.Visible) 1f else 0f }
    return Modifier.graphicsLayer { if (move != null && growth < 1f) growFrom(move.origin, growth) }
}

private fun GraphicsLayerScope.growFrom(origin: ZoomOrigin, growth: Float) {
    val card = origin.bounds
    val scale = lerp((card.width / size.width).coerceAtLeast(MIN_ZOOM), 1f, growth)
    transformOrigin = TransformOrigin(0f, 0f)
    scaleX = scale
    scaleY = scale
    translationX = lerp(card.left, 0f, growth)
    translationY = lerp(card.top, 0f, growth)
    alpha = (growth / ZOOM_FADE).coerceAtMost(1f)
    clip = true
    shape = ZoomWindow(lerp(card.height, size.height, growth) / scale, lerp(origin.radius.toPx(), PageRadius.toPx(), growth) / scale)
}

private class ZoomWindow(private val height: Float, private val radius: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(0f, 0f, size.width, height, CornerRadius(radius)))
}

inline fun <reified T : Any> NavGraphBuilder.screen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry -> DenBackground { content(entry) } }
}

inline fun <reified T : Any> NavGraphBuilder.mainScreen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry -> DenBackground(showsAmbient = true) { content(entry) } }
}

inline fun <reified T : Any> NavGraphBuilder.titleScreen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry -> TitlePage(entry, content) }
}

@Composable
fun AnimatedVisibilityScope.TitlePage(entry: NavBackStackEntry, content: @Composable (NavBackStackEntry) -> Unit) {
    DenBackground(zoomsFromCard(entry.id)) { WithoutGlitches { content(entry) } }
}
