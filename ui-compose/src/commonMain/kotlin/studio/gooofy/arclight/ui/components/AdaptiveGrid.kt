package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp

@Composable
fun AdaptiveGrid(minWidth: Dp, spacing: Dp, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        val columns = ((maxWidth + spacing) / (minWidth + spacing)).toInt().coerceAtLeast(1)
        Layout(content) { measurables, constraints ->
            val gap = spacing.roundToPx()
            val cellWidth = (constraints.maxWidth - gap * (columns - 1)) / columns
            val placeables = measurables.map { it.measure(Constraints.fixedWidth(cellWidth)) }
            val rowHeights = placeables.chunked(columns).map { row -> row.maxOf { it.height } }
            val height = rowHeights.sum() + gap * (rowHeights.size - 1).coerceAtLeast(0)
            layout(constraints.maxWidth, height) {
                var y = 0
                placeables.chunked(columns).forEachIndexed { row, cells ->
                    cells.forEachIndexed { column, cell -> cell.place(column * (cellWidth + gap), y) }
                    y += rowHeights[row] + gap
                }
            }
        }
    }
}
