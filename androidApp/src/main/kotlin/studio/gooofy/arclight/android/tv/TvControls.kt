package studio.gooofy.arclight.android.tv

import android.text.format.DateFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.components.ArclightMark
import studio.gooofy.arclight.ui.components.BusyDial
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme
import java.util.Date

private const val MINUTE_MILLIS = 60_000L
private const val DISABLED_ALPHA = 0.45f

@Composable
fun TvButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, isPrimary: Boolean = true, enabled: Boolean = true, isLoading: Boolean = false) {
    val colors = ArclightTheme.colors
    TvPressable(
        onClick = { if (enabled && !isLoading) onClick() },
        radius = ArclightRadius.pill,
        modifier = modifier.alpha(if (enabled || isLoading) 1f else DISABLED_ALPHA).height(40.dp),
        container = if (isPrimary) colors.accent else colors.raised,
    ) { isFocused ->
        val content = if (isPrimary || isFocused) colors.onAccent else colors.text
        Row(Modifier.padding(horizontal = 19.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            if (isLoading) BusyDial(text, content) else {
                icon?.let { Icon(it, contentDescription = null, Modifier.size(15.dp), tint = content) }
                Text(text, style = TvText.control, color = content)
            }
        }
    }
}

@Composable
fun TvListRow(title: String, onClick: () -> Unit, modifier: Modifier = Modifier, subtitle: String? = null, leading: @Composable () -> Unit = {}) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, ArclightRadius.s, modifier.heightIn(min = 52.dp), container = colors.surface, contentAlignment = Alignment.CenterStart) { isFocused ->
        Row(Modifier.padding(horizontal = 15.dp, vertical = 6.dp), Arrangement.spacedBy(11.dp), Alignment.CenterVertically) {
            leading()
            Column {
                Text(title, style = TvText.control, color = if (isFocused) colors.onAccent else colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let { Text(it, style = TvText.detail, color = if (isFocused) colors.onAccent else colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
    }
}

@Composable
fun TvSectionTitle(text: String, modifier: Modifier = Modifier, isCurrent: Boolean = true) {
    Row(modifier, Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        ArclightMark(height = 13.dp)
        Text(text, style = TvText.section, color = if (isCurrent) ArclightTheme.colors.text else ArclightTheme.colors.muted, maxLines = 1)
    }
}

@Composable
fun TvHeading(title: String, message: String?, modifier: Modifier = Modifier, alignment: Alignment.Horizontal = Alignment.Start) {
    Column(modifier, Arrangement.spacedBy(7.dp), alignment) {
        Text(title, style = TvText.heading)
        message?.let { Text(it, style = TvText.overview, color = ArclightTheme.colors.muted) }
    }
}

@Composable
fun TvClock(modifier: Modifier = Modifier) {
    val format = DateFormat.getTimeFormat(LocalContext.current)
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(MINUTE_MILLIS - System.currentTimeMillis() % MINUTE_MILLIS)
            now = Date()
        }
    }
    Box(modifier) { Text(format.format(now), style = ArclightTheme.typography.bodyStrong) }
}
