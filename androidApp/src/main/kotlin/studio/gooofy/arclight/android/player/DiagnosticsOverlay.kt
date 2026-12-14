package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val LabelWidth = 84.dp

@Composable
fun DiagnosticsOverlay(rows: List<DiagnosticRow>, error: String?, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    val typography = ArclightTheme.typography
    val shape = RoundedCornerShape(ArclightRadius.l)
    SelectionContainer(modifier) {
        Column(
            Modifier
                .widthIn(max = 420.dp)
                .background(colors.glass, shape)
                .border(1.dp, colors.line, shape)
                .padding(ArclightSpace.s),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text("Playback info", style = typography.bodyStrong, color = colors.text)
            error?.let { Text(it, style = typography.secondary, color = colors.accent) }
            rows.forEach { DiagnosticLine(it) }
        }
    }
}

@Composable
private fun DiagnosticLine(row: DiagnosticRow) {
    Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        Text(row.label, Modifier.width(LabelWidth), style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted)
        Text(row.value, style = ArclightTheme.typography.caption.copy(fontFeatureSettings = "tnum"), color = ArclightTheme.colors.text)
    }
}
