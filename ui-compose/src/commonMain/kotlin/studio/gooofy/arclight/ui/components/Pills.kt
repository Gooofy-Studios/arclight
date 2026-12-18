package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun Pills(labels: List<String>, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { index, label ->
            val isFilled = index == 0
            Text(
                label,
                style = ArclightTheme.typography.caption,
                color = if (isFilled) colors.onAccent else colors.accent,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (isFilled) colors.accent else Color.Transparent)
                    .border(1.5.dp, colors.accent, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}
