package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private const val BACKGROUND_ALPHA = 0.6f
private val rowStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = Color.White)

@Composable
fun DiagnosticsOverlay(rows: List<DiagnosticRow>, error: String?, modifier: Modifier = Modifier) {
    SelectionContainer(modifier) {
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .background(Color.Black.copy(alpha = BACKGROUND_ALPHA), RoundedCornerShape(8.dp))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            error?.let { Text(it, style = rowStyle.copy(color = Color.Red)) }
            rows.forEach { row ->
                Text(
                    buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${row.label}: ") }
                        append(row.value)
                    },
                    style = rowStyle,
                )
            }
        }
    }
}
