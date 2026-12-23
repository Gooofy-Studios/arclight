package studio.gooofy.arclight.ui

import studio.gooofy.arclight.ui.components.ArclightSheet
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.presentation.CollectionPicker
import studio.gooofy.arclight.features.library.presentation.ItemMenu
import studio.gooofy.arclight.features.library.presentation.ItemMenuAction
import studio.gooofy.arclight.features.library.presentation.ItemMenuEntry
import studio.gooofy.arclight.features.library.presentation.ItemMenuViewModel
import studio.gooofy.arclight.features.library.presentation.WatchPrompt
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.ArclightTextField
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.ArtworkLook
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.DenSheet
import studio.gooofy.arclight.ui.components.ListCard
import studio.gooofy.arclight.ui.components.ListDivider
import studio.gooofy.arclight.ui.components.ListRow
import studio.gooofy.arclight.ui.components.LocalTitleZoom
import studio.gooofy.arclight.ui.components.POSTER_RATIO
import studio.gooofy.arclight.ui.components.PressAnchor
import studio.gooofy.arclight.ui.components.StaticTexture
import studio.gooofy.arclight.ui.components.Toast
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val LocalItemMenu = staticCompositionLocalOf<(ItemMenu, PressAnchor) -> Unit> { { _, _ -> } }
private val LocalItemMenuActions = staticCompositionLocalOf<(ItemMenuAction) -> Unit> { {} }
private val MenuWidth = 270.dp
private val MenuPosterWidth = 150.dp
private val MenuSquareWidth = 200.dp
private val MenuRadius = 22.dp
private val LiftedRadius = 20.dp
private val MenuBackdropBlur = 14.dp
private val MenuInset = 40.dp
private const val MENU_SURFACE_ALPHA = 0.92f
private const val DIM_ALPHA = 0.4f
private const val MENU_STATIC_DENSITY = 0.5f
private const val MENU_STATIC_ALPHA = 0.1f

@Composable
fun itemMenuOpener(item: MediaItem, row: HomeRow? = null): (PressAnchor) -> Unit {
    val open = LocalItemMenu.current
    return { anchor -> open(ItemMenu(item, row), anchor) }
}

@Composable
fun itemMenuSelector(): (MediaItem, ItemMenuEntry) -> Unit {
    val send = LocalItemMenuActions.current
    return { item, entry -> send(ItemMenuAction.Select(ItemMenu(item), entry)) }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ItemMenuHost(
    viewModel: ItemMenuViewModel,
    onPlay: (MediaItem) -> Unit,
    onOpen: (MediaItem) -> Unit,
    contentPadding: PaddingValues,
    content: @Composable BoxScope.() -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var presented by remember { mutableStateOf<PresentedMenu?>(null) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val titleZoom = LocalTitleZoom.current
    val dismiss: () -> Unit = {
        scope.launch {
            lift.animateTo(0f, spring(dampingRatio = LOWER_DAMPING, stiffness = Spring.StiffnessMediumLow))
            presented?.anchor?.isHidden = false
            presented = null
        }
    }
    val leave: () -> Unit = {
        scope.launch { lift.snapTo(0f) }
        presented?.anchor?.isHidden = false
        presented = null
    }
    val select = { menu: ItemMenu, entry: ItemMenuEntry ->
        when (entry) {
            ItemMenuEntry.Play -> {
                leave()
                onPlay(menu.item)
            }
            ItemMenuEntry.ShowDetails -> {
                titleZoom.press(presented?.anchor?.zoomOrigin)
                leave()
                onOpen(menu.item)
            }
            else -> {
                dismiss()
                viewModel.onAction(ItemMenuAction.Select(menu, entry))
            }
        }
    }
    val show = { menu: ItemMenu, anchor: PressAnchor ->
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        presented = PresentedMenu(menu, anchor, anchor.bounds, anchor.look ?: ArtworkLook(menu.item.posterUrl ?: menu.item.thumbUrl, menu.item.collageUrls, ArclightRadius.m))
        anchor.isHidden = true
    }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().blur(MenuBackdropBlur * lift.value)) {
            CompositionLocalProvider(LocalItemMenu provides show, LocalItemMenuActions provides viewModel::onAction) { content() }
        }
        presented?.let { menu ->
            BackHandler { dismiss() }
            ItemMenuOverlay(
                menu,
                lift.value,
                isOpen = lift.targetValue == 1f,
                onReady = { scope.launch { lift.animateTo(1f, spring(dampingRatio = LIFT_DAMPING, stiffness = Spring.StiffnessMediumLow)) } },
                onSelect = { select(menu.menu, it) },
                onDismiss = dismiss,
            )
        }
        AnimatedVisibility(
            state.notice != null,
            Modifier.align(Alignment.BottomCenter).padding(contentPadding),
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
        ) {
            state.notice?.let { notice ->
                Toast(notice.text, actionLabel = "Undo".takeIf { notice.canUndo }) {
                    viewModel.onAction(ItemMenuAction.Undo)
                }
            }
        }
    }
    state.picker?.let { picker -> CollectionPickerSheet(picker, viewModel::onAction) }
    state.watchPrompt?.let { prompt -> WatchPromptSheet(prompt, viewModel::onAction) }
}

