package studio.gooofy.arclight.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import studio.gooofy.arclight.features.settings.domain.AppearanceSettings

val LocalAppearance = staticCompositionLocalOf { AppearanceSettings() }

private val BackdropBlur = 26.dp

@Composable
fun Backdrop(imageUrl: String?, modifier: Modifier = Modifier, alpha: Float = 1f, fadesLeading: Boolean = false, bottomAlpha: Float = 0f, blurs: Boolean = LocalAppearance.current.blursBackdrops) {
    val blur = if (blurs) Modifier.blur(BackdropBlur, BlurredEdgeTreatment.Rectangle) else Modifier
    AsyncImage(
        imageUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen, alpha = alpha)
            .drawWithContent {
                drawContent()
                if (bottomAlpha < 1f) drawRect(Brush.verticalGradient(0f to Color.Black, 0.45f to Color.Black, 1f to Color.Black.copy(alpha = bottomAlpha)), blendMode = BlendMode.DstIn)
                if (fadesLeading) drawRect(leadingFade, blendMode = BlendMode.DstIn)
            }
            .then(blur),
    )
}

private val leadingFade = Brush.horizontalGradient(
    0f to Color.Black.copy(alpha = 0.12f),
    0.4f to Color.Black.copy(alpha = 0.28f),
    0.65f to Color.Black.copy(alpha = 0.5f),
    0.9f to Color.Black.copy(alpha = 0.95f),
    1f to Color.Black,
)
