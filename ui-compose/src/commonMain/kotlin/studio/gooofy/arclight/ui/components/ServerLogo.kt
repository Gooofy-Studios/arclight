package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.SourceKind

@Composable
fun ServerLogo(kind: SourceKind, size: Dp = 38.dp) {
    Canvas(Modifier.size(size)) {
        scale(this.size.minDimension / VIEWBOX_SIZE, pivot = Offset.Zero) {
            when (kind) {
                SourceKind.Emby -> drawEmby()
                SourceKind.Jellyfin -> drawPath(JellyfinMark, JellyfinGradient)
                SourceKind.Plex -> drawPlex()
            }
        }
    }
}

private fun DrawScope.drawEmby() {
    drawPath(EmbyMark, EmbyGreen)
    drawPath(EmbyPlay, Color.White)
}

private fun DrawScope.drawPlex() {
    drawRoundRect(PlexAmber, size = Size(VIEWBOX_SIZE, VIEWBOX_SIZE), cornerRadius = CornerRadius(7.33f))
    drawPath(PlexChevron, Color.White)
}

private const val VIEWBOX_SIZE = 24f
private val EmbyGreen = Color(0xFF52B54B)
private val EmbyMark = PathParser().parsePathString("M11.041 0c-.007 0-1.456 1.43-3.219 3.176L4.615 6.352l.512.513.512.512-2.819 2.791L0 12.961l1.83 1.848c1.006 1.016 2.438 2.46 3.182 3.209l1.351 1.359.508-.496c.28-.273.515-.498.524-.498.008 0 1.266 1.264 2.794 2.808L12.97 24l.187-.182c.23-.225 5.007-4.95 5.717-5.656l.52-.516-.502-.513c-.276-.282-.5-.52-.496-.53.003-.009 1.264-1.26 2.802-2.783 1.538-1.522 2.8-2.776 2.803-2.785.005-.012-3.617-3.684-6.107-6.193L17.65 4.6l-.505.505c-.279.278-.517.501-.53.497-.013-.005-1.27-1.267-2.793-2.805A449.655 449.655 0 0011.041 0zM9.223 7.367c.091.038 7.951 4.608 7.957 4.627.003.013-1.781 1.056-3.965 2.32a999.898 999.898 0 01-3.996 2.307c-.019.006-.026-1.266-.026-4.629 0-3.7.007-4.634.03-4.625Z").toPath()
private val EmbyPlay = PathParser().parsePathString("M9.223 7.367c.091.038 7.951 4.608 7.957 4.627.003.013-1.781 1.056-3.965 2.32a999.898 999.898 0 01-3.996 2.307c-.019.006-.026-1.266-.026-4.629 0-3.7.007-4.634.03-4.625Z").toPath()
private val JellyfinGradient = Brush.linearGradient(listOf(Color(0xFFAA5CC3), Color(0xFF00A4DC)), start = Offset(3f, 9f), end = Offset(21f, 19f))
private val JellyfinMark = PathParser().parsePathString("M12 .002C8.826.002-1.398 18.537.16 21.666c1.56 3.129 22.14 3.094 23.682 0C25.384 18.573 15.177 0 12 0zm7.76 18.949c-1.008 2.028-14.493 2.05-15.514 0C3.224 16.9 9.92 4.755 12.003 4.755c2.081 0 8.77 12.166 7.759 14.196zM12 9.198c-1.054 0-4.446 6.15-3.93 7.189.518 1.04 7.348 1.027 7.86 0 .511-1.027-2.874-7.19-3.93-7.19z").toPath()
private val PlexAmber = Color(0xFFE5A00D)
private val PlexChevron = PathParser().parsePathString("M11.65 5.5H8.18L12.02 12l-3.84 6.5h3.47L15.49 12z").toPath()
