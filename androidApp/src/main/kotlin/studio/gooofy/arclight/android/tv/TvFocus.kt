package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.components.drawGlow
import studio.gooofy.arclight.ui.components.drawRoundRect
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val RingGap = 3.dp
private val RingWidth = 2.5.dp
private val GlowBlur = 12.dp
private const val GLOW_ALPHA = 0.45f

@Composable
fun Modifier.focusRing(isFocused: Boolean, radius: Dp): Modifier {
    if (!isFocused) return this
    val colors = ArclightTheme.colors
    return drawBehind {
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2)
        val gap = RingGap.toPx()
        val ring = gap + RingWidth.toPx()
        drawGlow(colors.accent.copy(alpha = GLOW_ALPHA), GlowBlur.toPx()) { drawRoundRect(Rect(Offset.Zero, size).inflate(ring), corner + ring, it) }
        fillAround(ring, corner, colors.ringMark)
        fillAround(gap, corner, colors.bg)
    }
}

private fun DrawScope.fillAround(spread: Float, corner: Float, color: Color) =
    drawRoundRect(color, Offset(-spread, -spread), Size(size.width + spread * 2, size.height + spread * 2), CornerRadius(corner + spread))

@Composable
fun TvPressable(
    onClick: () -> Unit,
    radius: Dp,
    modifier: Modifier = Modifier,
    container: Color = Color.Transparent,
    focusedContainer: Color = ArclightTheme.colors.accent,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.(isFocused: Boolean) -> Unit,
) {
    val interactions = remember { MutableInteractionSource() }
    var isFocused by remember { mutableStateOf(false) }
    Box(
        modifier
            .onFocusChanged { isFocused = it.isFocused }
            .focusRing(isFocused, radius)
            .clip(RoundedCornerShape(radius))
            .background(if (isFocused) focusedContainer else container)
            .combinedClickable(interactions, indication = null, enabled = enabled, role = Role.Button, onLongClick = onLongClick, onClick = onClick),
        contentAlignment,
    ) { content(isFocused) }
}

@Composable
fun TvPage(entry: FocusRequester, modifier: Modifier = Modifier, fallback: FocusRequester = entry, content: @Composable BoxScope.() -> Unit) {
    val enter = { entry.requestFocus() || fallback.requestFocus() }
    LaunchedEffect(entry) { enter() }
    Box(modifier.fillMaxSize().focusProperties { onEnter = { enter() } }.focusGroup(), content = content)
}

@Stable
class TvFocusMemory(key: String?) {
    var key by mutableStateOf(key)
    val entry = FocusRequester()

    companion object {
        val Saver = Saver<TvFocusMemory, String>(save = { it.key }, restore = ::TvFocusMemory)
    }
}

@Composable
fun rememberTvFocus(): TvFocusMemory = rememberSaveable(saver = TvFocusMemory.Saver) { TvFocusMemory(null) }

fun Modifier.remembered(memory: TvFocusMemory, key: String, isDefault: Boolean = false): Modifier =
    entersAt(memory.entry, memory.key?.let { it == key } ?: isDefault).onFocusChanged { if (it.isFocused) memory.key = key }

fun Modifier.forgets(memory: TvFocusMemory): Modifier = onFocusChanged { if (it.hasFocus) memory.key = null }

@Composable
fun rememberEntry(): FocusRequester = remember { FocusRequester() }

fun Modifier.entersAt(entry: FocusRequester, isEntry: Boolean = true): Modifier = if (isEntry) focusRequester(entry) else this