@Composable
private fun WatchPromptSheet(prompt: WatchPrompt, onAction: (ItemMenuAction) -> Unit) {
    DenSheet(prompt.title, onDismiss = { onAction(ItemMenuAction.DismissWatchPrompt) }, message = prompt.message) {
        Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
            ArclightButton(prompt.allLabel, { onAction(ItemMenuAction.AnswerWatchPrompt(includeOthers = true)) }, Modifier.fillMaxWidth())
            ArclightButton(prompt.oneLabel, { onAction(ItemMenuAction.AnswerWatchPrompt(includeOthers = false)) }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
        }
    }
}

private class PresentedMenu(val menu: ItemMenu, val anchor: PressAnchor, val source: Rect, val look: ArtworkLook) {
    val ratio: Float get() = if (source.height > 0f) source.width / source.height else POSTER_RATIO
}

@Composable
private fun ItemMenuOverlay(presented: PresentedMenu, lift: Float, isOpen: Boolean, onReady: () -> Unit, onSelect: (ItemMenuEntry) -> Unit, onDismiss: () -> Unit) {
    val ratio = presented.ratio
    val liftedWidth = when {
        ratio > WIDE_THRESHOLD -> MenuWidth
        ratio > SQUARE_THRESHOLD -> MenuSquareWidth
        else -> MenuPosterWidth
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var target by remember { mutableStateOf<Rect?>(null) }
    val density = LocalDensity.current
    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .background(Color.Black.copy(alpha = DIM_ALPHA * lift))
            .clickable(interactionSource = null, indication = null, enabled = isOpen, onClick = onDismiss)
            .padding(horizontal = MenuInset),
        contentAlignment = Alignment.CenterStart,
    ) {
        StaticTexture(Modifier.matchParentSize().bleedHorizontally(MenuInset).graphicsLayer { alpha = lift }, density = MENU_STATIC_DENSITY, alpha = MENU_STATIC_ALPHA, seed = 2)
        Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.m)) {
            Spacer(
                Modifier.width(liftedWidth).aspectRatio(ratio).onGloballyPositioned {
                    if (target == null) onReady()
                    target = it.boundsInWindow()
                },
            )
            Box(
                Modifier.graphicsLayer {
                    alpha = lift.coerceIn(0f, 1f)
                    val scale = MENU_START_SCALE + (1 - MENU_START_SCALE) * lift
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                },
            ) { MenuCard(presented.menu, onSelect) }
        }
    }
    val look = presented.look
    val lifted = target ?: presented.source
    val resting = if (isOpen) presented.source else presented.anchor.bounds
    with(density) {
        Artwork(
            look.imageUrl,
            presented.menu.item.title,
            Modifier
                .offset { IntOffset((lifted.left - origin.x).roundToInt(), (lifted.top - origin.y).roundToInt()) }
                .size(lifted.width.toDp(), lifted.height.toDp())
                .graphicsLayer {
                    val frame = lerp(resting, lifted, lift)
                    val scale = if (lifted.width > 0f) frame.width / lifted.width else 1f
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = frame.left - lifted.left
                    translationY = frame.top - lifted.top
                },
            radius = LiftedRadius,
            collageUrls = look.collageUrls,
        )
    }
}

