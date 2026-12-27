package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.CalendarDate
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.YearMonth
import kotlin.math.roundToInt

private const val FRESH_MIN_RATING = 60
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

data class PlayLabel(val title: String, val detail: String?)

val DetailState.playLabel: PlayLabel?
    get() {
        val target = playTarget ?: return null
        val episode = target.episodeCode.takeIf { item?.type == MediaItemType.Series }
        val verb = if (target.isResumable) "Resume" else "Play"
        return PlayLabel(listOfNotNull(verb, episode).joinToString(" "), target.timeLeftLabel)
    }

val DetailState.badges: List<String>
    get() {
        val selection = tracks?.selection ?: return emptyList()
        val version = item?.versions?.firstOrNull { it.id == selection.versionId } ?: return emptyList()
        return version.badges(version.audio.firstOrNull { it.index == selection.audioStreamIndex })
    }

val DetailState.audioLabel: String get() = tracks?.selectedAudio?.label ?: "Default"

val DetailState.subtitleLabel: String get() = tracks?.selectedSubtitle?.label ?: "Off"

val MediaItem.isResumable: Boolean get() = userData.positionSeconds > 0

val MediaItem.isWatched: Boolean get() = userData.played && !isResumable

val MediaItem.detailFacts: List<String>
    get() {
        val runtime = runtimeSeconds?.let(::durationLabel)
        val opening = when (type) {
            MediaItemType.Series -> listOfNotNull(airYears, details.seasonCount?.let { if (it == 1) "1 season" else "$it seasons" })
            MediaItemType.Episode -> listOfNotNull(details.premiered?.label, runtime)
            else -> listOfNotNull(year?.toString(), runtime)
        }
        return opening + listOfNotNull(details.officialRating)
    }

val DetailState.imdbRatingLabel: String? get() = (ratings.imdb ?: 0.0.takeIf { ratings.isLoading })?.tenthsLabel

val DetailState.serverRatingLabel: String? get() = item?.communityRatingLabel.takeIf { imdbRatingLabel == null }

val DetailState.criticScoreLabel: String? get() = criticScore?.let { "$it%" }

val DetailState.isCriticFresh: Boolean get() = (criticScore ?: 0) >= FRESH_MIN_RATING

val DetailState.audienceScoreLabel: String? get() = ratings.audience?.let { "$it%" }

val DetailState.isAudienceFresh: Boolean get() = (ratings.audience ?: 0) >= FRESH_MIN_RATING

private val DetailState.criticScore: Int? get() = ratings.critics ?: item?.details?.criticRating

val MediaItem.communityRatingLabel: String? get() = details.communityRating?.tenthsLabel

private val Double.tenthsLabel: String
    get() {
        val tenths = (this * 10).roundToInt()
        return "${tenths / 10}.${tenths % 10}"
    }

val MediaItem.episodeHeading: String?
    get() {
        val episode = episodeNumber ?: return null
        return seasonNumber?.let { "Season $it, Episode $episode" } ?: "Episode $episode"
    }

val MediaItem.numberedTitle: String get() = episodeNumber?.let { "$it. $title" } ?: title

val MediaItem.episodeStatus: String?
    get() {
        val progress = when {
            isResumable -> timeLeftLabel
            userData.played -> "watched"
            else -> null
        }
        return listOfNotNull(runtimeSeconds?.let(::durationLabel), progress).joinToString(", ").ifEmpty { null }
    }

private val MediaItem.airYears: String?
    get() {
        val start = year ?: return null
        val end = details.endYear
        return when {
            details.isContinuing -> "$start to now"
            end != null && end != start -> "$start to $end"
            else -> start.toString()
        }
    }

private val YearMonth.label: String get() = "${MONTHS[month - 1]} $year"

internal val CalendarDate.label: String get() = "$day ${MONTHS[month - 1]} $year"
