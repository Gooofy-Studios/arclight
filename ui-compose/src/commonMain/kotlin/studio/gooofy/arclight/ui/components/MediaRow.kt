package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.library.domain.TextMatch
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val FULL_CIRCLE = 360f
private const val TOP_OF_CIRCLE = -90f

@Composable
fun MediaRow(
    title: String,
    subtitle: String?,
    imageUrl: String?,
    imageWidth: Dp,
    imageRatio: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCard: Boolean = false,
    titleColor: Color = ArclightTheme.colors.text,
    titleMatch: TextMatch? = null,
    imageRadius: Dp = 15.dp,
    onLongClick: ((PressAnchor) -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val colors = ArclightTheme.colors
    val anchor = rememberPressAnchor()
    val shape = RoundedCornerShape(ArclightRadius.l)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (isCard) Modifier.background(colors.surface).border(1.dp, colors.line, shape) else Modifier)
            .pressable(anchor, onClick, onLongClick)
            .padding(if (isCard) 9.dp else 0.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(imageUrl, title, Modifier.size(imageWidth, imageWidth / imageRatio), radius = imageRadius, anchor = anchor)
        Column(Modifier.weight(1f)) {
            Text(highlighted(title, titleMatch, titleColor), style = ArclightTheme.typography.bodyStrong, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted, maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        trailing()
    }
}

@Composable
fun PlayButton(onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = ArclightControl.iconButton, progress: Float? = null, isProminent: Boolean = false) {
    val colors = ArclightTheme.colors
    val ringWidth = 3.dp
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        progress?.let { fraction ->
            Canvas(Modifier.fillMaxSize()) {
                val stroke = ringWidth.toPx()
                drawCircle(Color.Black.copy(alpha = 0.35f), style = Stroke(stroke))
                drawArc(colors.accent, TOP_OF_CIRCLE, FULL_CIRCLE * fraction, useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
        val inner = if (progress != null) size - ringWidth * 4 else size
        Box(
            Modifier
                .size(inner)
                .clip(CircleShape)
                .background(if (isProminent) colors.accent else colors.raised)
                .clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Icon(ArclightIcons.Play, contentDescription = "Play", tint = if (isProminent) colors.onAccent else colors.accent, modifier = Modifier.size(inner * 0.4f))
        }
    }
}

@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    message: String?,
    modifier: Modifier = Modifier,
    actionTitle: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = ArclightTheme.colors
    Column(modifier.fillMaxWidth().padding(horizontal = ArclightSpace.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(84.dp).background(colors.surface, RoundedCornerShape(ArclightRadius.xl)).border(1.dp, colors.line, RoundedCornerShape(ArclightRadius.xl)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = colors.accent, modifier = Modifier.size(32.dp))
        }
        Text(title, style = ArclightTheme.typography.title, textAlign = TextAlign.Center, modifier = Modifier.padding(top = ArclightSpace.xl))
        message?.let {
            Text(it, style = ArclightTheme.typography.body, color = colors.muted, textAlign = TextAlign.Center, modifier = Modifier.padding(top = ArclightSpace.s))
        }
        actionTitle?.let { ArclightButton(it, onClick = onAction, modifier = Modifier.padding(top = ArclightSpace.xl)) }
    }
}
