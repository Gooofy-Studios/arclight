package studio.gooofy.arclight.android

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.IntOffset
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import studio.gooofy.arclight.ui.components.DenBackground

private const val PUSH_MS = 350
private const val PARALLAX = 0.3f
private val pushEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
private val pushSpec = tween<IntOffset>(PUSH_MS, easing = pushEasing)

typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

class NavTransitions(private val isInstant: NavScope.() -> Boolean) {
    val enter: NavScope.() -> EnterTransition = {
        if (isInstant()) EnterTransition.None else slideInHorizontally(pushSpec) { it }
    }
    val exit: NavScope.() -> ExitTransition = {
        if (isInstant()) ExitTransition.None else slideOutHorizontally(pushSpec) { -(it * PARALLAX).toInt() }
    }
    val popEnter: NavScope.() -> EnterTransition = {
        if (isInstant()) EnterTransition.None else slideInHorizontally(pushSpec) { -(it * PARALLAX).toInt() }
    }
    val popExit: NavScope.() -> ExitTransition = {
        if (isInstant()) ExitTransition.None else slideOutHorizontally(pushSpec) { it }
    }
}

inline fun <reified T : Any> NavGraphBuilder.screen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry -> DenBackground { content(entry) } }
}

inline fun <reified T : Any> NavGraphBuilder.mainScreen(noinline content: @Composable (NavBackStackEntry) -> Unit) {
    composable<T> { entry -> DenBackground(showsAmbient = true) { content(entry) } }
}
