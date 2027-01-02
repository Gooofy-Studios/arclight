package studio.gooofy.arclight.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.playback.domain.FrameGuide
import studio.gooofy.arclight.features.playback.domain.PreviewBackground
import studio.gooofy.arclight.features.playback.domain.SubtitleStyle
import studio.gooofy.arclight.features.playback.presentation.subtitlePreviewCue
import studio.gooofy.arclight.ui.components.ColorSwatches
import studio.gooofy.arclight.ui.components.LocalWindowLayout
import studio.gooofy.arclight.ui.components.SettingsGroupFooter
import studio.gooofy.arclight.ui.components.SettingsGroupHeader
import studio.gooofy.arclight.ui.components.SubtitleInsets
import studio.gooofy.arclight.ui.components.bottomInset
import studio.gooofy.arclight.ui.components.SubtitleLayer
import studio.gooofy.arclight.ui.components.WindowTier
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val PreviewRadius = 24.dp
private val PreviewMaxWidth = 480.dp
private val WholeScreenGuideWidth = 1.5.dp
private val ScreenInset = ArclightSpace.s
private const val ACTUAL_SIZE_VISIBLE_HEIGHT = 0.5f

@Composable
fun SubtitlePreviews(
    style: SubtitleStyle,
    guides: Set<FrameGuide>,
    onToggle: (FrameGuide) -> Unit,
    scene: PreviewBackground,
    onScene: (PreviewBackground) -> Unit,
) {
    val screen = playerScreenShape()
    if (LocalWindowLayout.current.tier >= WindowTier.Medium) {
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.l)) {
            WholeScreenSection(style, screen, scene, onScene, guides, onToggle, Modifier.weight(1f))
            ActualSizeSection(style, screen, scene, onScene, matchesWholeScreen = true, Modifier.weight(1f))
        }
    } else {
        WholeScreenSection(style, screen, scene, onScene, guides, onToggle, Modifier)
        ActualSizeSection(style, screen, scene, onScene, matchesWholeScreen = false, Modifier)
    }
}

@Composable
fun SubtitleScreenPreview(style: SubtitleStyle, scene: PreviewBackground, modifier: Modifier = Modifier) {
    val screen = playerScreenShape()
    WholeScreen(style, screen, emptySet(), modifier.aspectRatio(screen.aspectRatio).background(Color(0xFF000000 or scene.rgb.toLong())))
}

@Composable
private fun WholeScreenSection(
    style: SubtitleStyle,
    screen: PlayerScreenShape,
    scene: PreviewBackground,
    onScene: (PreviewBackground) -> Unit,
    guides: Set<FrameGuide>,
    onToggle: (FrameGuide) -> Unit,
    modifier: Modifier,
) {
    PreviewSection("Full screen, scaled down", modifier = modifier) {
        PreviewFrame(scene, onScene) {
            WholeScreen(style, screen, guides, Modifier.screenArea(screen))
        }
        FrameGuideLegend(guides, onToggle)
    }
}

@Composable
private fun ActualSizeSection(
    style: SubtitleStyle,
    screen: PlayerScreenShape,
    scene: PreviewBackground,
    onScene: (PreviewBackground) -> Unit,
    matchesWholeScreen: Boolean,
    modifier: Modifier,
) {
    val area = if (matchesWholeScreen) Modifier.screenArea(screen) else Modifier.fillMaxWidth().height(screen.height * ACTUAL_SIZE_VISIBLE_HEIGHT)
    PreviewSection("Close-up, real size", footer = "Text appears at the same size as in the player on this device.", modifier = modifier) {
        PreviewFrame(scene, onScene) {
            Spacer(area)
            PlayerScreenCaptions(
                style,
                screen,
                SubtitleInsets.Resting,
                Modifier.matchParentSize().clipToBounds().wrapContentSize(Alignment.BottomCenter, unbounded = true).size(screen.width, screen.height),
            )
        }
    }
}

private fun Modifier.screenArea(screen: PlayerScreenShape) = fillMaxWidth().padding(ScreenInset).aspectRatio(screen.aspectRatio)

