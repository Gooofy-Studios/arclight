package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvSections(
    count: Int,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    resetKey: Any? = null,
    section: @Composable (index: Int, isCurrent: Boolean) -> Unit,
) {
    val listState = rememberLazyListState()
    var current by rememberSaveable(resetKey) { mutableIntStateOf(0) }
    LaunchedEffect(current) { listState.animateScrollToItem(current) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides StaysPut) {
        LazyColumn(modifier.fillMaxSize(), listState, contentPadding, verticalArrangement = Arrangement.spacedBy(24.dp)) {
            items(count) { index ->
                Box(Modifier.fillMaxWidth().onFocusChanged { if (it.hasFocus) current = index }) { section(index, index == current) }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvRow(
    title: String?,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
    inset: Dp = TvSpace.edge,
    spacing: Dp = TvSpace.card,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Column(modifier, Arrangement.spacedBy(14.dp)) {
        title?.let { TvSectionTitle(it, Modifier.padding(start = inset), isCurrent) }
        CompositionLocalProvider(LocalBringIntoViewSpec provides rememberPinnedStart(inset)) {
            LazyRow(
                state = state,
                contentPadding = PaddingValues(start = inset, end = TvSpace.edge),
                horizontalArrangement = Arrangement.spacedBy(spacing),
                content = content,
            )
        }
    }
}

@Composable
fun <T> TvPills(options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit, modifier: Modifier = Modifier, entry: FocusRequester = rememberEntry()) {
    val colors = ArclightTheme.colors
    LazyRow(
        modifier.focusProperties { onEnter = { if (requestedFocusDirection != FocusDirection.Left) entry.requestFocus() } }.focusGroup(),
        contentPadding = PaddingValues(horizontal = TvSpace.ring),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        items(options) { (value, label) ->
            val isSelected = value == selected
            TvPressable(
                { onSelect(value) },
                ArclightRadius.pill,
                Modifier.height(32.dp).entersAt(entry, isSelected),
                container = if (isSelected) colors.text.copy(alpha = SELECTED_ALPHA) else Color.Transparent,
            ) { isFocused ->
                val color = if (isFocused) colors.onAccent else if (isSelected) colors.text else colors.muted
                Text(label, Modifier.padding(horizontal = 16.dp), style = TvText.cardTitle, color = color, maxLines = 1)
            }
        }
    }
}

private const val SELECTED_ALPHA = 0.12f

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun rememberPinnedStart(inset: Dp): BringIntoViewSpec {
    val pinned = with(LocalDensity.current) { inset.toPx() }
    return remember(pinned) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = offset - pinned
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal object StaysPut : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float = 0f
}
