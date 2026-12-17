package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.CalendarDate
import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.YearMonth
import kotlin.math.roundToInt

private const val SDR_LABEL = "SDR"
private const val UHD_MIN_WIDTH = 3200
private const val SURROUND_7_1_CHANNELS = 8
private const val SURROUND_5_1_CHANNELS = 6
private const val FRESH_MIN_RATING = 60
private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

data class PlayLabel(val title: String, val detail: String?)

val DetailState.playLabel: PlayLabel?
    get() {
        val target = playTarget ?: return null
        val episode = target.episodeCode.takeIf { item?.type == MediaItemType.Series }
        val verb = if (target.isResumable) "Resume" else "Play"
        return PlayLabel(listOfNotNull(verb, episode).joinToString(" "), target.timeLeftLabel.takeIf { target.isResumable })
    }

val DetailState.badges: List<String>
    get() {
        val selection = tracks?.selection ?: return emptyList()
        val version = item?.versions?.firstOrNull { it.id == selection.versionId } ?: return emptyList()
        val video = version.video
        val audio = version.audio.firstOrNull { it.index == selection.audioStreamIndex }
        return listOfNotNull(
            "4K".takeIf { (video?.width ?: 0) >= UHD_MIN_WIDTH },
            video?.let { if (it.dvProfile != null) "Dolby Vision" else it.hdrFormat?.label ?: SDR_LABEL },
            "Atmos".takeIf { audio?.isAtmos == true },
            audio?.channels?.let(::channelLabel),
        )
    }

val DetailState.audioLabel: String get() = tracks?.selectedAudio?.label ?: "Default"

val DetailState.subtitleLabel: String get() = tracks?.selectedSubtitle?.label ?: "Off"

val MediaItem.isResumable: Boolean get() = !userData.played && userData.positionSeconds > 0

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

val MediaItem.communityRatingLabel: String?
    get() = details.communityRating?.let {
        val tenths = (it * 10).roundToInt()
        "${tenths / 10}.${tenths % 10}"
    }

val MediaItem.criticRatingLabel: String? get() = details.criticRating?.let { "$it%" }

val MediaItem.isCriticFresh: Boolean get() = (details.criticRating ?: 0) >= FRESH_MIN_RATING

val MediaItem.episodeHeading: String?
    get() {
        val episode = episodeNumber ?: return null
        return seasonNumber?.let { "Season $it, Episode $episode" } ?: "Episode $episode"
    }

val MediaItem.numberedTitle: String get() = episodeNumber?.let { "$it. $title" } ?: title

val MediaItem.episodeStatus: String?
    get() {
        val progress = when {
            userData.played -> "watched"
            isResumable -> timeLeftLabel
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

private val HdrFormat.label: String
    get() = when (this) {
        HdrFormat.HDR10 -> "HDR10"
        HdrFormat.HDR10Plus -> "HDR10+"
        HdrFormat.HLG -> "HLG"
        HdrFormat.DolbyVision -> "Dolby Vision"
    }

private fun channelLabel(channels: Int): String? = when {
    channels >= SURROUND_7_1_CHANNELS -> "7.1"
    channels >= SURROUND_5_1_CHANNELS -> "5.1"
    else -> null
}
