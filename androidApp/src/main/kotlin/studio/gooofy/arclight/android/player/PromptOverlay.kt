package studio.gooofy.arclight.android.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.ceil
import studio.gooofy.arclight.core.player.QualityOption
import studio.gooofy.arclight.features.library.presentation.numberedTitle
import studio.gooofy.arclight.features.library.presentation.upNextLabel
import studio.gooofy.arclight.features.cast.domain.CastAccount
import studio.gooofy.arclight.features.cast.domain.CastInvitation
import studio.gooofy.arclight.features.playback.presentation.AwayFromServerCopy
import studio.gooofy.arclight.features.playback.presentation.CastAccountChoice
import studio.gooofy.arclight.features.playback.presentation.CastAccountCopy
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
import studio.gooofy.arclight.ui.components.ArclightButton
import studio.gooofy.arclight.ui.components.Artwork
import studio.gooofy.arclight.ui.components.ButtonStyle
import studio.gooofy.arclight.ui.components.RingLabel
import studio.gooofy.arclight.ui.components.RingPlay
import studio.gooofy.arclight.ui.theme.ArclightIcons
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

private val ThumbnailWidth = 132.dp
private val UpNextWidth = 330.dp
private val DialogWidth = 420.dp
private const val THUMBNAIL_RATIO = 16f / 9f

@Composable
fun PromptOverlay(prompt: PlayerPrompt, seconds: Double, onAction: (PlayerAction) -> Unit, onStop: () -> Unit, modifier: Modifier = Modifier) {
    when (prompt) {
        is PlayerPrompt.Skip -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
            SkipPromptButton(prompt, seconds) { onAction(PlayerAction.Skip) }
        }
        is PlayerPrompt.UpNext -> Box(modifier.fillMaxSize(), contentAlignment = Alignment.BottomEnd) {
            UpNextCard(prompt, onWatchCredits = { onAction(PlayerAction.DismissUpNext) }, onPlayNow = { onAction(PlayerAction.PlayNext) })
        }
        is PlayerPrompt.StillWatching -> PlayerDialog(prompt.question, prompt.detail, isCentered = true) {
            ArclightButton("Stop", onStop, Modifier.weight(1f), style = ButtonStyle.Secondary)
            ArclightButton("Keep watching", { onAction(PlayerAction.PlayNext) }, Modifier.weight(1f))
        }
    }
}

@Composable
fun PlaybackErrorDialog(ready: PlayerState.Ready, message: String, onShowVersions: () -> Unit, onAction: (PlayerAction) -> Unit, onClose: () -> Unit) {
    val failure = PlaybackFailure(ready, message)
    val converted = failure.converted
    PlayerDialog(failure.title, failure.detail, failure.why) {
        if (ready.plan.versions.size > 1) {
            ArclightButton("Other versions", onShowVersions, Modifier.weight(1f), style = ButtonStyle.Secondary)
        }
        if (converted != null) {
            ArclightButton("Convert and play", { onAction(PlayerAction.SelectQuality(converted)) }, Modifier.weight(1f))
        } else {
            ArclightButton("Close", onClose, Modifier.weight(1f))
        }
    }
}

class PlaybackFailure(ready: PlayerState.Ready, message: String) {
    private val playsDirectly = !ready.stream.isTranscoded
    val converted: QualityOption? = if (playsDirectly) ready.plan.qualities.firstOrNull { !it.isOriginal } else null
    val title = if (playsDirectly) "This version can't play directly" else "This version can't play"
    val detail = "${ready.plan.item.title}, ${ready.plan.selectedVersion.label}."
    val why = if (converted == null) message else "$message. Your server can convert it while you watch."
}

@Composable
fun AwayFromServerDialog(onPlay: (remindsAgain: Boolean) -> Unit, onCancel: () -> Unit) {
    var remindsAgain by remember { mutableStateOf(true) }
    PlayerDialog(
        AwayFromServerCopy.TITLE,
        AwayFromServerCopy.DETAIL,
        isCentered = true,
        option = { DialogCheck(AwayFromServerCopy.DONT_REMIND, !remindsAgain) { remindsAgain = !remindsAgain } },
    ) {
        ArclightButton(AwayFromServerCopy.CANCEL, onCancel, Modifier.weight(1f), style = ButtonStyle.Secondary)
        ArclightButton(AwayFromServerCopy.PLAY, { onPlay(remindsAgain) }, Modifier.weight(1f))
    }
}

@Composable
fun CastInvitationDialog(invitation: CastInvitation, onAnswer: (accepts: Boolean) -> Unit) {
    PlayerDialog(CastInvitationCopy.title(invitation), CastInvitationCopy.detail(invitation), isCentered = true) {
        ArclightButton(CastInvitationCopy.DECLINE, { onAnswer(false) }, Modifier.weight(1f), style = ButtonStyle.Secondary)
        ArclightButton(CastInvitationCopy.ACCEPT, { onAnswer(true) }, Modifier.weight(1f))
    }
}

