package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntOffset

const val PUSH_MS = 350
const val PUSH_PARALLAX = 0.3f
val PushEasing = CubicBezierEasing(0.2f, 0.9f, 0.3f, 1f)
val PushSpec = tween<IntOffset>(PUSH_MS, easing = PushEasing)
