package studio.gooofy.arclight.ui

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import studio.gooofy.arclight.ui.components.Backdrop
import studio.gooofy.arclight.ui.components.ResolvingImage
import studio.gooofy.arclight.ui.components.backButtonsWidth
import studio.gooofy.arclight.ui.theme.ArclightControl
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private class HeroShape(val screenShare: Float, val contentStart: Float, fadeStart: Float, fadeEnd: Float) {
    val fade = Brush.verticalGradient(0f to Color.Black, fadeStart to Color.Black, fadeEnd to Color.Transparent)
}

private val PosterHero = HeroShape(screenShare = 0.66f, contentStart = 0.8f, fadeStart = 0.46f, fadeEnd = 0.74f)
private val StillHero = HeroShape(screenShare = 0.6f, contentStart = 0.92f, fadeStart = 0.55f, fadeEnd = 1f)
private val TopShadeDepth = 40.dp
private const val TOP_SHADE_ALPHA = 0.75f

@Composable
internal fun DetailHeroScroll(
    title: String,
    imageUrl: String?,
    largeImageUrl: String?,
    contentPadding: PaddingValues,
    showsWholeImage: Boolean = false,
    buttons: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = if (showsWholeImage) StillHero else PosterHero
    val scrollState = rememberScrollState()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heroHeight = maxHeight * shape.screenShare
        val contentTop = heroHeight * shape.contentStart
        val barHeight = contentPadding.calculateTopPadding() + ArclightControl.iconButton
        val collapseAt = with(LocalDensity.current) { (contentTop - barHeight).roundToPx() }
        val isCollapsed by remember(collapseAt) { derivedStateOf { scrollState.value > collapseAt } }
        Column(
            Modifier.fillMaxSize().verticalScroll(scrollState, overscrollEffect = null).padding(bottom = contentPadding.calculateBottomPadding()),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            DetailHero(imageUrl, largeImageUrl, heroHeight, shape, showsWholeImage, contentPadding.calculateTopPadding() + TopShadeDepth, labelsMissing = title.isNotEmpty())
            Column(Modifier.fillMaxWidth().overlapUp(heroHeight - contentTop), horizontalAlignment = Alignment.CenterHorizontally, content = content)
        }
        HeroBar(title, isCollapsed, contentPadding.calculateTopPadding(), buttons = buttons)
    }
}

@Composable
internal fun HeroBar(title: String, isCollapsed: Boolean, topPadding: Dp, inset: Dp = ArclightSpace.l, buttons: @Composable RowScope.() -> Unit) {
    val shown by animateFloatAsState(if (isCollapsed) 1f else 0f)
    val bg = ArclightTheme.colors.bg
    Box(
        Modifier.fillMaxWidth().drawBehind {
            val height = size.height + ArclightSpace.xl.toPx()
            drawRect(Brush.verticalGradient(0.75f to bg, 1f to bg.copy(alpha = 0f), endY = height), size = size.copy(height = height), alpha = shown)
        }.padding(top = topPadding).padding(horizontal = inset),
        contentAlignment = Alignment.Center,
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, content = buttons)
        if (shown > 0f) {
            Text(
                title,
                style = ArclightTheme.typography.bodyStrong,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = backButtonsWidth + ArclightSpace.s, end = ArclightControl.iconButton + ArclightSpace.s).graphicsLayer { alpha = shown },
            )
        }
    }
}

@Composable
private fun DetailHero(imageUrl: String?, largeImageUrl: String?, height: Dp, shape: HeroShape, showsWholeImage: Boolean, topShade: Dp, labelsMissing: Boolean) {
    val bg = ArclightTheme.colors.bg
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(listOf(bg.copy(alpha = TOP_SHADE_ALPHA), bg.copy(alpha = 0f)), endY = topShade.toPx()))
                drawRect(shape.fade, blendMode = BlendMode.DstIn)
            },
    ) {
        if (showsWholeImage) {
            Backdrop(imageUrl, Modifier.fillMaxSize(), bottomAlpha = 1f, blurs = true)
            AsyncImage(imageUrl, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        } else {
            ResolvingImage(imageUrl, contentDescription = null, Modifier.fillMaxSize(), alignment = Alignment.TopCenter, labelsMissing = labelsMissing)
            largeImageUrl?.let { AsyncImage(it, contentDescription = null, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize()) }
        }
    }
}

private fun Modifier.overlapUp(distance: Dp) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val shift = distance.roundToPx()
    layout(placeable.width, (placeable.height - shift).coerceAtLeast(0)) { placeable.place(0, -shift) }
}
