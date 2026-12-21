package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import studio.gooofy.arclight.features.profiles.presentation.PIN_LENGTH
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val KeySize = 76.dp
private val KeyRows = listOf(listOf(1, 2, 3), listOf(4, 5, 6), listOf(7, 8, 9))

private const val EMPTY_DOT_ALPHA = 0.27f

@Composable
fun PinPad(digits: Int, onDigit: (Int) -> Unit, onDelete: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(ArclightSpace.xxl)) {
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            repeat(PIN_LENGTH) { index ->
                val isFilled = index < digits
                Box(
                    Modifier.size(18.dp)
                        .bulbGlow(colors.accentBright, if (isFilled) 1f else 0f)
                        .background(if (isFilled) colors.ringMark else Color.Transparent, CircleShape)
                        .border(2.dp, if (isFilled) Color.Transparent else colors.text.copy(alpha = EMPTY_DOT_ALPHA), CircleShape),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            KeyRows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { row.forEach { Key(it, onDigit) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                Spacer(Modifier.size(KeySize))
                Key(0, onDigit)
                Box(Modifier.size(KeySize).clip(CircleShape).clickable(role = Role.Button, onClick = onDelete), contentAlignment = Alignment.Center) {
                    Icon(ArclightIcons.Backspace, contentDescription = "Delete", tint = colors.text, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

@Composable
private fun Key(digit: Int, onDigit: (Int) -> Unit) {
    val colors = ArclightTheme.colors
    Box(
        Modifier.size(KeySize)
            .clip(CircleShape)
            .background(colors.surface)
            .border(1.dp, colors.line, CircleShape)
            .clickable(role = Role.Button) { onDigit(digit) },
        contentAlignment = Alignment.Center,
    ) {
        Text("$digit", style = ArclightTheme.typography.largeTitle.copy(fontSize = 30.sp))
    }
}
