package studio.gooofy.arclight.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private const val ICON_GRID = 24f

internal fun arclightIcon(name: String, paths: ArclightIconBuilder.() -> Unit): ImageVector =
    ArclightIconBuilder(name).apply(paths).build()

internal class ArclightIconBuilder(name: String) {
    private val builder = ImageVector.Builder(name, ICON_GRID.dp, ICON_GRID.dp, ICON_GRID, ICON_GRID)
    private val ink = SolidColor(Color.Black)

    fun path(
        data: String,
        filled: Boolean = false,
        strokeWidth: Float = 0f,
        cap: StrokeCap = StrokeCap.Butt,
        join: StrokeJoin = StrokeJoin.Miter,
    ) {
        builder.addPath(
            pathData = addPathNodes(data),
            fill = ink.takeIf { filled },
            stroke = ink.takeIf { strokeWidth > 0f },
            strokeLineWidth = strokeWidth,
            strokeLineCap = cap,
            strokeLineJoin = join,
        )
    }

    fun build(): ImageVector = builder.build()
}
