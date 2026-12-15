package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.MediaItem

val PlaylistState.Ready.summary: String
    get() {
        val count = if (items.size == 1) "1 video" else "${items.size} videos"
        val runtime = items.sumOf { it.runtimeSeconds ?: 0.0 }.takeIf { it > 0 }?.let(::durationLabel)
        return listOfNotNull(count, runtime).joinToString(", ")
    }

val PlaylistState.Ready.playLabel: PlayLabel?
    get() {
        val target = startItem ?: return null
        val position = items.indexOf(target)
        val verb = if (target.isResumable) "Resume" else "Play"
        val detail = listOfNotNull(target.playlistTitle(position).takeIf { position > 0 }, target.timeLeftLabel.takeIf { target.isResumable })
        return PlayLabel(verb, detail.joinToString(", ").ifEmpty { null })
    }

fun MediaItem.playlistTitle(index: Int): String = "${index + 1}. $title"

val MediaItem.playlistDetail: String?
    get() = listOfNotNull(playingLabel, episodeStatus).joinToString(", ").ifEmpty { null }
