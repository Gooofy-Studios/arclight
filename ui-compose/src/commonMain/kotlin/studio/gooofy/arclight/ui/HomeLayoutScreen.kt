package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import studio.gooofy.arclight.features.library.presentation.HomeLayoutAction
import studio.gooofy.arclight.features.library.presentation.HomeLayoutRow
import studio.gooofy.arclight.features.library.presentation.HomeLayoutViewModel
import studio.gooofy.arclight.features.library.presentation.HomeLayoutState
import studio.gooofy.arclight.ui.components.BackBarScreen
import studio.gooofy.arclight.ui.components.SettingsMaxWidth
import studio.gooofy.arclight.ui.components.ArclightToggle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.LargeTitle
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun HomeLayoutScreen(viewModel: HomeLayoutViewModel, onBack: () -> Unit, onAddRow: () -> Unit, contentPadding: PaddingValues) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BackBarScreen(onBack, contentPadding) { padding -> HomeLayoutList(state, viewModel::onAction, onAddRow, padding) }
}

@Composable
private fun HomeLayoutList(state: HomeLayoutState, onAction: (HomeLayoutAction) -> Unit, onAddRow: () -> Unit, contentPadding: PaddingValues) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding).widthIn(max = SettingsMaxWidth),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            LargeTitle("Home screen")
            Text(
                "Drag to reorder. Turn off what you don't need.",
                Modifier.padding(horizontal = ArclightSpace.xl),
                style = ArclightTheme.typography.body,
                color = ArclightTheme.colors.muted,
            )
        }
        ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
            ListRow("Add a row", subtitle = "A genre, collection, playlist or filter", icon = ArclightIcons.Plus, onClick = onAddRow)
        }
        if (!state.isLoading) {
            ListCard(Modifier.padding(horizontal = ArclightSpace.l)) {
                state.rows.forEachIndexed { index, row ->
                    key(row.id) {
                        if (index > 0) ListDivider()
                        LayoutRow(row, index, state.rows.size, onAction)
                    }
                }
            }
        }
    }
}

@Composable
private fun LayoutRow(row: HomeLayoutRow, index: Int, count: Int, onAction: (HomeLayoutAction) -> Unit) {
    val colors = ArclightTheme.colors
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var height by remember { mutableIntStateOf(1) }
    val currentIndex by rememberUpdatedState(index)
    val currentCount by rememberUpdatedState(count)
    ListRow(
        row.title,
        Modifier
            .onSizeChanged { height = it.height }
            .zIndex(if (dragOffset == 0f) 0f else 1f)
            .graphicsLayer { translationY = dragOffset }
            .background(colors.surface),
        subtitle = row.subtitle,
        showsChevron = false,
        leading = {
            Icon(
                ArclightIcons.Grip,
                contentDescription = "Reorder ${row.title}",
                tint = colors.muted,
                modifier = Modifier.size(20.dp).pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            val target = (currentIndex + (dragOffset / height).roundToInt()).coerceIn(0, currentCount - 1)
                            if (target != currentIndex) onAction(HomeLayoutAction.Move(currentIndex, target))
                            dragOffset = 0f
                        },
                        onDragCancel = { dragOffset = 0f },
                    ) { change, amount ->
                        change.consume()
                        dragOffset += amount
                    }
                },
            )
        },
        trailing = {
            if (row.isRemovable) {
                CircleButton(ArclightIcons.Trash, "Remove ${row.title}", { onAction(HomeLayoutAction.Remove(index)) }, size = 36.dp, container = colors.raised)
            }
            ArclightToggle(row.shown, { onAction(HomeLayoutAction.SetShown(index, it)) })
        },
        titleColor = if (row.shown) colors.text else colors.muted,
    )
}
