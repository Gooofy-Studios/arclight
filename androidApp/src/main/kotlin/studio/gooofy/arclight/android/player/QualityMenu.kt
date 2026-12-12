package studio.gooofy.arclight.android.player

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import studio.gooofy.arclight.core.player.QualityOption

@Composable
fun QualityMenu(
    qualities: List<QualityOption>,
    selected: QualityOption,
    onSelect: (QualityOption) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isExpanded by remember { mutableStateOf(false) }
    Box(modifier) {
        TextButton(onClick = { isExpanded = true }) { Text(selected.label, color = Color.White) }
        DropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }) {
            qualities.forEach { quality ->
                DropdownMenuItem(
                    text = { Text(if (quality == selected) "✓ ${quality.label}" else quality.label) },
                    onClick = {
                        isExpanded = false
                        onSelect(quality)
                    },
                )
            }
        }
    }
}
