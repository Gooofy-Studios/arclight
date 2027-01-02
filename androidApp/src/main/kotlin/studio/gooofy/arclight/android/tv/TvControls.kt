package studio.gooofy.arclight.android.tv

import android.text.format.DateFormat
import androidx.compose.foundation.focusable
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.util.Date
import kotlinx.coroutines.delay
import studio.gooofy.arclight.ui.components.ArclightMark
import studio.gooofy.arclight.ui.components.BusyDial
import studio.gooofy.arclight.ui.components.FavoriteHeart
import studio.gooofy.arclight.ui.components.LoadingDial
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private const val MINUTE_MILLIS = 60_000L
private const val DISABLED_ALPHA = 0.45f
private const val DETAIL_ALPHA = 0.7f
private const val CIRCLE_ICON_SHARE = 0.44f
private const val CIRCLE_ALPHA = 0.85f

@Composable
fun TvButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null, isPrimary: Boolean = true, enabled: Boolean = true, isLoading: Boolean = false, detail: String? = null) {
    val colors = ArclightTheme.colors
    TvPressable(
        onClick = { if (enabled && !isLoading) onClick() },
        radius = ArclightRadius.pill,
        modifier = modifier.dims(!enabled && !isLoading).height(40.dp),
        container = if (isPrimary) colors.accent else colors.raised,
    ) { isFocused ->
        val content = if (isPrimary || isFocused) colors.onAccent else colors.text
        Row(Modifier.padding(horizontal = 19.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            if (isLoading) BusyDial(text, content) else {
                icon?.let { Icon(it, contentDescription = null, Modifier.size(15.dp), tint = content) }
                Text(text, style = TvText.control, color = content)
                detail?.let { Text(it, style = TvText.detail, color = content.copy(alpha = DETAIL_ALPHA)) }
            }
        }
    }
}

private fun Modifier.dims(isDim: Boolean): Modifier =
    if (isDim) graphicsLayer(alpha = DISABLED_ALPHA, compositingStrategy = CompositingStrategy.ModulateAlpha) else this

@Composable
fun TvCircleButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    isOn: Boolean = false,
) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, ArclightRadius.pill, modifier.size(size), container = colors.raised.copy(alpha = CIRCLE_ALPHA)) { isFocused ->
        Icon(icon, description, Modifier.size(size * CIRCLE_ICON_SHARE), tint = if (isFocused) colors.onAccent else if (isOn) colors.accent else colors.text)
    }
}

@Composable
fun TvHeartButton(isFavorite: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = ArclightTheme.colors
    val label = if (isFavorite) "Remove from favorites" else "Add to favorites"
    TvPressable(onClick, ArclightRadius.pill, modifier.size(40.dp).semantics { contentDescription = label }, container = colors.raised.copy(alpha = CIRCLE_ALPHA)) { isFocused ->
        FavoriteHeart(isFavorite, flash = 0f, Modifier.size(14.dp), tint = colors.onAccent.takeIf { isFocused })
    }
}

@Composable
fun TvTool(icon: ImageVector, text: String, onClick: () -> Unit, modifier: Modifier = Modifier, count: Int = 0) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, ArclightRadius.pill, modifier.height(32.dp), container = colors.glass.copy(alpha = 1f)) { isFocused ->
        val content = if (isFocused) colors.onAccent else colors.text
        Row(Modifier.padding(horizontal = 14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, Modifier.size(14.dp), tint = content)
            Text(text, style = TvText.cardTitle, color = content, maxLines = 1)
            if (count > 0) Text("$count", style = TvText.cardTitle, color = if (isFocused) colors.onAccent else colors.accent)
        }
    }
}

@Composable
fun TvLoading(entry: FocusRequester, modifier: Modifier = Modifier) = LoadingDial(modifier.entersAt(entry).focusable())

@Composable
fun TvMessage(title: String, message: String?, modifier: Modifier = Modifier, action: String? = null, entry: FocusRequester? = null, isLoading: Boolean = false, onAction: () -> Unit = {}) {
    Column(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        TvHeading(title, message, alignment = Alignment.CenterHorizontally)
        action?.let { TvButton(it, onAction, if (entry != null) Modifier.entersAt(entry) else Modifier, isLoading = isLoading) }
    }
}

@Composable
fun TvListRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isSelected: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    container: Color = ArclightTheme.colors.surface,
    minHeight: Dp = 52.dp,
    subtitleLines: Int = 1,
    trailing: @Composable (tint: Color) -> Unit = {},
    leading: @Composable () -> Unit = {},
) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, ArclightRadius.s, modifier.dims(!enabled).heightIn(min = minHeight), container = container, contentAlignment = Alignment.CenterStart) { isFocused ->
        val content = if (isFocused) colors.onAccent else colors.text
        Row(Modifier.padding(horizontal = 15.dp, vertical = 6.dp), Arrangement.spacedBy(11.dp), Alignment.CenterVertically) {
            icon?.let { Icon(it, contentDescription = null, Modifier.size(17.dp), tint = content) }
            leading()
            Column(Modifier.weight(1f)) {
                Text(title, style = TvText.control, color = content, maxLines = 1, overflow = TextOverflow.Ellipsis)
                subtitle?.let { Text(it, style = TvText.detail, color = if (isFocused) colors.onAccent else colors.muted, maxLines = subtitleLines, overflow = TextOverflow.Ellipsis) }
            }
            if (isSelected) Icon(ArclightIcons.Check, "Selected", Modifier.size(17.dp), tint = if (isFocused) colors.onAccent else colors.accent)
            trailing(if (isFocused) colors.onAccent else colors.muted)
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
