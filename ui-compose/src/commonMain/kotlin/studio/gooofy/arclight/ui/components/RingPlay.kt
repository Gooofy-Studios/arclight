package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightColors
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

enum class RingMark { Play, Pause, Check, FaintCheck }

private const val FULL_CIRCLE = 360f
private const val TOP_OF_CIRCLE = -90f
private const val STROKE_RATIO = 0.045f
private val MinStroke = 2.5.dp
private val RingInset = 2.dp
private const val GLOW_RATIO = 0.03f
private const val RIM_GLOW_RATIO = 0.05f
private const val RIM_GLOW_ALPHA = 0.5f
private const val RIM_ALPHA = 0.3f
private const val CHECK_RATIO = 0.17f
private const val CHECK_STROKE_RATIO = 0.06f
private const val TRIANGLE_RATIO = 0.2f
private const val MARK_STROKE_RATIO = 0.03f
private val GoldEdgeGap = 3.dp
private val GoldEdgeWidth = 2.5.dp
private val GoldEdgeGlow = 4.dp
private const val DETAIL_ALPHA = 0.72f
private const val FAINT_MARK_ALPHA = 0.35f
private const val SWEEP_EDGE_GROWTH = 0.4f
private const val SWEEP_GLOW_LAYERS = 4
private val SweepGlowStep = 4.dp

@Composable
fun RingPlayButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = ArclightControl.iconButton,
    progress: Float = 0f,
    mark: RingMark = RingMark.Play,
    contentDescription: String = if (mark == RingMark.Play) "Play" else "Pause",
    sweep: RingSweep = rememberRingSweep(),
) {
    RingPlay(
        modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button) { sweep.run(onClick) }
            .semantics { this.contentDescription = contentDescription },
        maxOf(progress, sweep.value),
        mark,
    )
}

@Composable
fun RingPlay(modifier: Modifier = Modifier, progress: Float = 0f, mark: RingMark = RingMark.Play) {
    val colors = ArclightTheme.colors
    Canvas(modifier) { drawRing(colors, progress.coerceIn(0f, 1f), mark) }
}

@Composable
fun RingLabel(text: String, modifier: Modifier = Modifier, progress: Float = 0f, textStyle: TextStyle = ArclightTheme.typography.caption) {
    val colors = ArclightTheme.colors
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) { drawRing(colors, progress.coerceIn(0f, 1f), mark = null) }
        Text(text, style = textStyle.copy(fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum"), color = colors.ringMark)
    }
}

@Composable
fun PillPlayButton(
    onClick: () -> Unit,
    width: Dp,
    height: Dp,
    progress: Float,
    mark: RingMark,
    contentDescription: String = if (mark == RingMark.Play) "Play" else "Pause",
) {
    val colors = ArclightTheme.colors
    Box(Modifier.size(width, height)) {
        Canvas(Modifier.matchParentSize()) { drawPill(colors, progress.coerceIn(0f, 1f), mark) }
        Box(
            Modifier
                .matchParentSize()
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { this.contentDescription = contentDescription },
        )
    }
}

@Composable
fun GoldPlayButton(title: String, detail: String?, progress: Float, fillsWidth: Boolean = true, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    val sweep = rememberRingSweep()
    val interaction = remember { MutableInteractionSource() }
    Row(
        Modifier
            .then(if (fillsWidth) Modifier.fillMaxWidth() else Modifier)
            .progressEdge(colors, maxOf(progress, sweep.value).coerceIn(0f, 1f), sweep.value)
            .padding(GoldEdgeGap)
            .height(ArclightControl.button)
            .sweepGlow(colors.ringGlow, sweep.value)
            .pressGlitch(interaction)
            .clip(CircleShape)
            .background(colors.accent)
            .clickable(interaction, LocalIndication.current, role = Role.Button) { sweep.run(onClick) }
            .padding(horizontal = ArclightSpace.xl),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Play, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
        Text(title, style = ArclightTheme.typography.button, color = colors.onAccent)
        detail?.let {
            Text(it, style = ArclightTheme.typography.body, color = colors.onAccent, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.alpha(DETAIL_ALPHA))
        }
    }
}

private fun Modifier.progressEdge(colors: ArclightColors, progress: Float, sweep: Float): Modifier = drawBehind {
    val stroke = GoldEdgeWidth.toPx() * (1 + sweep * SWEEP_EDGE_GROWTH)
    val inset = stroke / 2
    val bounds = Rect(inset, inset, size.width - inset, size.height - inset)
    drawRoundRect(colors.ringTrack, bounds.topLeft, bounds.size, CornerRadius(bounds.height / 2), style = Stroke(stroke))
    if (progress > 0f) drawPillProgress(colors, bounds, stroke, progress, glow = GoldEdgeGlow.toPx() * (1 + sweep))
}

private fun Modifier.sweepGlow(glow: Color, sweep: Float): Modifier = drawBehind {
    if (sweep <= 0f) return@drawBehind
    for (layer in SWEEP_GLOW_LAYERS downTo 1) {
        val grow = SweepGlowStep.toPx() * layer * sweep
        drawRoundRect(glow.copy(alpha = glow.alpha * sweep / SWEEP_GLOW_LAYERS), Offset(-grow, -grow), Size(size.width + grow * 2, size.height + grow * 2), CornerRadius(size.height / 2 + grow))
    }
}

