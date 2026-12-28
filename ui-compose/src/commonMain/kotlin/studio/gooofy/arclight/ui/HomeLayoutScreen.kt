package studio.gooofy.arclight.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import studio.gooofy.arclight.features.library.presentation.HomeLayoutAction
import studio.gooofy.arclight.features.library.presentation.HomeLayoutRow
import studio.gooofy.arclight.features.library.presentation.HomeLayoutViewModel
import studio.gooofy.arclight.features.library.presentation.label
import studio.gooofy.arclight.features.library.domain.RowPoster
import studio.gooofy.arclight.features.settings.presentation.AppearanceAction
import studio.gooofy.arclight.features.settings.presentation.AppearanceViewModel
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.SettingsGroup
import studio.gooofy.arclight.ui.components.ToggleRow
import studio.gooofy.arclight.ui.components.AdaptiveGrid
import studio.gooofy.arclight.ui.components.ArclightToggle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.SettingsPage
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val RowMinWidth = 300.dp
private val PositionSize = 24.dp
private val PosterMenuInset = ArclightSpace.l + 20.dp + ArclightSpace.s + PositionSize + ArclightSpace.s

@Composable
fun HomeLayoutScreen(
    viewModel: HomeLayoutViewModel,
    appearance: AppearanceViewModel,
    onBack: () -> Unit,
    onAddRow: () -> Unit,
    contentPadding: PaddingValues,
) {
    SettingsPage("Home screen", onBack, contentPadding) {
        HomeToggles(appearance)
        RowEditor(viewModel, onAddRow)
    }
}

@Composable
private fun HomeToggles(appearance: AppearanceViewModel) {
    val settings by appearance.state.collectAsStateWithLifecycle()
    SettingsGroup {
        ToggleRow(
            "Home carousel",
            settings.showsCarousel,
            { appearance.onAction(AppearanceAction.ShowCarousel(it)) },
            subtitle = "Featured titles at the top of Home",
        )
        if (settings.showsCarousel) {
            ListDivider()
            ToggleRow(
                "Continue watching in carousel",
                settings.carouselResumes,
                { appearance.onAction(AppearanceAction.ResumeInCarousel(it)) },
                subtitle = "Replaces the featured titles",
            )
            ListDivider()
            ToggleRow(
                "Carousel color",
                settings.tintsHome,
                { appearance.onAction(AppearanceAction.TintHome(it)) },
                subtitle = "Tints Home with the colors of the featured title",
            )
        }
        ListDivider()
        ToggleRow(
            "Play from Continue watching",
            settings.resumeCardsPlay,
            { appearance.onAction(AppearanceAction.PlayFromResumeCards(it)) },
            subtitle = "Tapping a card starts it instead of opening its details",
        )
        ListDivider()
        ToggleRow(
            "Show media badges",
            settings.showsMediaBadges,
            { appearance.onAction(AppearanceAction.ShowMediaBadges(it)) },
            subtitle = "4K and Dolby Vision on posters",
        )
        ListDivider()
        ToggleRow(
            "Online ratings",
            settings.showsOnlineRatings,
            { appearance.onAction(AppearanceAction.ShowOnlineRatings(it)) },
            subtitle = "IMDb and Rotten Tomatoes ratings on details pages, from Trakt",
        )
    }
}

@Composable
private fun RowEditor(viewModel: HomeLayoutViewModel, onAddRow: () -> Unit) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Text(
        "Drag to reorder. Turn off what you don't need.",
        Modifier.padding(horizontal = ArclightSpace.xs),
        style = ArclightTheme.typography.body,
        color = ArclightTheme.colors.muted,
    )
    ListCard {
        ListRow("Add a row", subtitle = "A genre, collection, playlist, filter or Trakt list", icon = ArclightIcons.Plus, onClick = onAddRow)
    }
    if (!state.isLoading) ReorderableRows(state.rows, state.posterOptions, viewModel::onAction)
}

private class RowDrag {
    var id by mutableStateOf<String?>(null)
    var origin by mutableStateOf(Offset.Zero)
    var delta by mutableStateOf(Offset.Zero)
    val bounds = mutableStateMapOf<String, Rect>()

    fun start(rowId: String) {
        id = rowId
        origin = bounds[rowId]?.topLeft ?: Offset.Zero
        delta = Offset.Zero
    }

    fun translation(rowId: String): Offset =
        if (rowId == id) origin + delta - (bounds[rowId]?.topLeft ?: Offset.Zero) else Offset.Zero

    fun targetIndex(order: List<HomeLayoutRow>): Int {
        val size = bounds[id]?.size ?: return -1
        val center = origin + delta + Offset(size.width / 2, size.height / 2)
        return order.indexOfFirst { bounds[it.id]?.contains(center) == true }
    }
}

