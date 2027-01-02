package studio.gooofy.arclight.android.tv

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.ceil
import kotlinx.coroutines.flow.map
import org.koin.android.ext.android.get
import studio.gooofy.arclight.android.player.PlaybackFailure
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.account.presentation.text
import studio.gooofy.arclight.features.account.presentation.title
import studio.gooofy.arclight.features.library.presentation.durationLabel
import studio.gooofy.arclight.features.library.presentation.numberedTitle
import studio.gooofy.arclight.features.library.presentation.upNextLabel
import studio.gooofy.arclight.features.playback.presentation.AwayFromServerCopy
import studio.gooofy.arclight.features.playback.presentation.CastInvitationCopy
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerPrompt
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.features.playback.presentation.countdownFraction
import studio.gooofy.arclight.features.playback.presentation.countdownLabel
import studio.gooofy.arclight.features.playback.presentation.detail
import studio.gooofy.arclight.features.playback.presentation.label
import studio.gooofy.arclight.features.playback.presentation.question
import studio.gooofy.arclight.features.playback.presentation.remainingFraction
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.RingLabel
import studio.gooofy.arclight.ui.components.RingPlay
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val SkipHeight = 46.dp
private val SkipRingInset = 6.dp
private val UpNextWidth = 300.dp
private val UpNextArtHeight = 168.dp
private val UpNextRing = 60.dp
private val UpNextBottom = 42.dp

@Composable
fun TvSkipButton(skip: PlayerPrompt.Skip, seconds: Double, modifier: Modifier, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    TvPressable(onClick, SkipHeight / 2, modifier.height(SkipHeight), container = colors.surface, focusedContainer = colors.surface) {
        Row(Modifier.padding(start = SkipRingInset, end = 22.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            RingLabel(ceil(skip.targetSeconds - seconds).toInt().coerceAtLeast(0).toString(), Modifier.size(SkipHeight - SkipRingInset * 2), skip.remainingFraction(seconds))
            Text(skip.label, style = TvText.control, color = colors.text)
        }
    }
}

@Composable
fun TvUpNext(upNext: PlayerPrompt.UpNext, entry: FocusRequester, onAction: (PlayerAction) -> Unit) {
    val colors = ArclightTheme.colors
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.horizontalGradient(0.4f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f)))
            .background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.67f)))
            .padding(end = TvSpace.edge, bottom = UpNextBottom),
        contentAlignment = Alignment.BottomEnd,
    ) {
        Column(Modifier.width(UpNextWidth)) {
            Text(upNext.countdownLabel.uppercase(), style = TvText.label, color = colors.accent)
            Artwork(upNext.item.thumbUrl, contentDescription = null, Modifier.padding(top = 10.dp).fillMaxWidth().height(UpNextArtHeight), radius = 13.dp) {
                RingPlay(Modifier.align(Alignment.Center).size(UpNextRing), upNext.countdownFraction)
            }
            Text(upNext.item.numberedTitle, Modifier.padding(top = 12.dp), style = TvText.control.copy(fontSize = 17.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
            upNext.item.tvUpNextDetail?.let { Text(it, Modifier.padding(top = 2.dp), style = TvText.detail, color = colors.muted) }
            Row(Modifier.padding(top = 14.dp), Arrangement.spacedBy(11.dp)) {
                TvButton("Play now", { onAction(PlayerAction.PlayNext) }, Modifier.entersAt(entry), ArclightIcons.Play)
                TvButton("Watch credits", { onAction(PlayerAction.DismissUpNext) }, isPrimary = false)
            }
        }
    }
}

private val MediaItem.tvUpNextDetail: String?
    get() = seasonNumber?.let { season -> listOfNotNull("Season $season", runtimeSeconds?.let(::durationLabel)).joinToString(", ") } ?: upNextLabel

@Composable
fun TvPlayerDialogs(ready: PlayerState.Ready, error: String?, onAction: (PlayerAction) -> Unit, onShowVersions: () -> Unit, onClose: () -> Unit) {
    val prompt = ready.prompt
    val invitation = ready.castInvitation
    when {
        invitation != null -> TvActionPanel(
            CastInvitationCopy.title(invitation),
            CastInvitationCopy.detail(invitation),
            onClose = { onAction(PlayerAction.AnswerCast(false)) },
            CastInvitationCopy.ACCEPT to { onAction(PlayerAction.AnswerCast(true)) },
            CastInvitationCopy.DECLINE to { onAction(PlayerAction.AnswerCast(false)) },
        )
        error != null -> PlaybackErrorPanel(ready, error, onAction, onShowVersions, onClose)
        prompt is PlayerPrompt.StillWatching -> TvActionPanel(
            prompt.question,
            prompt.detail,
            onClose,
            "Keep watching" to { onAction(PlayerAction.PlayNext) },
            "Stop" to onClose,
        )
    }
}

@Composable
private fun PlaybackErrorPanel(ready: PlayerState.Ready, message: String, onAction: (PlayerAction) -> Unit, onShowVersions: () -> Unit, onClose: () -> Unit) {
    val failure = PlaybackFailure(ready, message)
    val actions = listOfNotNull(
        failure.converted?.let { "Convert and play" to { onAction(PlayerAction.SelectQuality(it)) } },
        ("Other versions" to onShowVersions).takeIf { ready.plan.versions.size > 1 },
        "Close" to onClose,
    )
    TvActionPanel(failure.title, "${failure.detail} ${failure.why}", onClose, *actions.toTypedArray())
}

@Composable
fun TvAwayFromServerPanel(onPlay: (remindsAgain: Boolean) -> Unit, onCancel: () -> Unit) = TvActionPanel(
    AwayFromServerCopy.TITLE,
    AwayFromServerCopy.DETAIL,
    onCancel,
    AwayFromServerCopy.PLAY to { onPlay(true) },
    "Play and don't remind me again" to { onPlay(false) },
    AwayFromServerCopy.CANCEL to onCancel,
)

@Composable
private fun TvActionPanel(title: String, message: String, onClose: () -> Unit, vararg actions: Pair<String, () -> Unit>) =
    TvChoicePanel(title, actions.map { TvChoice(it.first) }, onClose, message) { actions[it].second() }
