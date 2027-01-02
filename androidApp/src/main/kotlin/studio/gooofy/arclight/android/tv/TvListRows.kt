package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

@Composable
fun TvLabel(text: String, modifier: Modifier = Modifier) = Text(text.uppercase(), modifier.padding(bottom = 4.dp), style = TvText.label, color = ArclightTheme.colors.accent)

@Composable
fun TvChevron(tint: Color) = Icon(ArclightIcons.Chev, contentDescription = null, Modifier.size(14.dp), tint)

@Composable
fun <T> TvOptionRow(title: String, options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, container: Color = ArclightTheme.colors.surface, minHeight: Dp = 52.dp, onSelect: (T) -> Unit) {
    val index = options.indexOf(selected)
    TvStepRow(title, label(selected), { onSelect(options[(index + 1) % options.size]) }, modifier, container, minHeight) { step ->
        options.getOrNull(index + step)?.let(onSelect)
    }
}

@Composable
fun TvStepRow(title: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier, container: Color = ArclightTheme.colors.surface, minHeight: Dp = 52.dp, onStep: (Int) -> Unit) {
    val steps = Modifier.onPreviewKeyEvent { event ->
        val step = when (event.key) {
            Key.DirectionLeft -> -1
            Key.DirectionRight -> 1
            else -> return@onPreviewKeyEvent false
        }
        if (event.type == KeyEventType.KeyDown) onStep(step)
        true
    }
    TvListRow(title, onClick, modifier.then(steps).fillMaxWidth(), container = container, minHeight = minHeight, trailing = { tint ->
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(ArclightIcons.Chev, "Less", Modifier.size(12.dp).rotate(HALF_TURN), tint)
            Text(value, style = TvText.cardTitle.copy(fontFeatureSettings = "tnum"), color = tint)
            Icon(ArclightIcons.Chev, "More", Modifier.size(12.dp), tint)
        }
    })
}

private const val HALF_TURN = 180f
