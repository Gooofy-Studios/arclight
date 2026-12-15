package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.gooofy.arclight.features.library.presentation.numberedTitle
import studio.gooofy.arclight.features.library.presentation.upNextLabel
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerPrompt
import studio.gooofy.arclight.features.playback.presentation.countdownLabel
import studio.gooofy.arclight.features.playback.presentation.detail
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.question
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightRadius
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val ThumbnailWidth = 104.dp
private val DialogWidth = 320.dp
private const val THUMBNAIL_RATIO = 16f / 9f

@Composable
fun PromptOverlay(prompt: PlayerPrompt, onAction: (PlayerAction) -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    when (prompt) {
        is PlayerPrompt.Skip -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
            SkipButton(prompt.label) { onAction(PlayerAction.Skip) }
        }
        is PlayerPrompt.UpNext -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
            UpNextCard(prompt, onWatchCredits = { onAction(PlayerAction.DismissUpNext) }, onPlayNow = { onAction(PlayerAction.PlayNext) })
        }
        is PlayerPrompt.StillWatching -> Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)).clickable(interactionSource = null, indication = null) {},
            contentAlignment = Alignment.Center,
        ) {
            StillWatchingDialog(prompt, onStop = onStop, onKeepWatching = { onAction(PlayerAction.PlayNext) })
        }
    }
}

@Composable
private fun SkipButton(label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .height(40.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(Color.White)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ArclightSpace.m),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ArclightIcons.Skip, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
        Text(label, style = ArclightTheme.typography.bodyStrong, color = Color.Black)
    }
}

@Composable
private fun UpNextCard(upNext: PlayerPrompt.UpNext, onWatchCredits: () -> Unit, onPlayNow: () -> Unit) {
    val colors = ArclightTheme.colors
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            PromptButton("Watch credits", isPrimary = false, onClick = onWatchCredits)
            PromptButton("Play now", isPrimary = true, icon = ArclightIcons.Play, onClick = onPlayNow)
        }
        Row(
            Modifier
                .clip(RoundedCornerShape(ArclightRadius.m))
                .background(colors.glass)
                .padding(start = ArclightSpace.xs, top = ArclightSpace.xs, bottom = ArclightSpace.xs, end = ArclightSpace.m),
            horizontalArrangement = Arrangement.spacedBy(ArclightSpace.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(
                upNext.episode.thumbUrl,
                contentDescription = null,
                radius = ArclightRadius.s,
                modifier = Modifier.width(ThumbnailWidth).aspectRatio(THUMBNAIL_RATIO),
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(upNext.countdownLabel, style = ArclightTheme.typography.caption, color = colors.accent)
                Text(upNext.episode.numberedTitle, style = ArclightTheme.typography.bodyStrong, maxLines = 1, overflow = TextOverflow.Ellipsis)
                upNext.episode.upNextLabel?.let {
                    Text(it, style = ArclightTheme.typography.caption, color = Color.White.copy(alpha = 0.7f), maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun StillWatchingDialog(prompt: PlayerPrompt.StillWatching, onStop: () -> Unit, onKeepWatching: () -> Unit) {
    val colors = ArclightTheme.colors
    val shape = RoundedCornerShape(ArclightRadius.xl)
    Column(
        Modifier
            .width(DialogWidth)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.line, shape)
            .padding(ArclightSpace.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(ArclightSpace.s),
    ) {
        Text(prompt.question, style = ArclightTheme.typography.section, color = colors.text, textAlign = TextAlign.Center)
        Text(prompt.detail, style = ArclightTheme.typography.secondary, color = colors.muted, textAlign = TextAlign.Center)
        Row(Modifier.padding(top = ArclightSpace.xs), horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xs)) {
            ArclightButton("Stop", onStop, Modifier.weight(1f), style = ButtonStyle.Secondary)
            ArclightButton("Keep watching", onKeepWatching, Modifier.weight(1f))
        }
    }
}

@Composable
private fun PromptButton(label: String, isPrimary: Boolean, onClick: () -> Unit, icon: ImageVector? = null) {
    val colors = ArclightTheme.colors
    val content = if (isPrimary) colors.onAccent else Color.White
    Row(
        Modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(if (isPrimary) colors.accent else colors.glass)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ArclightSpace.m),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { Icon(it, contentDescription = null, tint = content, modifier = Modifier.size(14.dp)) }
        Text(label, style = ArclightTheme.typography.bodyStrong, color = content)
    }
}
