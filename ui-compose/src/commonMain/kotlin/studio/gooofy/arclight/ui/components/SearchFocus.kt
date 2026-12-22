package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester

class SearchFocus {
    private var isRequested by mutableStateOf(false)

    fun request() {
        isRequested = true
    }

    @Composable
    internal fun TakenBy(requester: FocusRequester) {
        LaunchedEffect(isRequested) {
            if (!isRequested) return@LaunchedEffect
            requester.requestFocus()
            isRequested = false
        }
    }
}

val LocalSearchFocus = staticCompositionLocalOf { SearchFocus() }

@Composable
fun Modifier.takesSearchFocus(): Modifier {
    val requester = remember { FocusRequester() }
    LocalSearchFocus.current.TakenBy(requester)
    return focusRequester(requester)
}
