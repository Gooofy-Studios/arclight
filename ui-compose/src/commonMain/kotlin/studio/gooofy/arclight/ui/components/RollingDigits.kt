package studio.gooofy.arclight.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightTheme

class DigitTileSize(val width: Dp, val height: Dp, val fontSize: TextUnit)

private val TileShape = RoundedCornerShape(6.dp)

@Composable
fun RollingDigits(text: String, size: DigitTileSize, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    val style = TextStyle(fontFamily = FontFamily.Monospace, fontSize = size.fontSize, color = colors.text)
    val roll = rollTransition(LocalReducesMotion.current)
    val counter = text.substring(0, text.indexOfLast(Char::isDigit) + 1)
    val suffix = text.removePrefix(counter).trim()
    val suffixStyle = style.copy(fontSize = size.fontSize * SUFFIX_SCALE, color = colors.muted)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (suffix.isNotEmpty()) {
            Text(suffix, style = suffixStyle, modifier = Modifier.padding(end = 4.dp).alpha(0f).clearAndSetSemantics {})
        }
        counter.forEach { character ->
            if (character.isDigit()) {
                Box(Modifier.size(size.width, size.height).clip(TileShape).background(colors.surface), contentAlignment = Alignment.Center) {
                    AnimatedContent(character, transitionSpec = { roll }) { Text(it.toString(), style = style) }
                }
            } else {
                Text(character.toString(), style = style)
            }
        }
        if (suffix.isNotEmpty()) {
            Text(suffix, style = suffixStyle, modifier = Modifier.padding(start = 4.dp).align(Alignment.Bottom))
        }
    }
}

@Composable
fun RollingText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf(text) }
    var hasChanged by remember { mutableStateOf(false) }
    LaunchedEffect(text) {
        if (text == shown) return@LaunchedEffect
        hasChanged = true
        withFrameNanos {}
        shown = text
    }
    if (!hasChanged) return Text(shown, modifier, style = style, maxLines = 1)
    val roll = rollTransition(LocalReducesMotion.current)
    Row(modifier.clipToBounds()) {
        shown.forEachIndexed { index, character ->
            key(index) { AnimatedContent(character, transitionSpec = { roll }) { Text(it.toString(), style = style, maxLines = 1) } }
        }
    }
}

private const val SUFFIX_SCALE = 0.4f

private fun rollTransition(reducesMotion: Boolean): ContentTransform =
    if (reducesMotion) {
        EnterTransition.None togetherWith ExitTransition.None
    } else {
        (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
    }
