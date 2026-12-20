package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.library.domain.TextMatch
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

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
