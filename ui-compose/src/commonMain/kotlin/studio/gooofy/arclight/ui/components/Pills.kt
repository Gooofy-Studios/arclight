package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val ChipShape = RoundedCornerShape(6.dp)
private const val CHIP_EDGE_ALPHA = 0.6f
private const val CHIP_FILL_ALPHA = 0.1f
private const val CHIP_GLOW_ALPHA = 0.2f

@Composable
fun Pills(labels: List<String>, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEach { label ->
            Text(
                label.uppercase(),
                style = ArclightTheme.typography.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.06.em),
                color = colors.accent,
                modifier = Modifier
                    .shadow(10.dp, ChipShape, ambientColor = colors.accent, spotColor = colors.accent.copy(alpha = CHIP_GLOW_ALPHA))
                    .clip(ChipShape)
                    .background(colors.accent.copy(alpha = CHIP_FILL_ALPHA))
                    .border(1.dp, colors.accent.copy(alpha = CHIP_EDGE_ALPHA), ChipShape)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}
