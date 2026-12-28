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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.library.presentation.HomeCopy
import studio.gooofy.arclight.features.library.presentation.HomeServerMenu
import studio.gooofy.arclight.ui.components.CircleButton
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu
import studio.gooofy.arclight.ui.components.SelectableMenuItem
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val ButtonHeight = 38.dp

@Composable
internal fun HomeOutageButton(notice: String, onRetry: () -> Unit) {
    CircleButton(ArclightIcons.Alert, "$notice. ${HomeCopy.TRY_AGAIN}", onRetry, size = ButtonHeight, tint = ArclightTheme.colors.danger)
}

@Composable
internal fun HomeServerButton(menu: HomeServerMenu, outage: String? = null, onRetry: () -> Unit = {}, onChoose: (String?) -> Unit) {
    OptionMenu(
        menu.options.map { MenuOption(it.sourceId, it.name) },
        menu.chosen,
        onChoose,
        footer = { close -> if (outage != null) RetryItem { close(); onRetry() } },
    ) { open ->
        ServerPill(menu.label, outage, open)
    }
}

@Composable
private fun RetryItem(onClick: () -> Unit) {
    HorizontalDivider(color = ArclightTheme.colors.line)
    SelectableMenuItem(HomeCopy.TRY_AGAIN, isSelected = false, onClick = onClick)
}

@Composable
private fun ServerPill(label: String, outage: String?, onClick: () -> Unit) {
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
        Icon(
            if (outage == null) ArclightIcons.Server else ArclightIcons.Alert,
            contentDescription = outage,
            tint = if (outage == null) colors.accent else colors.danger,
            modifier = Modifier.size(16.dp),
        )
        Text(label, style = ArclightTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        Icon(ArclightIcons.Down, contentDescription = null, tint = colors.muted, modifier = Modifier.size(14.dp))
    }
}
