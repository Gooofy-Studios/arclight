package studio.gooofy.arclight.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.library.presentation.HomeServerMenu
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val ButtonHeight = 38.dp

@Composable
internal fun HomeServerButton(menu: HomeServerMenu, onChoose: (String?) -> Unit) {
    OptionMenu(menu.options.map { MenuOption(it.sourceId, it.name) }, menu.chosen, onChoose) { open ->
        ServerPill(menu.label, open)
    }
}

@Composable
private fun ServerPill(label: String, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .height(ButtonHeight)
            .clip(CircleShape)
            .background(colors.glass)
            .border(1.dp, colors.line, CircleShape)
            .clickable(onClickLabel = "Choose a server", role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Server, contentDescription = null, tint = colors.accent, modifier = Modifier.size(16.dp))
        Text(label, style = ArclightTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(ArclightIcons.Down, contentDescription = null, tint = colors.muted, modifier = Modifier.size(14.dp))
    }
}