@Composable
fun CastAccountDialog(choice: CastAccountChoice, onChoose: (CastAccount?) -> Unit) {
    PlayerDialog(CastAccountCopy.title(choice), CastAccountCopy.detail(choice), isCentered = true) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            ArclightButton(CastAccountCopy.signIn(choice), { onChoose(CastAccount.SignIn) }, Modifier.fillMaxWidth())
            ArclightButton(CastAccountCopy.PLAY_UNSAVED, { onChoose(CastAccount.Unsaved) }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
            ArclightButton(CastAccountCopy.CANCEL, { onChoose(null) }, Modifier.fillMaxWidth(), style = ButtonStyle.Secondary)
        }
    }
}

@Composable
private fun DialogCheck(label: String, isChecked: Boolean, onToggle: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier.padding(top = ArclightSpace.xs).toggleable(isChecked, role = Role.Checkbox) { onToggle() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(DialogCheckSize)
                .clip(DialogCheckShape)
                .background(if (isChecked) colors.accent else Color.Transparent)
                .border(1.5.dp, if (isChecked) colors.accent else colors.muted, DialogCheckShape),
            contentAlignment = Alignment.Center,
        ) {
            if (isChecked) Icon(ArclightIcons.Check, contentDescription = null, tint = colors.onAccent, modifier = Modifier.size(14.dp))
        }
        Text(label, style = ArclightTheme.typography.secondary, color = colors.text)
    }
}

private val DialogCheckSize = 22.dp
private val DialogCheckShape = RoundedCornerShape(6.dp)

@Composable
private fun PlayerDialog(
    title: String,
    detail: String,
    why: String? = null,
    isCentered: Boolean = false,
    option: (@Composable () -> Unit)? = null,
    buttons: @Composable RowScope.() -> Unit,
) {
    val colors = ArclightTheme.colors
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Start
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.5f)).clickable(interactionSource = null, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(ArclightSpace.m).widthIn(max = DialogWidth).panelSurface().padding(ArclightSpace.xl),
            horizontalAlignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(ArclightSpace.xs),
        ) {
            Text(title, style = ArclightTheme.typography.section, color = colors.text, textAlign = textAlign)
            Text(detail, style = ArclightTheme.typography.secondary, color = colors.muted, textAlign = textAlign)
            why?.let { WhyNote(it) }
            option?.invoke()
            Row(Modifier.fillMaxWidth().padding(top = ArclightSpace.s), horizontalArrangement = Arrangement.spacedBy(10.dp), content = buttons)
        }
    }
}

@Composable
private fun WhyNote(text: String) {
    val colors = ArclightTheme.colors
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(color = colors.accent, fontWeight = FontWeight.Bold)) { append("Why: ") }
            append(text)
        },
        style = ArclightTheme.typography.secondary,
        color = colors.text,
        modifier = Modifier
            .padding(top = ArclightSpace.xs)
            .fillMaxWidth()
            .background(colors.accent.copy(alpha = 0.12f), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 11.dp),
    )
}

@Composable
private fun SkipPromptButton(skip: PlayerPrompt.Skip, seconds: Double, onClick: () -> Unit) {
    val colors = ArclightTheme.colors
    Row(
        Modifier
            .height(PromptHeight)
            .clip(CircleShape)
            .background(colors.ringFill)
            .border(1.dp, colors.ringTrack, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = PromptRingInset, end = ArclightSpace.l),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RingLabel(ceil(skip.targetSeconds - seconds).toInt().coerceAtLeast(0).toString(), Modifier.size(PromptHeight - PromptRingInset * 2), progress = skip.remainingFraction(seconds))
        Text(skip.label, style = ArclightTheme.typography.button, color = colors.text)
    }
}

private val PromptHeight = 46.dp
private val PromptRingInset = 6.dp
private val UpNextRingSize = 52.dp

@Composable
private fun UpNextCard(upNext: PlayerPrompt.UpNext, onWatchCredits: () -> Unit, onPlayNow: () -> Unit) {
    val colors = ArclightTheme.colors
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(ArclightSpace.s)) {
        PromptButton("Watch credits", onWatchCredits)
        Row(
            Modifier.width(UpNextWidth).panelSurface().padding(ArclightSpace.s),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(
                upNext.item.thumbUrl,
                contentDescription = null,
                radius = 14.dp,
                modifier = Modifier.width(ThumbnailWidth).aspectRatio(THUMBNAIL_RATIO),
                onClick = onPlayNow,
            ) {
                RingPlay(Modifier.align(Alignment.Center).size(UpNextRingSize), upNext.countdownFraction)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(upNext.countdownLabel.uppercase(), style = ArclightTheme.typography.caption.copy(letterSpacing = 0.1.em, fontWeight = FontWeight.SemiBold), color = colors.accent)
                Text(upNext.item.numberedTitle, style = ArclightTheme.typography.bodyStrong, color = colors.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                upNext.item.upNextLabel?.let {
                    Text(it, style = ArclightTheme.typography.caption, color = colors.muted, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun PromptButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .height(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.16f))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ArclightSpace.l),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = ArclightTheme.typography.button, color = Color.White)
    }
}
