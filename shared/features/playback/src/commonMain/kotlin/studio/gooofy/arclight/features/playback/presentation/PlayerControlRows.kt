package studio.gooofy.arclight.features.playback.presentation

import studio.gooofy.arclight.features.playback.domain.HoldSpeed
import studio.gooofy.arclight.features.playback.domain.PlayerControlSettings

private const val SECONDS_PER_MINUTE = 60

enum class PlayerControlSection(val title: String) {
    Playback("Playback"),
    Buttons("Buttons"),
    Gestures("Gestures"),
}

sealed interface PlayerControlRow {
    val title: String

    data class Toggle(override val title: String, val subtitle: String?, val isOn: Boolean, val toggled: PlayerControlSettings) : PlayerControlRow
    data class Choice(override val title: String, val subtitle: String?, val options: List<PlayerControlOption>) : PlayerControlRow {
        val selected: PlayerControlOption get() = options.first { it.isSelected }
    }
}

data class PlayerControlOption(val label: String, val isSelected: Boolean, val chosen: PlayerControlSettings)

fun PlayerControlSettings.rows(section: PlayerControlSection, canBoostVolume: Boolean): List<PlayerControlRow> = when (section) {
    PlayerControlSection.Playback -> playbackRows(canBoostVolume)
    PlayerControlSection.Buttons -> buttonRows()
    PlayerControlSection.Gestures -> gestureRows()
}

fun PlayerControlSettings.remoteRows(): List<PlayerControlRow> = buttonRows() + pauseRows()

private fun PlayerControlSettings.playbackRows(canBoostVolume: Boolean) = listOf(
    toggle(
        "Volume boost",
        boostsVolume,
        subtitle = if (canBoostVolume) "Swipe up past 100% for up to 200%" else "Not available with Converted playback",
    ) { copy(boostsVolume = it) },
) + pauseRows()

private fun PlayerControlSettings.pauseRows() = listOf(
    choice("Standby screen", PlayerControlSettings.STANDBY_OPTIONS, standbySeconds, ::standbyLabel, "Shows the clock when you stay on pause this long") {
        copy(standbySeconds = it)
    },
    choice("Let the screen turn off", PlayerControlSettings.SCREEN_OFF_OPTIONS, screenOffMinutes, ::screenOffLabel, "After this long on pause, your device's own screen timeout takes over") {
        copy(screenOffMinutes = it)
    },
)

private fun standbyLabel(seconds: Int): String = when {
    seconds == PlayerControlSettings.NEVER -> "Off"
    seconds < SECONDS_PER_MINUTE -> "${seconds}s"
    else -> "${seconds / SECONDS_PER_MINUTE}m"
}

private fun screenOffLabel(minutes: Int): String = if (minutes == PlayerControlSettings.NEVER) "Never" else "${minutes}m"

private fun PlayerControlSettings.buttonRows() = listOf(
    toggle("Previous and next", showsEpisodeButtons) { copy(showsEpisodeButtons = it) },
    toggle("Skip buttons", showsSkipButtons) { copy(showsSkipButtons = it) },
    choice("Skip length", PlayerControlSettings.SKIP_OPTIONS, skipSeconds, { "${it}s" }) { copy(skipSeconds = it) },
    toggle("Download speed", showsDownloadSpeed) { copy(showsDownloadSpeed = it) },
)

private fun PlayerControlSettings.gestureRows() = listOf(
    toggle("Double tap to skip", doubleTapSkips) { copy(doubleTapSkips = it) },
    toggle("Swipe for volume and brightness", swipeAdjusts) { copy(swipeAdjusts = it) },
    toggle("Swipe sideways to seek", swipeSeeks) { copy(swipeSeeks = it) },
    choice("Hold to speed up", HoldSpeed.entries, holdSpeed, HoldSpeed::label) { copy(holdSpeed = it) },
)

private fun toggle(title: String, isOn: Boolean, subtitle: String? = null, change: (Boolean) -> PlayerControlSettings) =
    PlayerControlRow.Toggle(title, subtitle, isOn, toggled = change(!isOn))

private fun <T> choice(title: String, options: List<T>, selected: T, label: (T) -> String, subtitle: String? = null, change: (T) -> PlayerControlSettings) =
    PlayerControlRow.Choice(title, subtitle, options.map { PlayerControlOption(label(it), it == selected, change(it)) })
