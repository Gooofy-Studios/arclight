package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow

val LocalTabReselects = staticCompositionLocalOf<Flow<Unit>> { emptyFlow() }

@Composable
fun OnTabReselected(action: suspend () -> Unit) {
    val reselects = LocalTabReselects.current
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(reselects) { reselects.collectLatest { currentAction() } }
}