@Composable
private fun PreviewSection(header: String, footer: String? = null, modifier: Modifier, content: @Composable () -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        SettingsGroupHeader(header)
        content()
        footer?.let { SettingsGroupFooter(it) }
    }
}

@Composable
private fun PreviewFrame(scene: PreviewBackground, onScene: (PreviewBackground) -> Unit, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = PreviewMaxWidth)) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(PreviewRadius))
                .background(Color(0xFF000000 or scene.rgb.toLong())),
        ) { content() }
        PreviewBackgroundToggle(scene, onScene, Modifier.align(Alignment.TopEnd))
    }
}

@Composable
private fun WholeScreen(style: SubtitleStyle, screen: PlayerScreenShape, guides: Set<FrameGuide>, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val scale = maxWidth / screen.width
        val density = LocalDensity.current
        FrameGuideOutlines(guides, WholeScreenGuideWidth)
        CompositionLocalProvider(LocalDensity provides Density(density.density * scale, density.fontScale)) {
            PlayerScreenCaptions(style, screen, style.position.bottomInset(DpSize(screen.width, screen.height)), Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PlayerScreenCaptions(style: SubtitleStyle, screen: PlayerScreenShape, bottomInset: Dp, modifier: Modifier) {
    SubtitleLayer(
        listOf(subtitlePreviewCue),
        style,
        SubtitleInsets.Resting,
        bottomInset,
        modifier.padding(horizontal = screen.sideInset),
    )
}

@Composable
private fun FrameGuideOutlines(guides: Set<FrameGuide>, lineWidth: Dp) {
    Canvas(Modifier.fillMaxSize()) {
        val stroke = lineWidth.toPx()
        FrameGuide.entries.filter { it in guides }.forEach { guide ->
            val frame = guide.fittedIn(size.width.toDouble(), size.height.toDouble())
            val width = frame.width.toFloat() - stroke
            val height = frame.height.toFloat() - stroke
            drawRect(
                color = Color(0xFF000000 or guide.rgb.toLong()),
                topLeft = Offset((size.width - width) / 2, (size.height - height) / 2),
                size = Size(width, height),
                style = Stroke(stroke),
            )
        }
    }
}

@Composable
private fun FrameGuideLegend(selection: Set<FrameGuide>, onToggle: (FrameGuide) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth().wrapContentWidth().widthIn(max = PreviewMaxWidth).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
    ) {
        FrameGuide.entries.forEach { guide -> FrameGuideChip(guide, guide in selection) { onToggle(guide) } }
    }
}

@Composable
private fun FrameGuideChip(guide: FrameGuide, isOn: Boolean, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .alpha(if (isOn) 1f else 0.45f)
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.line, CircleShape)
            .toggleable(value = isOn, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = "${guide.label} frame" }
            .padding(horizontal = ArclightSpace.s, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 14.dp, height = 3.dp).background(Color(0xFF000000 or guide.rgb.toLong()), RoundedCornerShape(1.5.dp)))
        Text(
            guide.label,
            style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.SemiBold),
            color = if (isOn) colors.text else colors.muted,
        )
    }
}

@Composable
private fun PreviewBackgroundToggle(scene: PreviewBackground, onSelect: (PreviewBackground) -> Unit, modifier: Modifier) {
    Box(
        modifier
            .padding(ArclightSpace.s)
            .background(ArclightTheme.colors.surface.copy(alpha = 0.85f), CircleShape)
            .padding(ArclightSpace.xxs),
    ) {
        ColorSwatches(PreviewBackground.entries, scene, { it.rgb }, { it.label }, onSelect)
    }
}


private class PlayerScreenShape(val width: Dp, val height: Dp, val sideInset: Dp) {
    val aspectRatio: Float get() = width / height
}

@Composable
private fun playerScreenShape(): PlayerScreenShape {
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    val cutout = WindowInsets.displayCutout
    return with(density) {
        val isPortrait = window.height > window.width
        val sideInset = if (isPortrait) cutout.getTop(this) else maxOf(cutout.getLeft(this, LayoutDirection.Ltr), cutout.getRight(this, LayoutDirection.Ltr))
        PlayerScreenShape(maxOf(window.width, window.height).toDp(), minOf(window.width, window.height).toDp(), sideInset.toDp())
    }
}
