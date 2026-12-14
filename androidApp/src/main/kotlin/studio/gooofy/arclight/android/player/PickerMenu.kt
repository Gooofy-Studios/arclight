package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector

data class MenuOption<T>(val value: T, val label: String, val isEnabled: Boolean = true)

@Composable
fun <T> PickerMenu(
    title: String,
    icon: ImageVector,
    options: List<MenuOption<T>>,
    selection: T,
    onSelect: (T) -> Unit,
    onOpenChange: (Boolean) -> Unit,
) {
    var isExpanded by remember { mutableStateOf(false) }
    fun setExpanded(expanded: Boolean) {
        isExpanded = expanded
        onOpenChange(expanded)
    }
    Box {
        IconButton(onClick = { setExpanded(true) }) { Icon(icon, contentDescription = title) }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { setExpanded(false) }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    enabled = option.isEnabled,
                    leadingIcon = { if (option.value == selection) Icon(Icons.Filled.Check, contentDescription = null) },
                    onClick = {
                        setExpanded(false)
                        onSelect(option.value)
                    },
                )
            }
        }
    }
}
