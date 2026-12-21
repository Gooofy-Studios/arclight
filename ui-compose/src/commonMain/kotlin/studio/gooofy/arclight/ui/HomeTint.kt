package studio.gooofy.arclight.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import coil3.Image
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import studio.gooofy.arclight.features.library.presentation.ArtworkTint
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val DARK_STRENGTH = 0.32f
private const val LIGHT_STRENGTH = 0.2f
private const val SAMPLE_PIXELS = 64

@Stable
class PageTint {
    var color: () -> Color? by mutableStateOf({ null })
}

@Composable
fun Modifier.pageTint(tint: PageTint, isShown: Boolean): Modifier {
    val strength = if (ArclightTheme.isDark) DARK_STRENGTH else LIGHT_STRENGTH
    return drawBehind {
        if (isShown) tint.color()?.let { drawRect(it.copy(alpha = strength)) }
    }
}

@Composable
internal fun rememberArtworkTints(urls: List<String>): Map<String, Color> {
    val context = LocalPlatformContext.current
    val tints = remember { mutableStateMapOf<String, Color>() }
    LaunchedEffect(urls) {
        val loader = SingletonImageLoader.get(context)
        urls.forEach { url ->
            val tint = tintCache[url] ?: (loader.execute(ImageRequest.Builder(context).data(url).size(SAMPLE_PIXELS).build()) as? SuccessResult)
                ?.image?.let(::tintOf)?.also { tintCache[url] = it }
            tint?.let { tints[url] = it }
        }
    }
    return tints
}

private fun tintOf(image: Image): Color? =
    artworkPixels(image, ArtworkTint.SAMPLE_SIZE)?.let(ArtworkTint::of)?.let { Color(it) }

private val tintCache = mutableMapOf<String, Color>()

internal expect fun artworkPixels(image: Image, side: Int): IntArray?
