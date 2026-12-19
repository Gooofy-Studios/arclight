package studio.gooofy.arclight.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.library.presentation.communityRatingLabel
import studio.gooofy.arclight.features.library.presentation.episodeStatus
import studio.gooofy.arclight.features.library.presentation.isResumable
import studio.gooofy.arclight.features.library.presentation.numberedTitle
import studio.gooofy.arclight.features.library.presentation.progressFraction
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val ThumbWidth = 136.dp
private val ThumbRadius = 15.dp
private val CardRadius = 20.dp
private val CardPlaySize = 52.dp

@Composable
fun EpisodeRow(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    title: String = item.numberedTitle,
    detail: String? = item.episodeStatus,
    onLongClick: ((PressAnchor) -> Unit)? = null,
) {
    val anchor = rememberPressAnchor()
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(ArclightRadius.l)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surface)
            .border(if (isCurrent) 1.5.dp else 1.dp, if (isCurrent) colors.accent else colors.line, shape)
            .pressable(anchor, onClick, onLongClick)
            .padding(9.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(item.thumbUrl ?: item.posterUrl, item.title, Modifier.size(ThumbWidth, ThumbWidth / WIDE_RATIO), radius = ThumbRadius, anchor = anchor) {
            if (item.userData.played) WatchedTick(Modifier.align(Alignment.TopEnd).padding(7.dp))
            item.progressFraction?.takeIf { item.isResumable }?.let { ProgressBar(it, Modifier.align(Alignment.BottomStart)) }
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = ArclightTheme.typography.bodyStrong,
                color = if (isCurrent) colors.accent else colors.text,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            detail?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted) }
            item.communityRatingLabel?.let { score ->
                Row(
                    Modifier.padding(top = 6.dp).semantics(mergeDescendants = true) { contentDescription = "IMDb $score" },
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ImdbMark()
                    Text(score, style = ArclightTheme.typography.secondary, color = colors.muted)
                }
            }
        }
    }
}

@Composable
fun EpisodeCard(
    item: MediaItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isCurrent: Boolean = false,
    onLongClick: ((PressAnchor) -> Unit)? = null,
) {
    val anchor = rememberPressAnchor()
    val colors = ArclightTheme.colors
    val ring = if (isCurrent) Modifier.border(2.5.dp, colors.accent, RoundedCornerShape(CardRadius)) else Modifier
    Column(modifier.pressable(anchor, onClick, onLongClick), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Artwork(
            item.thumbUrl ?: item.posterUrl,
            item.title,
            Modifier.fillMaxWidth().aspectRatio(WIDE_RATIO).then(ring),
            radius = CardRadius,
            anchor = anchor,
        ) {
            if (item.userData.played) WatchedTick(Modifier.align(Alignment.TopEnd).padding(ArclightSpace.s))
            item.progressFraction?.takeIf { item.isResumable }?.let { ProgressBar(it, Modifier.align(Alignment.BottomStart)) }
            if (isCurrent) CardPlayMark(Modifier.align(Alignment.Center))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            item.numberedTitle,
            style = ArclightTheme.typography.bodyStrong,
            color = if (isCurrent) colors.accent else colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        item.episodeStatus?.let { Text(it, style = ArclightTheme.typography.secondary, color = colors.muted, maxLines = 1) }
    }
}

@Composable
private fun CardPlayMark(modifier: Modifier) {
    val colors = ArclightTheme.colors
    Box(modifier.size(CardPlaySize).background(colors.accent, CircleShape), contentAlignment = Alignment.Center) {
        Icon(ArclightIcons.Play, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(18.dp))
    }
}
