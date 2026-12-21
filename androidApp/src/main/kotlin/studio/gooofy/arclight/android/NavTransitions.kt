package studio.gooofy.arclight.android

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import studio.gooofy.arclight.ui.components.DenBackground
import studio.gooofy.arclight.ui.components.TitleZoom
import studio.gooofy.arclight.ui.components.ZoomOrigin

private const val PUSH_MS = 350
private const val PARALLAX = 0.3f
private const val ZOOM_MS = 320
private const val ZOOM_FADE_MS = 140
private val pushEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
private val pushSpec = tween<IntOffset>(PUSH_MS, easing = pushEasing)
private val zoomSpec = tween<Float>(ZOOM_MS, easing = pushEasing)
private val fadeSpec = tween<Float>(ZOOM_FADE_MS)

typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

class NavTransitions(
    private val titleZoom: TitleZoom? = null,
    private val opensTitle: NavScope.(NavBackStackEntry) -> Boolean = { false },
    private val isInstant: NavScope.() -> Boolean,
) {
    val enter: NavScope.() -> EnterTransition = {
        when {
            isInstant() -> EnterTransition.None
            else -> zoomOrigin(targetState)?.let { zoomIn(it) } ?: slideInHorizontally(pushSpec) { it }
        }
    }
    val exit: NavScope.() -> ExitTransition = {
        when {
            isInstant() -> ExitTransition.None
            zoomOrigin(targetState) != null -> ExitTransition.KeepUntilTransitionsFinished
            else -> slideOutHorizontally(pushSpec) { -(it * PARALLAX).toInt() }
        }
    }
    val popEnter: NavScope.() -> EnterTransition = {
        when {
            isInstant() -> EnterTransition.None
            zoomOrigin(initialState) != null -> EnterTransition.None
            else -> slideInHorizontally(pushSpec) { -(it * PARALLAX).toInt() }
        }
    }
    val popExit: NavScope.() -> ExitTransition = {
        when {
            isInstant() -> ExitTransition.None
            else -> zoomOrigin(initialState)?.let { zoomOut(it) } ?: slideOutHorizontally(pushSpec) { it }
        }
    }

    private fun NavScope.zoomOrigin(entry: NavBackStackEntry): ZoomOrigin? =
        if (opensTitle(entry)) titleZoom?.claim(entry.id) else null
}

private fun zoomIn(origin: ZoomOrigin): EnterTransition =
    scaleIn(zoomSpec, origin.scale, origin.pivot) + fadeIn(fadeSpec)

private fun zoomOut(origin: ZoomOrigin): ExitTransition =
    scaleOut(zoomSpec, origin.scale, origin.pivot) + fadeOut(fadeSpec)

private val ZoomOrigin.scale: Float get() = (bounds.width / windowSize.width).coerceIn(0.05f, 1f)

private val ZoomOrigin.pivot: TransformOrigin
    get() = TransformOrigin(bounds.center.x / windowSize.width, bounds.center.y / windowSize.height)

inline fun <reified T : Any> NavGraphBuilder.screen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry -> DenBackground { content(entry) } }
}

inline fun <reified T : Any> NavGraphBuilder.mainScreen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry -> DenBackground(showsAmbient = true) { content(entry) } }
}
