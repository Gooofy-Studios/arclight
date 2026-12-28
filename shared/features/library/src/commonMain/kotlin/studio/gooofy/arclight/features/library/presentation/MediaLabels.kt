package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType

private const val SECONDS_PER_MINUTE = 60
private const val MINUTES_PER_HOUR = 60

val MediaItem.progressFraction: Float?
    get() {
        val runtime = runtimeSeconds?.takeIf { it > 0 } ?: return null
        return (userData.positionSeconds / runtime).toFloat().takeIf { it > 0f }?.coerceAtMost(1f)
    }

val MediaItem.resumeFraction: Float
    get() = progressFraction?.takeIf { isResumable } ?: 0f

val MediaItem.filamentFraction: Float?
    get() = if (isWatched) 1f else progressFraction?.takeIf { isResumable }

val MediaItem.timeLeftLabel: String?
    get() {
        val runtime = runtimeSeconds?.takeIf { isResumable } ?: return null
        val left = runtime - userData.positionSeconds
        return if (left > 0) "${durationLabel(left)} left" else null
    }

val MediaItem.episodeCode: String?
    get() {
        val episode = episodeNumber ?: return null
        return seasonNumber?.let { "S$it E$episode" } ?: "E$episode"
    }

val MediaItem.headline: String
    get() = if (type == MediaItemType.Episode) seriesName ?: title else title

val MediaItem.landscapeArtUrl: String?
    get() = wideArtUrl ?: backdropUrl ?: posterUrl

fun MediaItem.detailBackdropUrl(episodesUseShowArt: Boolean): String? =
    seriesBackdropUrl?.takeIf { type == MediaItemType.Episode && episodesUseShowArt } ?: backdropUrl ?: thumbUrl

fun MediaItem.detailPortraitUrl(episodesUseShowArt: Boolean): String? =
    ownStillUrl(episodesUseShowArt) ?: portraitArtUrl ?: backdropUrl ?: thumbUrl

fun MediaItem.detailLargePortraitUrl(episodesUseShowArt: Boolean): String? =
    largePortraitArtUrl.takeIf { ownStillUrl(episodesUseShowArt) == null }

private fun MediaItem.ownStillUrl(episodesUseShowArt: Boolean): String? =
    thumbUrl.takeIf { type == MediaItemType.Episode && !episodesUseShowArt }

val MediaItem.isCollection: Boolean
    get() = type == MediaItemType.Collection

val MediaItem.episodeLabel: String?
    get() = episodeCode?.let { "$it, $title" }

val MediaItem.playerSubtitle: String?
    get() = if (type == MediaItemType.Episode) episodeLabel else year?.toString()

fun MediaItem.pausedLabel(remainingSeconds: Double): String =
    listOfNotNull(playerSubtitle, "${durationLabel(remainingSeconds)} left").joinToString(". ")

val MediaItem.upNextLabel: String?
    get() = listOfNotNull(playingLabel, runtimeSeconds?.let(::durationLabel)).joinToString(", ").ifEmpty { null }

val MediaItem.resumeLabel: String?
    get() = resumeLines.joinToString(". ").ifEmpty { null }

val MediaItem.resumeLines: List<String>
    get() = listOfNotNull(episodeLabel, timeLeftLabel)

val MediaItem.searchLabel: String?
    get() = when (type) {
        MediaItemType.Movie -> listOfNotNull("Movie", year?.toString(), runtimeSeconds?.let(::durationLabel)).joinToString(", ")
        else -> playingLabel
    }

val MediaItem.playingLabel: String?
    get() = when (type) {
        MediaItemType.Episode -> listOfNotNull(seriesName, episodeCode).joinToString(", ").ifEmpty { null }
        else -> year?.toString()
    }

fun durationLabel(seconds: Double): String {
    val minutes = maxOf(1, (seconds / SECONDS_PER_MINUTE).toInt())
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> "$rest min"
        rest == 0 -> "$hours h"
        else -> "$hours h $rest min"
    }
}
