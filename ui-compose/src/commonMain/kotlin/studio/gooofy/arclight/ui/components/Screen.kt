package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.width
import studio.gooofy.arclight.ui.theme.ArclightControl
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val GlowHeight = 520.dp

@Composable
fun DenBackground(modifier: Modifier = Modifier, showsAmbient: Boolean = false, content: @Composable BoxScope.() -> Unit) {
    val colors = ArclightTheme.colors
    if (LocalIsInSettingsPane.current) {
        Box(modifier.fillMaxSize().background(colors.surface), content = content)
        return
    }
    Box(
        modifier
            .fillMaxSize()
            .background(colors.bg)
            .drawBehind {
                val glow = Brush.radialGradient(
                    listOf(colors.bgRaised, Color.Transparent),
                    center = Offset(size.width / 2, 0f),
                    radius = maxOf(size.width * 0.8f, GlowHeight.toPx()),
                )
                drawRect(glow)
            },
    ) {
        if (showsAmbient) AmbientTop()
        content()
    }
}

@Composable
fun LargeTitle(
    text: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    inset: Dp = ArclightSpace.xl,
) {
    Row(modifier.fillMaxWidth().padding(horizontal = inset), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s), verticalAlignment = Alignment.Bottom) {
        Text(text, style = ArclightTheme.typography.largeTitle, modifier = Modifier.weight(1f, fill = false))
        detail?.let { Text(it, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted, modifier = Modifier.padding(bottom = 5.dp)) }
    }
}

@Composable
fun BackBarScreen(
    onBack: () -> Unit,
    contentPadding: PaddingValues,
    title: String? = null,
    action: TitleAction? = null,
    inset: Dp = ArclightSpace.xl,
    content: @Composable (PaddingValues) -> Unit,
) {
    val top = contentPadding.calculateTopPadding()
    val showsBackButton = LocalShowsBackButton.current
    if (!showsBackButton && title == null && action == null) return content(contentPadding)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().fadesUnderBackBar(top)) { content(contentPadding.withTop(top + BackBarHeight)) }
        BackBar(onBack.takeIf { showsBackButton }, title, action, Modifier.padding(top = top + ArclightSpace.xs).padding(horizontal = inset))
    }
}

@Composable
private fun BackBar(onBack: (() -> Unit)?, title: String?, action: TitleAction?, modifier: Modifier) {
    Box(modifier.fillMaxWidth().heightIn(min = ArclightControl.iconButton), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            onBack?.let { BackButtons(it) }
            Spacer(Modifier.weight(1f))
            action?.let {
                Text(
                    it.label,
                    style = ArclightTheme.typography.bodyStrong,
                    color = ArclightTheme.colors.accent,
                    modifier = Modifier.clickable(role = Role.Button, onClick = it.onClick),
                )
            }
        }
        title?.let {
            Text(
                it,
                style = ArclightTheme.typography.bodyStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = (if (onBack == null) ArclightControl.iconButton else backButtonsWidth) + ArclightSpace.xs),
            )
        }
    }
}

private val BackBarHeight = ArclightSpace.xs + ArclightControl.iconButton + ArclightSpace.s

fun Modifier.fadesUnderBackBar(barTop: Dp): Modifier =
    fadesTopEdge(barTop + ArclightControl.iconButton / 2, barTop + BackBarHeight)

private val SectionBoltHeight = 13.dp
private val SectionBoltGap = 10.dp
private val SectionFilamentWidth = 64.dp

@Composable
fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
    inset: Dp = ArclightSpace.xl,
    action: (@Composable () -> Unit)? = null,
) {
    Column(modifier.fillMaxWidth().padding(horizontal = inset)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArclightMark(height = SectionBoltHeight)
            Spacer(Modifier.width(SectionBoltGap))
            Text(text, style = ArclightTheme.typography.section, modifier = Modifier.weight(1f))
            action?.let { Box(Modifier.padding(start = ArclightSpace.s)) { it() } }
        }
        Filament(
            1f,
            Modifier.padding(start = ArclightMarkWidth(SectionBoltHeight) + SectionBoltGap, top = ArclightSpace.xs).width(SectionFilamentWidth),
            thickness = 2.dp,
        )
    }
}

@Composable
fun TextLink(label: String, onClick: () -> Unit) {
    Text(
        label,
        style = ArclightTheme.typography.bodyStrong,
        color = ArclightTheme.colors.accent,
        maxLines = 1,
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}

@Composable
fun PaddingValues.withTop(top: Dp): PaddingValues {
    val direction = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(direction),
        end = calculateEndPadding(direction),
        top = top,
        bottom = calculateBottomPadding(),
    )
}

fun PaddingValues.withHorizontal(horizontal: Dp): PaddingValues = PaddingValues(
    start = horizontal,
    end = horizontal,
    top = calculateTopPadding(),
    bottom = calculateBottomPadding(),
)
