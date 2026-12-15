package studio.gooofy.arclight.android.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import studio.gooofy.arclight.features.playback.domain.SyncOffsets
import studio.gooofy.arclight.features.playback.domain.SyncTarget
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState
import studio.gooofy.arclight.ui.theme.ArclightSpace
import studio.gooofy.arclight.ui.theme.ArclightTheme

class SyncControl(val title: String, val seconds: Double, val onAdjust: (Int) -> Unit, val onReset: () -> Unit)

fun PlayerState.Ready.syncControl(target: SyncTarget, title: String, onAction: (PlayerAction) -> Unit) = SyncControl(
    title = title,
    seconds = sync[target],
    onAdjust = { onAction(PlayerAction.AdjustSync(target, it)) },
    onReset = { onAction(PlayerAction.ResetSync(target)) },
)

@Composable
fun SyncRow(sync: SyncControl) {
    HorizontalDivider(color = ArclightTheme.colors.line)
    Row(
        Modifier.padding(horizontal = ArclightSpace.s, vertical = ArclightSpace.xs),
        horizontalArrangement = Arrangement.spacedBy(ArclightSpace.xxs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(sync.title, style = ArclightTheme.typography.caption, color = ArclightTheme.colors.muted)
        Spacer(Modifier.weight(1f))
        SyncButton("Earlier") { sync.onAdjust(-1) }
        SyncButton(SyncOffsets.label(sync.seconds), sync.onReset)
        SyncButton("Later") { sync.onAdjust(1) }
    }
}

@Composable
private fun SyncButton(text: String, onClick: () -> Unit) {
    Text(
        text,
        style = ArclightTheme.typography.bodyStrong,
        color = ArclightTheme.colors.text,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = ArclightSpace.xs, vertical = ArclightSpace.xxs),
    )
}
