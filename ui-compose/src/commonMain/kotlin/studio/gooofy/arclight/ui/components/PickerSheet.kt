package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

data class PickerOption(val title: String, val isSelected: Boolean, val subtitle: String? = null, val icon: ImageVector? = null)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerSheet(title: String, options: List<PickerOption>, onDismiss: () -> Unit, onSelect: (Int) -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ArclightTheme.colors.bgRaised,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(ArclightSpace.l),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            Text(title, style = ArclightTheme.typography.title)
            ListCard {
                options.forEachIndexed { index, option ->
                    if (index > 0) ListDivider()
                    ListRow(
                        option.title,
                        subtitle = option.subtitle,
                        icon = option.icon,
                        showsChevron = false,
                        onClick = { onSelect(index) },
                        trailing = if (option.isSelected) ({ Icon(ArclightIcons.Check, null, Modifier.size(18.dp), tint = ArclightTheme.colors.accent) }) else null,
                    )
                }
            }
        }
    }
}
