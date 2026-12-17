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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

data class PickerOption(
    val title: String,
    val isSelected: Boolean,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val isEnabled: Boolean = true,
)

@Composable
fun PickerSheet(title: String, options: List<PickerOption>, onDismiss: () -> Unit, message: String? = null, onSelect: (Int) -> Unit) {
    DenSheet(title, onDismiss, message) {
        ListCard {
            options.forEachIndexed { index, option ->
                if (index > 0) ListDivider()
                ListRow(
                    option.title,
                    subtitle = option.subtitle,
                    icon = option.icon,
                    showsChevron = false,
                    modifier = Modifier.alpha(if (option.isEnabled) 1f else DISABLED_ALPHA),
                    onClick = { if (option.isEnabled) onSelect(index) },
                    trailing = if (option.isSelected) ({ Icon(ArclightIcons.Check, null, Modifier.size(18.dp), tint = ArclightTheme.colors.accent) }) else null,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DenSheet(title: String, onDismiss: () -> Unit, message: String? = null, content: @Composable () -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = ArclightTheme.colors.bgRaised,
    ) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(ArclightSpace.l),
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xl),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
                Text(title, style = ArclightTheme.typography.title)
                message?.let { Text(it, style = ArclightTheme.typography.body, color = ArclightTheme.colors.muted) }
            }
            content()
        }
    }
}

private const val DISABLED_ALPHA = 0.45f