private const val WIDE_THRESHOLD = 1.3f
private const val SQUARE_THRESHOLD = 0.9f
private const val LOWER_DAMPING = 0.95f
private const val LIFT_DAMPING = 0.8f
private const val MENU_START_SCALE = 0.85f

@Composable
private fun MenuCard(menu: ItemMenu, onSelect: (ItemMenuEntry) -> Unit) {
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(MenuRadius)
    Column(
        Modifier
            .width(MenuWidth)
            .shadow(25.dp, shape, spotColor = colors.shadow)
            .clip(shape)
            .background(colors.surface.copy(alpha = MENU_SURFACE_ALPHA))
            .border(1.dp, colors.line, shape),
    ) {
        menu.entries.forEachIndexed { index, entry ->
            if (index > 0) ListDivider()
            MenuEntryRow(menu.label(entry), entry.icon, isDestructive = entry == ItemMenuEntry.RemoveFromRow) { onSelect(entry) }
        }
    }
}

@Composable
private fun MenuEntryRow(label: String, icon: ImageVector, isDestructive: Boolean, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = ArclightSpace.m, vertical = ArclightSpace.s),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = ArclightTheme.typography.body, color = if (isDestructive) colors.danger else colors.text, maxLines = 1, modifier = Modifier.weight(1f))
        Icon(icon, contentDescription = null, tint = if (isDestructive) colors.danger else colors.muted, modifier = Modifier.size(19.dp))
    }
}

private val ItemMenuEntry.icon: ImageVector
    get() = when (this) {
        ItemMenuEntry.Play -> ArclightIcons.Play
        ItemMenuEntry.MarkWatched, ItemMenuEntry.MarkUnwatched -> ArclightIcons.CheckCircle
        ItemMenuEntry.AddToCollection -> ArclightIcons.Plus
        ItemMenuEntry.AddToFavorites, ItemMenuEntry.RemoveFromFavorites -> ArclightIcons.Heart
        ItemMenuEntry.ShowDetails -> ArclightIcons.Info
        ItemMenuEntry.RemoveFromRow -> ArclightIcons.Eye
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CollectionPickerSheet(picker: CollectionPicker, onAction: (ItemMenuAction) -> Unit) {
    var name by remember { mutableStateOf("") }
    ArclightSheet({ onAction(ItemMenuAction.ClosePicker) }) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(ArclightSpace.l),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Add to collection", style = ArclightTheme.typography.title, modifier = Modifier.weight(1f))
                CircleButton(ArclightIcons.X, "Close", { onAction(ItemMenuAction.ClosePicker) })
            }
            when {
                picker.isLoading -> CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = ArclightTheme.colors.accent)
                picker.collections.isNotEmpty() -> ListCard {
                    picker.collections.forEachIndexed { index, collection ->
                        if (index > 0) ListDivider()
                        ListRow(collection.title, icon = ArclightIcons.Layout, showsChevron = false, onClick = { onAction(ItemMenuAction.PickCollection(collection)) })
                    }
                }
            }
            ArclightTextField(name, { name = it }, label = "New collection", placeholder = "Name")
            ArclightButton(
                "Create and add",
                onClick = { onAction(ItemMenuAction.CreateCollection(name)) },
                modifier = Modifier.fillMaxWidth(),
                enabled = name.isNotBlank(),
            )
        }
    }
}

private fun Modifier.bleedHorizontally(bleed: Dp): Modifier = layout { measurable, constraints ->
    val extra = bleed.roundToPx() * 2
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.minWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}

