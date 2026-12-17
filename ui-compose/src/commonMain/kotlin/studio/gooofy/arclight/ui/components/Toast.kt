package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun Toast(
    icon: ImageVector?,
    text: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
) {
    val colors = ArclightTheme.colors
    Row(
        modifier
            .padding(horizontal = ArclightSpace.l)
            .shadow(15.dp, CircleShape, spotColor = colors.shadow)
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.line, CircleShape)
            .padding(start = ArclightSpace.l, end = ArclightSpace.m, top = ArclightSpace.s, bottom = ArclightSpace.s),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp)) }
        Text(text, style = ArclightTheme.typography.bodyStrong, color = colors.text, maxLines = 1)
        actionLabel?.let {
            Text(
                it,
                style = ArclightTheme.typography.bodyStrong,
                color = colors.accent,
                modifier = Modifier.clip(CircleShape).clickable(onClick = onAction).padding(horizontal = ArclightSpace.xxs),
            )
        }
    }
}
