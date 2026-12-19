package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp

@Composable
fun PagedRow(
    state: PagerState,
    inset: Dp,
    spacing: Dp,
    modifier: Modifier = Modifier,
    page: @Composable (Int) -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(spacing), horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state,
            contentPadding = PaddingValues(horizontal = inset),
            pageSpacing = spacing,
            verticalAlignment = Alignment.Top,
        ) { page(it) }
        if (state.pageCount > 1) PageDots(state.pageCount, state.currentPage)
    }
}
