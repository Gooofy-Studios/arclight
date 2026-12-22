package studio.gooofy.arclight.core.model

fun titleKeys(item: MediaItem, seriesProviderIds: Map<String, String>): Set<String> = when (item.type) {
    MediaItemType.Movie, MediaItemType.Series -> providerKeys(item.type, item.providerIds)
    MediaItemType.Episode -> episodeKeys(seriesProviderIds, item.seasonNumber, item.episodeNumber)
    else -> emptySet()
}

fun episodeKeys(seriesProviderIds: Map<String, String>, season: Int?, episode: Int?): Set<String> {
    if (season == null || episode == null) return emptySet()
    return showKeys(seriesProviderIds).mapTo(mutableSetOf()) { episodeKey(it, season, episode) }
}

fun episodeKey(showKey: String, season: Int, episode: Int): String = "$showKey/s${season}e$episode"

fun showKeys(seriesProviderIds: Map<String, String>): Set<String> = providerKeys(MediaItemType.Series, seriesProviderIds)

fun providerKeys(type: MediaItemType, providerIds: Map<String, String>): Set<String> =
    matchedProviderIds(providerIds).mapTo(mutableSetOf()) { (name, id) -> "${type.name}/$name/${id.lowercase()}" }

fun matchedProviderIds(providerIds: Map<String, String>): Map<String, String> = providerIds.filterKeys { it in MATCHED_PROVIDERS }

private val MATCHED_PROVIDERS = setOf("imdb", "tmdb", "tvdb")
