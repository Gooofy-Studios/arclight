package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

const val POSTER_RATIO = 2f / 3f
const val WIDE_RATIO = 16f / 9f
const val FAN_RATIO = 1.12f
private const val FAN_CENTER = 0.75f
private const val FAN_SIDE = 0.65f
private const val FAN_PAIR = 0.7f
private const val FAN_PAIR_SPREAD = 0.17f
private const val FAN_SPREAD = 0.273f
private const val FAN_DROP = 0.05f
private const val FAN_TILT = 8f
private const val FAN_RADIUS = 0.098f
private val BadgeScrim = Color.Black.copy(alpha = 0.6f)
private val BadgeText = Color(0xFFF6DCAE)

@Composable
fun PosterCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    aspectRatio: Float = POSTER_RATIO,
    badge: String? = null,
    isWatched: Boolean = false,
    progress: Float? = null,
    collageUrls: List<String> = emptyList(),
    isCollection: Boolean = false,
    onLongClick: ((PressAnchor) -> Unit)? = null,
) {
    val isFan = imageUrl == null && collageUrls.isNotEmpty()
    val anchor = rememberPressAnchor()
    Column(modifier.pressable(anchor, onClick, onLongClick)) {
        Artwork(imageUrl, title, Modifier.fillMaxWidth().aspectRatio(if (isFan) FAN_RATIO else aspectRatio), ArclightRadius.m, collageUrls = collageUrls, anchor = anchor) {
            badge?.let { Badge(it, Modifier.align(Alignment.TopStart).padding(ArclightSpace.xs)) }
            if (isWatched) WatchedTick(Modifier.align(Alignment.TopEnd).padding(7.dp))
            progress?.let { Filament(it, Modifier.align(Alignment.BottomStart)) }
        }
        Spacer(Modifier.height(9.dp))
        Text(
            title,
            Modifier.fillMaxWidth(),
            style = ArclightTheme.typography.bodyStrong,
            textAlign = if (isCollection) TextAlign.Center else TextAlign.Start,
            maxLines = if (isCollection) 2 else 1,
            overflow = TextOverflow.Ellipsis,
        )
        subtitle?.let { Text(it, style = ArclightTheme.typography.secondary, color = ArclightTheme.colors.muted, maxLines = 1) }
    }
}

@Composable
fun Artwork(
    imageUrl: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    radius: Dp = ArclightRadius.m,
    onClick: (() -> Unit)? = null,
    collageUrls: List<String> = emptyList(),
    onLongClick: ((PressAnchor) -> Unit)? = null,
    anchor: PressAnchor = rememberPressAnchor(),
    labelsMissing: Boolean = true,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    val look = ArtworkLook(imageUrl, collageUrls, radius)
    val pressModifier = if (onClick != null) Modifier.pressable(anchor, onClick, onLongClick) else Modifier
    if (imageUrl == null && collageUrls.isNotEmpty()) {
        PosterFan(collageUrls, modifier.then(pressModifier).pressAnchor(anchor, look))
        return
    }
    val shape = RoundedCornerShape(radius)
    Box(
        modifier
            .then(pressModifier)
            .shadow(10.dp, shape, spotColor = ArclightTheme.colors.shadow)
            .clip(shape)
            .background(ArclightTheme.colors.raised)
            .pressAnchor(anchor, look),
    ) {
        ResolvingImage(imageUrl, contentDescription, Modifier.fillMaxSize(), labelsMissing = labelsMissing)
        overlay()
    }
}

data class ArtworkLook(val imageUrl: String?, val collageUrls: List<String>, val radius: Dp)

@Stable
class PressAnchor {
    internal val interactions = MutableInteractionSource()
    internal var coordinates: LayoutCoordinates? = null
    var look: ArtworkLook? = null
        internal set
    var isHidden by mutableStateOf(false)

    val bounds: Rect get() = coordinates?.takeIf { it.isAttached }?.boundsInWindow() ?: Rect.Zero

    val zoomOrigin: ZoomOrigin?
        get() = coordinates?.takeIf { it.isAttached }?.let { ZoomOrigin(it.boundsInWindow(), it.findRootCoordinates().size, look?.radius ?: ArclightRadius.m) }
}

@Composable
fun rememberPressAnchor(): PressAnchor = remember { PressAnchor() }

@Composable
fun Modifier.pressable(anchor: PressAnchor, onClick: () -> Unit, onLongClick: ((PressAnchor) -> Unit)?): Modifier {
    val isPressed by anchor.interactions.collectIsPressedAsState()
    val isHovered by anchor.interactions.collectIsHoveredAsState()
    val titleZoom = LocalTitleZoom.current
    val isSinking = isPressed && onLongClick != null
    val scale by animateFloatAsState(
        if (isSinking) PRESS_SCALE else if (isHovered) HOVER_SCALE else 1f,
        if (isSinking) tween(PRESS_MILLIS, easing = LinearOutSlowInEasing) else spring(stiffness = Spring.StiffnessMedium),
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = if (anchor.isHidden) 0f else 1f
    }.combinedClickable(
        interactionSource = anchor.interactions,
        indication = null,
        onLongClick = onLongClick?.let { { it(anchor) } },
        onClick = {
            titleZoom.press(anchor.zoomOrigin)
            onClick()
        },
    )
}

private fun Modifier.pressAnchor(anchor: PressAnchor, look: ArtworkLook): Modifier = onGloballyPositioned {
    anchor.coordinates = it
    anchor.look = look
}

private const val PRESS_SCALE = 0.94f
private const val HOVER_SCALE = 1.03f
private const val PRESS_MILLIS = 400

@Composable
fun PosterFan(urls: List<String>, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val unit = minOf(maxHeight, maxWidth / FAN_RATIO)
        when (urls.size) {
            1 -> FanPoster(urls[0], unit * FAN_CENTER)
            2 -> {
                FanPoster(urls[0], unit * FAN_PAIR, Modifier.offset(x = -unit * FAN_PAIR_SPREAD).rotate(-FAN_TILT))
                FanPoster(urls[1], unit * FAN_PAIR, Modifier.offset(x = unit * FAN_PAIR_SPREAD).rotate(FAN_TILT))
            }
            else -> {
                FanPoster(urls[0], unit * FAN_SIDE, Modifier.offset(x = -unit * FAN_SPREAD, y = unit * FAN_DROP).rotate(-FAN_TILT))
                FanPoster(urls[1], unit * FAN_SIDE, Modifier.offset(x = unit * FAN_SPREAD, y = unit * FAN_DROP).rotate(FAN_TILT))
                FanPoster(urls[2], unit * FAN_CENTER)
            }
        }
    }
}

@Composable
private fun FanPoster(url: String, height: Dp, modifier: Modifier = Modifier) {
    Artwork(url, null, modifier.height(height).aspectRatio(POSTER_RATIO), radius = height * FAN_RADIUS)
}

@Composable
fun WatchedTick(modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    Box(modifier.size(22.dp).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
        Icon(ArclightIcons.Check, contentDescription = "Watched", tint = colors.onAccent, modifier = Modifier.size(13.dp))
    }
}

@Composable
private fun Badge(text: String, modifier: Modifier) {
    Text(
        text,
        style = ArclightTheme.typography.caption,
        color = BadgeText,
        modifier = modifier.background(BadgeScrim, CircleShape).padding(horizontal = ArclightSpace.xs, vertical = 3.dp),
    )
}
