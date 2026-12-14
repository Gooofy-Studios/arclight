package studio.gooofy.arclight.android.player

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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

data class MenuOption<T>(val value: T, val label: String, val isEnabled: Boolean = true)

@Composable
fun <T> PickerMenu(
    title: String,
    icon: ImageVector,
    options: List<MenuOption<T>>,
    selection: T,
    onSelect: (T) -> Unit,
    onOpenChange: (Boolean) -> Unit,
    isActive: Boolean = false,
) {
    var isExpanded by remember { mutableStateOf(false) }
    fun setExpanded(expanded: Boolean) {
        isExpanded = expanded
        onOpenChange(expanded)
    }
    Box {
        PlayerChip(icon, title, isActive = isActive) { setExpanded(true) }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { setExpanded(false) }, containerColor = ArclightTheme.colors.surface) {
            options.forEach { option ->
                val isSelected = option.value == selection
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label,
                            style = if (isSelected) ArclightTheme.typography.bodyStrong else ArclightTheme.typography.body,
                            color = if (isSelected) ArclightTheme.colors.accent else ArclightTheme.colors.text,
                        )
                    },
                    enabled = option.isEnabled,
                    trailingIcon = {
                        if (isSelected) Icon(ArclightIcons.Check, contentDescription = null, tint = ArclightTheme.colors.accent, modifier = Modifier.size(20.dp))
                    },
                    onClick = {
                        setExpanded(false)
                        onSelect(option.value)
                    },
                )
            }
        }
    }
}
