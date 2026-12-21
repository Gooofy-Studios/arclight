package studio.gooofy.arclight.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import studio.gooofy.arclight.ui.components.Backdrop
import studio.gooofy.arclight.ui.components.ResolvingImage
import studio.gooofy.arclight.ui.theme.ArclightSpace

private const val HERO_SCREEN_SHARE = 0.6f
private val HeroOverlap = 40.dp
private val heroFade = Brush.verticalGradient(0f to Color.Black, 0.55f to Color.Black, 1f to Color.Transparent)

@Composable
internal fun DetailHeroScroll(
    imageUrl: String?,
    contentPadding: PaddingValues,
    showsWholeImage: Boolean = false,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = maxHeight * HERO_SCREEN_SHARE
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState(), overscrollEffect = null).padding(bottom = contentPadding.calculateBottomPadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DetailHero(imageUrl, heroHeight, showsWholeImage)
            Column(Modifier.fillMaxWidth().overlapUp(HeroOverlap), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        }
        Row(
            Modifier.fillMaxWidth().padding(top = contentPadding.calculateTopPadding()).padding(horizontal = ArclightSpace.l),
            horizontalArrangement = Arrangement.SpaceBetween,
            content = buttons,
        )
    }
}

@Composable
private fun DetailHero(imageUrl: String?, height: Dp, showsWholeImage: Boolean) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(heroFade, blendMode = BlendMode.DstIn)
            },
    ) {
        if (showsWholeImage) {
            Backdrop(imageUrl, Modifier.fillMaxSize(), fades = false, alwaysBlurs = true)
            AsyncImage(imageUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            ResolvingImage(imageUrl, contentDescription = null, Modifier.fillMaxSize())
        }
    }
}

private fun Modifier.overlapUp(distance: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = distance.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}
