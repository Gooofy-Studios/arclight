package studio.gooofy.arclight.android.player

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import studio.gooofy.arclight.ui.components.MenuOption
import studio.gooofy.arclight.ui.components.OptionMenu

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
    OptionMenu(options, selection, onSelect, onExpandedChange = onOpenChange) { open ->
        PlayerChip(icon, title, isActive = isActive, onClick = open)
    }
}
