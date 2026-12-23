package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

private const val PAGE_TURN_THRESHOLD = 0.02f

@Composable
fun PagedRow(
    state: PagerState,
    inset: Dp,
    spacing: Dp,
    modifier: Modifier = Modifier,
    leadingInset: Dp = inset,
    page: @Composable (Int) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state,
            contentPadding = PaddingValues(start = leadingInset, end = inset),
            pageSpacing = spacing,
            verticalAlignment = Alignment.Top,
            flingBehavior = PagerDefaults.flingBehavior(state, snapPositionalThreshold = PAGE_TURN_THRESHOLD),
        ) { page(it) }
        PagerScrollBar(state, spacing)
    }
}

@Composable
private fun PagerScrollBar(state: PagerState, spacing: Dp) {
    val pageWidth = with(LocalDensity.current) { state.layoutInfo.pageSize.toDp() }
    val stride = pageWidth + spacing
    ScrollBar(stride * (state.currentPage + state.currentPageOffsetFraction), stride * state.pageCount - spacing, pageWidth)
}
