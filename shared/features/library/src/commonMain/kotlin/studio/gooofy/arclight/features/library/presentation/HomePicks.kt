package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.Suggestion
import studio.gooofy.arclight.core.model.SuggestionReason
import studio.gooofy.arclight.features.library.domain.HomeRow

private const val PICK_BADGES = 2

data class HomePick(val item: MediaItem, val playTarget: MediaItem?, val isResume: Boolean = false)

val HomePick.tag: String
    get() = if (isResume) HomeRow.ContinueWatching.title else item.suggestion?.label ?: libraryTag

private val HomePick.libraryTag: String
    get() = if (item.type == MediaItemType.Series) "Unwatched series" else "From your library"

private val Suggestion.label: String
    get() = when (reason.takeIf { basedOn != null }) {
        SuggestionReason.Watched -> "Because you watched $basedOn"
        SuggestionReason.Liked -> "Because you liked $basedOn"
        SuggestionReason.Director -> "More from $basedOn"
        SuggestionReason.Actor -> "More with $basedOn"
        null -> "Suggested for you"
    }

val HomePick.facts: String
    get() = if (isResume) item.resumeLabel ?: libraryFacts else libraryFacts

private val HomePick.libraryFacts: String get() = (item.detailFacts + item.badges.take(PICK_BADGES)).joinToString(" · ")

fun pickPosition(index: Int, count: Int): String = "${twoDigits(index + 1)} / ${twoDigits(count)}"

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')
