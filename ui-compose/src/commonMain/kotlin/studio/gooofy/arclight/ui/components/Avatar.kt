package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val INITIAL_SCALE = 0.42f

@Composable
fun Avatar(name: String, modifier: Modifier = Modifier, size: Dp = 38.dp) {
    val colors = ArclightTheme.colors
    Box(modifier.size(size).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
        Text(
            name.take(1).uppercase(),
            style = ArclightTheme.typography.section.copy(fontSize = (size.value * INITIAL_SCALE).sp, lineHeight = size.value.sp),
            color = colors.onAccent,
        )
    }
}
