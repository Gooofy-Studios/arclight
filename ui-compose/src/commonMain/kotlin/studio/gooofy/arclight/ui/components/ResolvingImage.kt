package studio.gooofy.arclight.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import coil3.decode.DataSource
import kotlinx.coroutines.launch

private const val RESOLVE_MILLIS = 250
private const val TEAR_PEAK = 0.6f

@Composable
fun ResolvingImage(
    url: String?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
) {
    val shown = remember(url) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val reducesMotion = LocalReducesMotion.current
    val glitches = LocalGlitchesArtwork.current
    Box(modifier.contentTear({ if (glitches) shown.resolvingTear else 0f }, seed = url.hashCode())) {
        if (shown.value < 1f) ArtworkPlaceholder(Modifier.fillMaxSize())
        AsyncImage(
            url,
            contentDescription,
            contentScale = contentScale,
            alignment = alignment,
            onSuccess = { success ->
                scope.launch {
                    if (reducesMotion || success.result.dataSource == DataSource.MEMORY_CACHE) shown.snapTo(1f) else shown.animateTo(1f, tween(RESOLVE_MILLIS))
                }
            },
            modifier = Modifier.fillMaxSize().graphicsLayer { alpha = shown.value },
        )
    }
}

private val Animatable<Float, *>.resolvingTear: Float
    get() = if (value > 0f && value < 1f) (1f - value) * TEAR_PEAK else 0f