@Composable
private fun ReorderableRows(rows: List<HomeLayoutRow>, posterOptions: List<RowPoster>, onAction: (HomeLayoutAction) -> Unit) {
    val drag = remember { RowDrag() }
    var order by remember(rows) { mutableStateOf(rows) }
    val onDrag: (Offset) -> Unit = { amount ->
        drag.delta += amount
        val from = order.indexOfFirst { it.id == drag.id }
        val to = drag.targetIndex(order)
        if (from >= 0 && to >= 0 && to != from) order = order.toMutableList().apply { add(to, removeAt(from)) }
    }
    val onDrop: () -> Unit = {
        val from = rows.indexOfFirst { it.id == drag.id }
        val to = order.indexOfFirst { it.id == drag.id }
        drag.id = null
        if (from >= 0 && to >= 0 && from != to) onAction(HomeLayoutAction.Move(from, to))
    }
    AdaptiveGrid(RowMinWidth, ArclightSpace.m) {
        order.forEachIndexed { index, row ->
            key(row.id) {
                val isDragged = drag.id == row.id
                LayoutRow(
                    row,
                    index,
                    posterOptions,
                    onAction,
                    grip = Modifier.dragHandle({ drag.start(row.id) }, onDrag, onDrop),
                    modifier = Modifier
                        .zIndex(if (isDragged) 1f else 0f)
                        .onPlaced { drag.bounds[row.id] = Rect(it.positionInParent(), it.size.toSize()) }
                        .animatePlacement(isAnimated = !isDragged)
                        .graphicsLayer {
                            val translation = drag.translation(row.id)
                            translationX = translation.x
                            translationY = translation.y
                        },
                )
            }
        }
    }
}

@Composable
private fun LayoutRow(row: HomeLayoutRow, index: Int, posterOptions: List<RowPoster>, onAction: (HomeLayoutAction) -> Unit, grip: Modifier, modifier: Modifier) {
    ListCard(modifier) {
        LayoutListRow(row, index, onAction, grip)
        if (row.choosesPoster) {
            PosterMenu(row, posterOptions, Modifier.padding(start = PosterMenuInset, bottom = 14.dp).offset(y = -ArclightSpace.xs)) {
                onAction(HomeLayoutAction.SetPoster(index, it))
            }
        }
    }
}

@Composable
private fun PosterMenu(row: HomeLayoutRow, options: List<RowPoster>, modifier: Modifier, onSelect: (RowPoster) -> Unit) {
    val colors = ArclightTheme.colors
    OptionMenu(options.map { MenuOption(it, it.label) }, row.poster, onSelect, modifier) { open ->
        Row(
            Modifier.clickable(onClickLabel = "Choose poster shape", onClick = open),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(row.posterLabel, style = ArclightTheme.typography.secondary, color = colors.accent)
            Icon(ArclightIcons.Down, contentDescription = null, tint = colors.accent, modifier = Modifier.size(12.dp))
        }
    }
}

@Composable
private fun LayoutListRow(row: HomeLayoutRow, index: Int, onAction: (HomeLayoutAction) -> Unit, grip: Modifier) {
    val colors = ArclightTheme.colors
    ListRow(
        row.title,
        subtitle = row.subtitle,
        showsChevron = false,
        leading = {
            Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.CenterVertically) {
                Icon(ArclightIcons.Grip, contentDescription = "Reorder ${row.title}", tint = colors.muted, modifier = grip.size(20.dp))
                PositionBadge(index + 1)
            }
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

@Composable
private fun PositionBadge(position: Int) {
    Box(Modifier.size(PositionSize).clip(CircleShape).background(ArclightTheme.colors.raised), contentAlignment = Alignment.Center) {
        Text(position.toString(), style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.text)
    }
}

@Composable
private fun Modifier.dragHandle(onStart: () -> Unit, onDrag: (Offset) -> Unit, onDrop: () -> Unit): Modifier {
    val start by rememberUpdatedState(onStart)
    val drag by rememberUpdatedState(onDrag)
    val drop by rememberUpdatedState(onDrop)
    return pointerInput(Unit) {
        detectDragGestures(onDragStart = { start() }, onDragEnd = { drop() }, onDragCancel = { drop() }) { change, amount ->
            change.consume()
            drag(amount)
        }
    }
}

private fun Modifier.animatePlacement(isAnimated: Boolean): Modifier = composed {
    val scope = rememberCoroutineScope()
    var placement by remember { mutableStateOf<Animatable<IntOffset, *>?>(null) }
    var target by remember { mutableStateOf(IntOffset.Zero) }
    val animates by rememberUpdatedState(isAnimated)
    onPlaced {
        val next = it.positionInParent().round()
        if (next == target && placement != null) return@onPlaced
        target = next
        val current = placement ?: Animatable(next, IntOffset.VectorConverter).also { created -> placement = created }
        scope.launch {
            if (animates) current.animateTo(next, spring(stiffness = Spring.StiffnessMediumLow)) else current.snapTo(next)
        }
    }.offset { placement?.let { it.value - target } ?: IntOffset.Zero }
}
