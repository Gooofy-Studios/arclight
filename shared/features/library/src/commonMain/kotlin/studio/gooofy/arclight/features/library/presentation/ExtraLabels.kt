package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.ExtraKind
import studio.gooofy.arclight.core.model.MediaItem

val MediaItem.extraLabel: String?
    get() = listOfNotNull(details.extraKind?.label, runtimeSeconds?.let(::durationLabel)).joinToString(", ").ifEmpty { null }

val DetailState.collectionLabel: String?
    get() = collections.firstOrNull()?.let { "Part of ${it.title}" }

val DetailState.seasonExtrasTitle: String
    get() = seasons.firstOrNull { it.id == seasonId }?.let { "${it.title} extras" } ?: "Extras"

private val ExtraKind.label: String
    get() = when (this) {
        ExtraKind.Trailer -> "Trailer"
        ExtraKind.Featurette -> "Featurette"
        ExtraKind.BehindTheScenes -> "Behind the scenes"
        ExtraKind.DeletedScene -> "Deleted scene"
        ExtraKind.Interview -> "Interview"
        ExtraKind.Scene -> "Scene"
        ExtraKind.Short -> "Short"
        ExtraKind.Clip -> "Clip"
        ExtraKind.Other -> "Extra"
    }