private fun DrawScope.drawRing(colors: ArclightColors, progress: Float, mark: RingMark?) {
    val diameter = size.minDimension
    val stroke = maxOf(MinStroke.toPx(), diameter * STROKE_RATIO)
    val radius = diameter / 2 - stroke - RingInset.toPx()
    drawCircle(colors.ringFill, radius)
    drawCircle(colors.ringTrack, radius, style = Stroke(stroke))
    if (progress > 0f) drawGlowingArc(colors, radius, stroke, progress, glow = diameter * GLOW_RATIO) else drawRim(colors, radius, stroke, glow = diameter * RIM_GLOW_RATIO)
    mark?.let { drawMark(colors, diameter, it) }
}

private fun DrawScope.drawRim(colors: ArclightColors, radius: Float, stroke: Float, glow: Float) {
    drawCircle(colors.ringGlow.copy(alpha = colors.ringGlow.alpha * RIM_GLOW_ALPHA), radius, style = Stroke(stroke + glow * 2))
    drawCircle(colors.ringArc.copy(alpha = RIM_ALPHA), radius, style = Stroke(stroke))
}

private fun DrawScope.drawGlowingArc(colors: ArclightColors, radius: Float, stroke: Float, progress: Float, glow: Float) {
    val topLeft = Offset(center.x - radius, center.y - radius)
    val arcSize = Size(radius * 2, radius * 2)
    drawGlowing(colors, stroke, glow) { color, width ->
        drawArc(color, TOP_OF_CIRCLE, FULL_CIRCLE * progress, false, topLeft, arcSize, style = Stroke(width, cap = StrokeCap.Round))
    }
}

private fun DrawScope.drawGlowing(colors: ArclightColors, stroke: Float, glow: Float, draw: DrawScope.(Color, Float) -> Unit) {
    listOf(stroke + glow * 2 to 0.45f, stroke + glow to 0.8f).forEach { (width, alpha) ->
        draw(colors.ringGlow.copy(alpha = colors.ringGlow.alpha * alpha), width)
    }
    draw(colors.ringArc, stroke)
}

private fun DrawScope.drawPill(colors: ArclightColors, progress: Float, mark: RingMark) {
    val stroke = maxOf(MinStroke.toPx(), size.height * STROKE_RATIO)
    val inset = stroke / 2
    val bounds = Rect(inset, inset, size.width - inset, size.height - inset)
    val corner = CornerRadius(bounds.height / 2)
    drawRoundRect(colors.ringFill, bounds.topLeft, bounds.size, corner)
    drawRoundRect(colors.ringTrack, bounds.topLeft, bounds.size, corner, style = Stroke(stroke))
    if (progress > 0f) drawPillProgress(colors, bounds, stroke, progress, glow = size.height * GLOW_RATIO)
    drawMark(colors, size.height, mark)
}

private fun DrawScope.drawPillProgress(colors: ArclightColors, bounds: Rect, stroke: Float, progress: Float, glow: Float) {
    val measure = PathMeasure().apply { setPath(pillOutlineFromTop(bounds), false) }
    val played = Path().apply { measure.getSegment(0f, measure.length * progress, this) }
    drawGlowing(colors, stroke, glow) { color, width -> drawPath(played, color, style = Stroke(width, cap = StrokeCap.Round)) }
}

private fun pillOutlineFromTop(bounds: Rect): Path = Path().apply {
    val radius = bounds.height / 2
    moveTo(bounds.center.x, bounds.top)
    lineTo(bounds.right - radius, bounds.top)
    arcTo(Rect(bounds.right - radius * 2, bounds.top, bounds.right, bounds.bottom), TOP_OF_CIRCLE, FULL_CIRCLE / 2, false)
    lineTo(bounds.left + radius, bounds.bottom)
    arcTo(Rect(bounds.left, bounds.top, bounds.left + radius * 2, bounds.bottom), -TOP_OF_CIRCLE, FULL_CIRCLE / 2, false)
    close()
}

private fun DrawScope.drawMark(colors: ArclightColors, diameter: Float, mark: RingMark) = when (mark) {
    RingMark.Play -> drawPlayTriangle(colors, diameter)
    RingMark.Pause -> drawPauseBars(colors, diameter)
    RingMark.Check -> drawCheck(colors, diameter)
    RingMark.FaintCheck -> drawCheck(colors, diameter, FAINT_MARK_ALPHA)
}

private fun DrawScope.drawCheck(colors: ArclightColors, diameter: Float, alpha: Float = 1f) {
    val half = diameter * CHECK_RATIO
    val path = Path().apply {
        moveTo(center.x - half, center.y)
        lineTo(center.x - half * 0.3f, center.y + half * 0.7f)
        lineTo(center.x + half, center.y - half * 0.65f)
    }
    drawPath(path, colors.ringMark.copy(alpha = alpha), style = Stroke(diameter * CHECK_STROKE_RATIO, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.drawPlayTriangle(colors: ArclightColors, diameter: Float) {
    val half = diameter * TRIANGLE_RATIO
    val path = Path().apply {
        moveTo(center.x - half * 0.7f, center.y - half)
        lineTo(center.x + half * 1.05f, center.y)
        lineTo(center.x - half * 0.7f, center.y + half)
        close()
    }
    drawPath(path, colors.ringMark)
    drawPath(path, colors.ringMark, style = Stroke(diameter * MARK_STROKE_RATIO, join = StrokeJoin.Round))
}

private fun DrawScope.drawPauseBars(colors: ArclightColors, diameter: Float) {
    val barSize = Size(diameter * 0.07f, diameter * 0.34f)
    val corner = CornerRadius(2.dp.toPx())
    listOf(0.39f, 0.54f).forEach { left ->
        drawRoundRect(colors.ringMark, Offset(center.x + diameter * (left - 0.5f), center.y - barSize.height / 2), barSize, corner)
    }
}
