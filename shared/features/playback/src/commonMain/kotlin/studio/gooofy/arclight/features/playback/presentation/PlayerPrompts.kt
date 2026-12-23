package studio.gooofy.arclight.features.playback.presentation

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.features.playback.domain.PlaybackPreferences
import studio.gooofy.arclight.features.playback.domain.PlaybackWindow
import studio.gooofy.arclight.features.playback.domain.SkipMode
import kotlin.time.Duration.Companion.seconds

sealed interface PlayerPrompt {
    data class Skip(val kind: MarkerKind, val startSeconds: Double, val targetSeconds: Double) : PlayerPrompt
    data class UpNext(val item: MediaItem, val secondsLeft: Int) : PlayerPrompt
    data class StillWatching(val item: MediaItem) : PlayerPrompt
}

sealed interface PlayerCommand {
    data class Seek(val seconds: Double) : PlayerCommand
    data object Play : PlayerCommand
    data object Pause : PlayerCommand
    data class SetVolume(val level: Double) : PlayerCommand
    data object Close : PlayerCommand
}

internal const val STILL_WATCHING_AFTER = 3

internal class PlayerPrompts(
    private val scope: CoroutineScope,
    private val preferences: PlaybackPreferences,
    private val pro: ProAccess,
    private val show: (PlayerPrompt?) -> Unit,
    private val command: (PlayerCommand) -> Unit,
    private val playNext: (MediaItem) -> Unit,
) {
    private var prompt: PlayerPrompt? = null
    var nextItem: MediaItem? = null
    private val autoSkipped = mutableSetOf<MarkerKind>()
    private var isUpNextDismissed = false
    private var countdown: Job? = null
    private var isPlaying = true
    private var autoplayedInARow = 0

    fun startItem() {
        nextItem = null
        autoSkipped.clear()
        isUpNextDismissed = false
        update(null)
    }

    fun progressed(item: MediaItem, seconds: Double, isPlaying: Boolean) {
        this.isPlaying = isPlaying
        if (prompt is PlayerPrompt.StillWatching) return
        when (val window = PlaybackWindow.of(item, seconds)) {
            is PlaybackWindow.Intro -> offerSkip(MarkerKind.Intro, window.startSeconds, window.endSeconds, preferences.introSkip.value)
            is PlaybackWindow.Ending -> ending(window)
            null -> update(null)
        }
    }

    fun accept() {
        when (prompt) {
            is PlayerPrompt.Skip -> skip()
            is PlayerPrompt.UpNext, is PlayerPrompt.StillWatching -> playNow()
            null -> Unit
        }
    }

    fun skip() {
        val skip = prompt as? PlayerPrompt.Skip ?: return
        command(PlayerCommand.Seek(skip.targetSeconds))
        update(null)
    }

    fun playNow() {
        val item = when (val current = prompt) {
            is PlayerPrompt.UpNext -> current.item
            is PlayerPrompt.StillWatching -> current.item
            else -> nextItem
        } ?: return
        autoplayedInARow = 0
        update(null)
        playNext(item)
    }

    fun dismissUpNext() {
        isUpNextDismissed = true
        update(null)
    }

    fun interacted() {
        autoplayedInARow = 0
    }

    private fun ending(window: PlaybackWindow.Ending) {
        val item = nextItem?.takeIf { preferences.playsNextEpisode.value }
        when {
            item == null -> window.creditsEndSeconds?.let { offerSkip(MarkerKind.Credits, window.creditsStartSeconds ?: it, it, preferences.creditsSkip.value) } ?: update(null)
            isUpNextDismissed -> update(null)
            window.hasCredits && creditsMode() == SkipMode.Auto -> autoplay(item)
            prompt !is PlayerPrompt.UpNext -> startCountdown(item)
        }
    }

    private fun offerSkip(kind: MarkerKind, startSeconds: Double, targetSeconds: Double, mode: SkipMode) {
        when (mode.allowedBy(pro)) {
            SkipMode.Ask -> update(PlayerPrompt.Skip(kind, startSeconds, targetSeconds))
            SkipMode.Auto -> autoSkip(kind, targetSeconds)
            SkipMode.Off -> update(null)
        }
    }

    private fun autoSkip(kind: MarkerKind, targetSeconds: Double) {
        update(null)
        if (autoSkipped.add(kind)) command(PlayerCommand.Seek(targetSeconds))
    }

    private fun creditsMode(): SkipMode = preferences.creditsSkip.value.allowedBy(pro)

    private fun startCountdown(item: MediaItem) {
        update(PlayerPrompt.UpNext(item, UP_NEXT_SECONDS))
        countdown = scope.launch {
            var secondsLeft = UP_NEXT_SECONDS
            while (secondsLeft > 0) {
                delay(1.seconds)
                if (isPlaying) secondsLeft--
                update(PlayerPrompt.UpNext(item, secondsLeft))
            }
            autoplay(item)
        }
    }

    private fun autoplay(item: MediaItem) {
        if (autoplayedInARow >= STILL_WATCHING_AFTER) {
            command(PlayerCommand.Pause)
            update(PlayerPrompt.StillWatching(item))
            return
        }
        autoplayedInARow++
        update(null)
        playNext(item)
    }

    private fun update(prompt: PlayerPrompt?) {
        if (prompt !is PlayerPrompt.UpNext) countdown?.cancel()
        if (prompt == this.prompt) return
        this.prompt = prompt
        show(prompt)
    }

    companion object {
        const val UP_NEXT_SECONDS = 10
    }
}
