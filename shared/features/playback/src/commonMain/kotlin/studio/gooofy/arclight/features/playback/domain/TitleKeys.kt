package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType

internal val MediaItem.titleKey: String
    get() = TITLE_PROVIDERS.firstNotNullOfOrNull { provider -> providerIds[provider]?.let { "${type.name}:$provider.$it" } }
        ?: "${sourceId.value}/${id.value}"

// shortcut: shows that share a name share a choice, use the show's provider IDs once episodes carry them.
internal val MediaItem.subtitleKey: String
    get() = seriesName?.takeIf { type == MediaItemType.Episode && it.isNotBlank() }?.let { "Series:${it.trim().lowercase()}" } ?: titleKey

private val TITLE_PROVIDERS = listOf("imdb", "tmdb", "tvdb")
