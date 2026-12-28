package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArclightSheet(
    onDismiss: () -> Unit,
    skipsPartialExpansion: Boolean = false,
    anchor: IntRect? = null,
    tabletWidth: Dp = TabletSheetWidth,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ArclightTheme.colors
    val isTablet = LocalWindowLayout.current.isTablet
    if (isTablet && anchor != null) {
        AnchoredCard(anchor, onDismiss, content)
    } else if (isTablet) {
        val shape = RoundedCornerShape(ArclightRadius.xl)
        Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                Modifier
                    .padding(vertical = ArclightSpace.xxl)
                    .width(tabletWidth)
                    .clip(shape)
                    .background(colors.bgRaised)
                    .border(1.dp, colors.line, shape)
                    .padding(top = ArclightSpace.l),
                content = content,
            )
        }
    } else {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = skipsPartialExpansion),
            shape = RoundedCornerShape(topStart = ArclightRadius.xl, topEnd = ArclightRadius.xl),
            containerColor = colors.bgRaised,
            dragHandle = { WarmingDragHandle() },
        ) {
            OnEscape(onDismiss)
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WarmingDragHandle() {
    Box(Modifier.fillMaxWidth().warmingEdge(ArclightRadius.xl), contentAlignment = Alignment.Center) {
        BottomSheetDefaults.DragHandle()
    }
}

@Composable
private fun AnchoredCard(anchor: IntRect, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val colors = ArclightTheme.colors
    val window = LocalWindowLayout.current
    val density = LocalDensity.current
    val shape = RoundedCornerShape(ArclightRadius.xl)
    val shadowRoom = with(density) { AnchoredShadowRoom.roundToPx() }
    val gap = with(density) { ArclightSpace.s.roundToPx() }
    val edge = with(density) { ArclightSpace.l.roundToPx() }
    val maxHeight = with(density) { (window.height.roundToPx() - anchor.bottom - gap - edge * 2).coerceAtLeast(0).toDp() }
    val position = remember(anchor) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                val x = anchor.right + shadowRoom - popupContentSize.width
                return IntOffset(x.coerceAtLeast(edge - shadowRoom), anchor.bottom + gap - shadowRoom)
            }
        }
    }
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(
            Modifier
                .padding(AnchoredShadowRoom)
                .width(minOf(AnchoredCardWidth, window.width - ArclightSpace.l * 2))
                .heightIn(max = maxHeight)
                .shadow(ArclightSpace.l, shape)
                .clip(shape)
                .background(colors.bgRaised)
                .border(1.dp, colors.line, shape)
                .padding(top = ArclightSpace.l),
            content = content,
        )
    }
}

private val AnchoredCardWidth = 390.dp
private val AnchoredShadowRoom = 24.dp
