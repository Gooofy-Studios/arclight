package studio.gooofy.arclight.android.player

import studio.gooofy.arclight.features.playback.domain.SyncTarget
import studio.gooofy.arclight.features.playback.presentation.PlayerAction
import studio.gooofy.arclight.features.playback.presentation.PlayerState

class SyncControl(val title: String, val seconds: Double, val onAdjust: (Int) -> Unit, val onReset: () -> Unit)

fun PlayerState.Ready.syncControl(target: SyncTarget, title: String, onAction: (PlayerAction) -> Unit) = SyncControl(
    title = title,
    seconds = sync[target],
    onAdjust = { onAction(PlayerAction.AdjustSync(target, it)) },
    onReset = { onAction(PlayerAction.ResetSync(target)) },
)
