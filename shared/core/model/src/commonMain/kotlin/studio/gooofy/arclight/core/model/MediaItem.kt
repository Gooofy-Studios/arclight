package studio.gooofy.arclight.core.model

import kotlin.time.Instant

enum class MediaItemType { Movie, Series, Season, Episode, Folder, Video, Collection, Playlist }

enum class ExtraKind { Trailer, Featurette, BehindTheScenes, DeletedScene, Interview, Scene, Short, Clip, Other }

data class MediaItem(
    val id: ItemId,
    val sourceId: SourceId,
    val type: MediaItemType,
    val title: String,
    val year: Int?,
    val overview: String?,
    val posterUrl: String?,
    val backdropUrl: String?,
    val userData: UserData,
    val versions: List<MediaVersion>,
    val thumbUrl: String? = null,
    val seriesName: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val runtimeSeconds: Double? = null,
    val addedAt: Instant? = null,
    val details: MediaDetails = MediaDetails(),
    val sortName: String = title,
    val collageUrls: List<String> = emptyList(),
    val logoUrl: String? = null,
    val providerIds: Map<String, String> = emptyMap(),
    val copies: List<MediaItem> = emptyList(),
    val seriesPosterUrl: String? = null,
    val seriesThumbUrl: String? = null,
    val seriesBackdropUrl: String? = null,
    val largePortraitArtUrl: String? = null,
    val canBeFavorite: Boolean = true,
    val suggestion: Suggestion? = null,
) {
    val portraitArtUrl: String? get() = seriesPosterUrl ?: posterUrl
    val wideArtUrl: String? get() = seriesThumbUrl ?: thumbUrl
    val titlelessArtUrl: String? get() = seriesBackdropUrl ?: backdropUrl ?: wideArtUrl

    val isPlayable: Boolean get() = type in setOf(MediaItemType.Movie, MediaItemType.Episode, MediaItemType.Video)
}

data class MediaDetails(
    val officialRating: String? = null,
    val communityRating: Double? = null,
    val premiered: YearMonth? = null,
    val endYear: Int? = null,
    val isContinuing: Boolean = false,
    val seasonCount: Int? = null,
    val seriesId: ItemId? = null,
    val seasonId: ItemId? = null,
    val cast: List<Person> = emptyList(),
    val chapters: List<Chapter> = emptyList(),
    val markers: List<MediaMarker> = emptyList(),
    val extraKind: ExtraKind? = null,
    val remoteTrailerUrl: String? = null,
    val criticRating: Int? = null,
    val genres: List<String> = emptyList(),
) {
    val creditsStartSeconds: Double? get() = markers.firstOrNull { it.kind == MarkerKind.Credits }?.startSeconds
}

data class YearMonth(val year: Int, val month: Int)

data class CalendarDate(val year: Int, val month: Int, val day: Int)

data class PersonProfile(
    val id: ItemId,
    val name: String,
    val overview: String?,
    val imageUrl: String?,
    val born: CalendarDate?,
    val died: CalendarDate?,
    val birthPlace: String?,
)

data class Person(
    val id: ItemId,
    val name: String,
    val role: String?,
    val imageUrl: String?,
)

data class UserData(
    val played: Boolean,
    val positionSeconds: Double,
    val lastPlayedAt: Instant? = null,
    val isFavorite: Boolean = false,
)

data class MediaVersion(
    val id: VersionId,
    val name: String?,
    val container: String,
    val sizeBytes: Long?,
    val bitrate: Long?,
    val streams: List<MediaStream>,
) {
    val video: MediaStream? get() = streams.firstOrNull { it.type == StreamType.Video }
    val audio: List<MediaStream> get() = streams.filter { it.type == StreamType.Audio }
    val textSubtitles: List<MediaStream> get() = streams.filter { it.type == StreamType.Subtitle && it.isTextSubtitle }
    val imageSubtitles: List<MediaStream> get() = streams.filter { it.type == StreamType.Subtitle && !it.isTextSubtitle && !it.isExternal }
}

enum class StreamType { Video, Audio, Subtitle }

enum class HdrFormat { HDR10, HDR10Plus, HLG, DolbyVision }

data class DvProfile(val profile: Int, val level: Int?, val compatibilityId: Int?)

data class MediaStream(
    val index: Int,
    val type: StreamType,
    val codec: String,
    val language: String?,
    val title: String?,
    val width: Int?,
    val height: Int?,
    val bitDepth: Int?,
    val dvProfile: DvProfile?,
    val hdrFormat: HdrFormat?,
    val channels: Int?,
    val isAtmos: Boolean,
    val isDefault: Boolean,
    val isForced: Boolean,
    val isExternal: Boolean,
    val isTextSubtitle: Boolean,
    val details: StreamDetails = StreamDetails(),
)

data class StreamDetails(
    val languageName: String? = null,
    val profile: String? = null,
    val level: Double? = null,
    val aspectRatio: String? = null,
    val frameRate: Double? = null,
    val bitrate: Long? = null,
    val colorPrimaries: String? = null,
    val colorTransfer: String? = null,
    val isInterlaced: Boolean = false,
    val channelLayout: String? = null,
    val sampleRate: Int? = null,
    val isHearingImpaired: Boolean = false,
)

data class ItemQuery(
    val parentId: ItemId?,
    val startIndex: Int = 0,
    val limit: Int = 100,
    val itemTypes: Set<MediaItemType> = emptySet(),
    val sort: ItemSort? = null,
    val filters: ItemFilters = ItemFilters(),
    val ids: List<ItemId> = emptyList(),
)

data class ItemPage(
    val items: List<MediaItem>,
    val totalCount: Int,
)

data class StreamEndpoint(
    val url: String,
    val headers: Map<String, String>,
)
