package studio.gooofy.arclight.android.tv

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import studio.gooofy.arclight.android.R
import studio.gooofy.arclight.features.profiles.presentation.ProfileTile
import studio.gooofy.arclight.ui.components.ProfileFace
import studio.gooofy.arclight.ui.components.Wordmark
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

enum class TvTab(val label: String, val icon: ImageVector) {
    Search("Search", ArclightIcons.Search),
    Home("Home", ArclightIcons.Home),
    Library("Library", ArclightIcons.Lib),
    Settings("Settings", ArclightIcons.Gear),
}

private val OpenWidth = 240.dp
private val OpenRowWidth = 190.dp
private val ClosedRowWidth = 36.dp
private val EmblemSize = 42.dp
private val FaceSize = 34.dp
private const val EMBLEM_SCALE = 1.9f
private const val SCRIM_ALPHA = 0.66f
private const val PANEL_ALPHA = 0.97f
private const val CURRENT_ALPHA = 0.12f

@Composable
fun TvRail(
    tabs: List<TvTab>,
    current: TvTab,
    isOpen: Boolean,
    profile: ProfileTile?,
    entry: FocusRequester,
    content: FocusRequester,
    opensOnFocus: () -> Boolean,
    onOpenChange: (Boolean) -> Unit,
    onSelect: (TvTab) -> Unit,
    onProfile: () -> Unit,
) {
    val openness by animateFloatAsState(if (isOpen) 1f else 0f)
    val colors = ArclightTheme.colors
    Box(Modifier.fillMaxSize().alpha(openness).background((if (ArclightTheme.isDark) Color.Black else colors.bg).copy(alpha = SCRIM_ALPHA)))
    Box(Modifier.fillMaxHeight().width(OpenWidth).alpha(openness).background(Brush.horizontalGradient(0f to colors.bg.copy(alpha = PANEL_ALPHA), 0.78f to colors.bg.copy(alpha = PANEL_ALPHA), 1f to colors.bg.copy(alpha = 0f))))
    Column(
        Modifier
            .fillMaxHeight()
            .width(lerp(TvSpace.rail, OpenWidth, openness))
            .onFocusChanged { onOpenChange(it.hasFocus) }
            .focusProperties { onEnter = { if (opensOnFocus() || requestedFocusDirection == FocusDirection.Left) entry.requestFocus() else cancelFocusChange() } }
            .focusGroup()
            .padding(vertical = TvSpace.top)
            .padding(start = lerp(15.dp, 18.dp, openness)),
    ) {
        RailMark(openness)
        Spacer(Modifier.weight(1f))
        tabs.forEach { tab ->
            RailRow(tab.label, openness, { onSelect(tab) }, Modifier.entersAt(entry, tab == current).focusProperties { right = content }, isCurrent = tab == current) { tint ->
                Icon(tab.icon, contentDescription = tab.label, Modifier.size(18.dp), tint = tint)
            }
        }
        Spacer(Modifier.weight(1f))
        profile?.let { RailRow(it.name, openness, onProfile, Modifier.focusProperties { right = content }, closedPadding = 1.dp, openPadding = 6.dp) { _ -> ProfileFace(it.initial, it.avatar, size = FaceSize) } }
    }
}

@Composable
private fun RailMark(openness: Float) {
    Box(Modifier.height(EmblemSize), contentAlignment = Alignment.CenterStart) {
        val disc = if (ArclightTheme.isDark) Color.Transparent else ArclightTheme.colors.tileBottom
        Box(Modifier.size(EmblemSize - 6.dp).alpha(1f - openness).background(disc, CircleShape)) {
            Image(painterResource(R.mipmap.ic_launcher_foreground), contentDescription = null, Modifier.fillMaxSize().scale(EMBLEM_SCALE))
        }
        Wordmark(Modifier.padding(start = 10.dp).alpha(openness), height = 30.dp)
    }
}

@Composable
private fun RailRow(
    label: String,
    openness: Float,
    onClick: () -> Unit,
    modifier: Modifier,
    isCurrent: Boolean = false,
    closedPadding: Dp = 9.dp,
    openPadding: Dp = 14.dp,
    icon: @Composable (tint: Color) -> Unit,
) {
    val colors = ArclightTheme.colors
    val container = if (isCurrent) colors.accent.copy(alpha = CURRENT_ALPHA * (1f - openness)) else Color.Transparent
    TvPressable(
        onClick,
        ArclightRadius.pill,
        modifier.padding(vertical = 3.dp).width(lerp(ClosedRowWidth, OpenRowWidth, openness)).height(lerp(ClosedRowWidth, 41.dp, openness)),
        container = container,
        contentAlignment = Alignment.CenterStart,
    ) { isFocused ->
        val tint = if (isFocused) colors.onAccent else if (isCurrent) colors.accent else colors.muted
        Row(Modifier.padding(start = lerp(closedPadding, openPadding, openness)), Arrangement.spacedBy(13.dp), Alignment.CenterVertically) {
            icon(tint)
            if (openness > 0f) Text(label, Modifier.alpha(openness), style = TvText.key, color = tint, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
        }
    }
}
