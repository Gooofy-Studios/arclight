package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val ICON_TILE_ALPHA = 0.16f

@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = RoundedCornerShape(ArclightRadius.l)
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ArclightTheme.colors.surface)
            .border(1.dp, ArclightTheme.colors.line, shape),
        content = content,
    )
}

@Composable
fun ListDivider() {
    Box(Modifier.fillMaxWidth().height(1.dp).background(ArclightTheme.colors.line))
}

@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    value: String? = null,
    showsChevron: Boolean = true,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = icon?.let { { IconTile(it) } },
    trailing: (@Composable RowScope.() -> Unit)? = null,
    titleColor: Color = Color.Unspecified,
) {
    val colors = ArclightTheme.colors
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = ArclightSpace.l, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f)) {
            Text(title, style = ArclightTheme.typography.bodyStrong, color = titleColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted, maxLines = 3) }
        }
        value?.let { Text(it, style = ArclightTheme.typography.body, color = colors.muted, textAlign = TextAlign.End) }
        trailing?.invoke(this)
        if (showsChevron && onClick != null) {
            Icon(ArclightIcons.Chev, contentDescription = null, tint = colors.muted, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
fun IconTile(icon: ImageVector) {
    val accent = ArclightTheme.colors.accent
    Box(
        Modifier.size(32.dp).clip(RoundedCornerShape(10.dp)).background(accent.copy(alpha = ICON_TILE_ALPHA)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
    }
}
