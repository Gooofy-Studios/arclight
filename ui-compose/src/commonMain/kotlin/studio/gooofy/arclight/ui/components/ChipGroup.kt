package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

data class Chip(val label: String, val isSelected: Boolean)

@Composable
fun ChipGroup(title: String, chips: List<Chip>, onToggle: (Int) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Text(title, style = ArclightTheme.typography.bodyStrong, color = ArclightTheme.colors.muted, modifier = Modifier.padding(start = ArclightSpace.xxs))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs), verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            chips.forEachIndexed { index, chip -> FilterChipLabel(chip.label, chip.isSelected) { onToggle(index) } }
        }
    }
}
