package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

data class MenuOption<T>(val value: T, val label: String, val isEnabled: Boolean = true)

@Composable
fun <T> OptionMenu(
    options: List<MenuOption<T>>,
    selection: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    onExpandedChange: (Boolean) -> Unit = {},
    footer: @Composable (close: () -> Unit) -> Unit = {},
    anchor: @Composable (open: () -> Unit) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }
    fun setExpanded(expanded: Boolean) {
        isExpanded = expanded
        onExpandedChange(expanded)
    }
    Box(modifier) {
        anchor { setExpanded(true) }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { setExpanded(false) }, containerColor = ArclightTheme.colors.surface) {
            options.forEach { option ->
                SelectableMenuItem(option.label, isSelected = option.value == selection, isEnabled = option.isEnabled) {
                    setExpanded(false)
                    onSelect(option.value)
                }
            }
            footer { setExpanded(false) }
        }
    }
}

@Composable
fun SelectableMenuItem(label: String, isSelected: Boolean, isEnabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(
        text = {
            Text(
                label,
                style = if (isSelected) ArclightTheme.typography.bodyStrong else ArclightTheme.typography.body,
                color = if (isSelected) ArclightTheme.colors.accent else ArclightTheme.colors.text,
            )
        },
        enabled = isEnabled,
        trailingIcon = {
            if (isSelected) Icon(ArclightIcons.Check, contentDescription = null, tint = ArclightTheme.colors.accent, modifier = Modifier.size(20.dp))
        },
        onClick = onClick,
    )
}
