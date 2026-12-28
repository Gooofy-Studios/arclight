package studio.gooofy.arclight.sources.embycommon

import studio.gooofy.arclight.core.model.CalendarDate
import studio.gooofy.arclight.core.model.ArtworkOption
import studio.gooofy.arclight.core.model.Chapter
import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.ExtraKind
import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.LibraryId
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.PersonProfile
import studio.gooofy.arclight.core.model.PlaybackReport
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.StreamDetails
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.UserData
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.model.YearMonth
import kotlin.math.roundToInt
import kotlin.time.Instant

private const val TICKS_PER_SECOND = 10_000_000.0
private const val YEAR_LENGTH = 4
private const val CHAPTER_MARKER = "Chapter"
private val CAST_TYPES = setOf("Actor", "GuestStar")
private val isoDate = Regex("""^(\d{4})-(\d{2})-(\d{2})""")
private val isoYearMonth = Regex("""^(\d{4})-(\d{2})""")
private val doviSubType = Regex("""DoviProfile(\d)(\d)?""")

internal fun BaseItemDto.toLibrary(session: SourceSession) = Library(
    id = LibraryId(id),
    sourceId = session.sourceId,
    name = name.orEmpty(),
    type = when (collectionType) {
        "movies" -> LibraryType.Movies
        "tvshows" -> LibraryType.Shows
        "boxsets" -> LibraryType.Collections
        "playlists" -> LibraryType.Playlists
        else -> LibraryType.Mixed
    },
    imageUrl = posterUrl(session, id, imageTags["Primary"]),
)

internal fun BaseItemDto.toMediaItem(session: SourceSession) = MediaItem(
    id = ItemId(id),
    sourceId = session.sourceId,
    type = itemType(),
    title = name.orEmpty(),
    year = productionYear,
    overview = overview,
    posterUrl = posterUrl(session, id, imageTags["Primary"]),
    backdropUrl = backdropUrl(session, id, backdropImageTags.firstOrNull()),
    userData = UserData(
        played = userData?.played ?: false,
        positionSeconds = (userData?.playbackPositionTicks ?: 0) / TICKS_PER_SECOND,
        lastPlayedAt = userData?.lastPlayedDate?.let(Instant::parseOrNull),
        isFavorite = userData?.isFavorite ?: false,
    ),
    versions = mediaSources.map { it.toMediaVersion() },
    thumbUrl = thumbUrl(session),
    seriesName = seriesName,
    seasonNumber = parentIndexNumber,
    episodeNumber = indexNumber,
    runtimeSeconds = runTimeTicks?.let { it / TICKS_PER_SECOND },
    addedAt = dateCreated?.let(Instant::parseOrNull),
    details = details(session),
    sortName = sortName ?: name.orEmpty(),
    logoUrl = logoUrl(session),
    providerIds = providerIds.filterValues(String::isNotBlank).mapKeys { it.key.lowercase() },
    seriesPosterUrl = seriesId?.let { posterUrl(session, it, seriesPrimaryImageTag) },
    seriesThumbUrl = seriesId?.let { parentWideImageUrl(session) },
    seriesBackdropUrl = seriesId?.let { parentBackdropItemId }?.let { backdropUrl(session, it, parentBackdropImageTags.firstOrNull()) },
    largePortraitArtUrl = largePortraitUrl(session),
)

private fun BaseItemDto.details(session: SourceSession) = MediaDetails(
    officialRating = officialRating,
    communityRating = communityRating,
    premiered = premiereDate?.let(isoYearMonth::find)?.let { YearMonth(it.groupValues[1].toInt(), it.groupValues[2].toInt()) },
    endYear = endDate?.take(YEAR_LENGTH)?.toIntOrNull(),
    isContinuing = status == "Continuing",
    seasonCount = childCount.takeIf { type == "Series" },
    seriesId = seriesId?.let(::ItemId),
    seasonId = seasonId?.let(::ItemId),
    cast = people.filter { it.type in CAST_TYPES }.map { it.toPerson(session) },
    chapters = chapters(session),
    markers = markers(),
    extraKind = extraKind,
    remoteTrailerUrl = remoteTrailers.firstNotNullOfOrNull { it.url?.takeIf(String::isNotBlank) },
    criticRating = criticRating?.roundToInt(),
    genres = genres,
)

internal fun BaseItemDto.toPersonProfile(session: SourceSession) = PersonProfile(
    id = ItemId(id),
    name = name.orEmpty(),
    overview = overview?.takeIf { it.isNotBlank() },
    imageUrl = imageUrl(session, id, "Primary", imageTags["Primary"], "maxHeight=600"),
    born = premiereDate?.let(::calendarDate),
    died = endDate?.let(::calendarDate),
    birthPlace = productionLocations.firstOrNull { it.isNotBlank() },
)

private fun calendarDate(iso: String): CalendarDate? =
    isoDate.find(iso)?.groupValues?.let { CalendarDate(it[1].toInt(), it[2].toInt(), it[3].toInt()) }

private fun BaseItemDto.chapters(session: SourceSession): List<Chapter> =
    chapters.withIndex()
        .filter { (_, chapter) -> chapter.markerType == null || chapter.markerType == CHAPTER_MARKER }
        .map { (index, chapter) ->
            Chapter(
                name = chapter.name?.takeIf { it.isNotBlank() },
                startSeconds = chapter.startSeconds,
                imageUrl = imageUrl(session, id, "Chapter/${chapter.chapterIndex ?: index}", chapter.imageTag, "maxWidth=480"),
            )
        }

private fun BaseItemDto.markers(): List<MediaMarker> = listOfNotNull(
    marker("IntroStart")?.let { MediaMarker(MarkerKind.Intro, it, marker("IntroEnd")) },
    marker("CreditsStart")?.let { MediaMarker(MarkerKind.Credits, it, endSeconds = null) },
)

private fun BaseItemDto.marker(type: String): Double? = chapters.firstOrNull { it.markerType == type }?.startSeconds

private val ChapterDto.startSeconds: Double get() = startPositionTicks / TICKS_PER_SECOND

internal fun BaseItemDto.toPerson(session: SourceSession) = Person(
    id = ItemId(id),
    name = name.orEmpty(),
    role = null,
    imageUrl = imageUrl(session, id, "Primary", imageTags["Primary"], "maxHeight=300"),
)

private fun PersonDto.toPerson(session: SourceSession) = Person(
    id = ItemId(id),
    name = name,
    role = role?.takeIf { it.isNotBlank() },
    imageUrl = imageUrl(session, id, "Primary", primaryImageTag, "maxHeight=300"),
)

internal val MediaItemType.embyType: String
    get() = when (this) {
        MediaItemType.Movie -> "Movie"
        MediaItemType.Series -> "Series"
        MediaItemType.Season -> "Season"
        MediaItemType.Episode -> "Episode"
        MediaItemType.Folder -> "Folder"
        MediaItemType.Video -> "Video"
        MediaItemType.Collection -> "BoxSet"
        MediaItemType.Playlist -> "Playlist"
    }

private fun BaseItemDto.itemType(): MediaItemType = when (type) {
    "Movie" -> MediaItemType.Movie
    "Series" -> MediaItemType.Series
    "Season" -> MediaItemType.Season
    "Episode" -> MediaItemType.Episode
    "Video", "MusicVideo", "Trailer" -> MediaItemType.Video
    "BoxSet" -> MediaItemType.Collection
    "Playlist" -> MediaItemType.Playlist
    else -> if (isFolder) MediaItemType.Folder else MediaItemType.Video
}

private fun BaseItemDto.thumbUrl(session: SourceSession): String? =
    wideImageUrl(session, id, "Thumb", imageTags["Thumb"])
        ?: wideImageUrl(session, id, "Primary", imageTags["Primary"]?.takeIf { type == "Episode" })
        ?: wideImageUrl(session, id, "Backdrop", backdropImageTags.firstOrNull())
        ?: parentWideImageUrl(session)

private fun BaseItemDto.parentWideImageUrl(session: SourceSession): String? =
    parentThumbItemId?.let { wideImageUrl(session, it, "Thumb", parentThumbImageTag) }
        ?: parentBackdropUrl(session)

private fun BaseItemDto.parentBackdropUrl(session: SourceSession): String? =
    parentBackdropItemId?.let { wideImageUrl(session, it, "Backdrop", parentBackdropImageTags.firstOrNull()) }

private fun BaseItemDto.logoUrl(session: SourceSession): String? =
    logoUrl(session, id, imageTags["Logo"]) ?: parentLogoItemId?.let { logoUrl(session, it, parentLogoImageTag) }

private fun logoUrl(session: SourceSession, itemId: String, tag: String?): String? =
    imageUrl(session, itemId, "Logo", tag, "maxWidth=800&format=png")

private fun posterUrl(session: SourceSession, itemId: String, tag: String?): String? =
    imageUrl(session, itemId, "Primary", tag, "maxHeight=900")

private fun BaseItemDto.largePortraitUrl(session: SourceSession): String? =
    seriesId?.let { largePosterUrl(session, it, seriesPrimaryImageTag) } ?: largePosterUrl(session, id, imageTags["Primary"])

private fun largePosterUrl(session: SourceSession, itemId: String, tag: String?): String? =
    imageUrl(session, itemId, "Primary", tag, "maxHeight=1800")

private fun wideImageUrl(session: SourceSession, itemId: String, kind: String, tag: String?): String? =
    imageUrl(session, itemId, kind, tag, "maxWidth=1280")

private fun backdropUrl(session: SourceSession, itemId: String, tag: String?): String? =
    imageUrl(session, itemId, "Backdrop", tag, "maxWidth=2560")

internal fun RemoteImageDto.toArtworkOption(): ArtworkOption? =
    url?.let { ArtworkOption(it, previewUrl = thumbnailUrl ?: it.replace(TMDB_ORIGINAL, TMDB_PREVIEW), providerName = providerName) }

private const val TMDB_ORIGINAL = "image.tmdb.org/t/p/original/"
private const val TMDB_PREVIEW = "image.tmdb.org/t/p/w500/"

private fun imageUrl(session: SourceSession, itemId: String, kind: String, tag: String?, size: String): String? =
    tag?.let { "${session.baseUrl}/Items/$itemId/Images/$kind?tag=$it&$size&quality=90" }

private fun MediaSourceDto.toMediaVersion() = MediaVersion(
    id = VersionId(id),
    name = name,
    container = container?.substringBefore(',').orEmpty(),
    sizeBytes = size,
    bitrate = bitrate,
    streams = mediaStreams.mapNotNull { it.toMediaStream() },
)

internal fun MediaStreamDto.toMediaStream(): MediaStream? {
    val streamType = when (type) {
        "Video" -> StreamType.Video
        "Audio" -> StreamType.Audio
        "Subtitle" -> StreamType.Subtitle
        else -> return null
    }
    val dolbyVision = dolbyVisionProfile()
    return MediaStream(
        index = index,
        type = streamType,
        codec = codec.orEmpty().lowercase(),
        language = language,
        title = displayTitle ?: title,
        width = width,
        height = height,
        bitDepth = bitDepth,
        dvProfile = dolbyVision,
        hdrFormat = if (dolbyVision != null) HdrFormat.DolbyVision else hdrFormat(),
        channels = channels,
        isAtmos = listOfNotNull(profile, displayTitle, title).any { "atmos" in it.lowercase() },
        isDefault = isDefault,
        isForced = isForced,
        isExternal = isExternal,
        isTextSubtitle = isTextSubtitleStream,
        details = streamDetails(),
    )
}

private fun MediaStreamDto.streamDetails() = StreamDetails(
    languageName = displayLanguage?.takeIf { it.isNotBlank() },
    profile = profile?.takeIf { it.isNotBlank() },
    level = level?.takeIf { it > 0 },
    aspectRatio = aspectRatio?.takeIf { it.isNotBlank() },
    frameRate = (averageFrameRate ?: realFrameRate)?.takeIf { it > 0 },
    bitrate = bitRate?.takeIf { it > 0 },
    colorPrimaries = colorPrimaries,
    colorTransfer = colorTransfer,
    isInterlaced = isInterlaced,
    channelLayout = channelLayout?.takeIf { it.isNotBlank() },
    sampleRate = sampleRate?.takeIf { it > 0 },
    isHearingImpaired = isHearingImpaired,
)

private fun MediaStreamDto.dolbyVisionProfile(): DvProfile? {
    dvProfile?.let { return DvProfile(it, dvLevel, dvBlSignalCompatibilityId) }
    val match = extendedVideoSubType?.let(doviSubType::find) ?: return null
    return DvProfile(
        profile = match.groupValues[1].toInt(),
        level = null,
        compatibilityId = match.groupValues[2].toIntOrNull(),
    )
}

private fun MediaStreamDto.hdrFormat(): HdrFormat? {
    val range = listOfNotNull(videoRange, videoRangeType, extendedVideoType).joinToString(" ").lowercase()
    return when {
        "hdr10+" in range || "hdr10plus" in range -> HdrFormat.HDR10Plus
        "hlg" in range -> HdrFormat.HLG
        "hdr" in range -> HdrFormat.HDR10
        else -> null
    }
}

internal fun PlaybackReport.toDto() = PlaybackProgressDto(
    playSessionId = sessionId,
    itemId = itemId.value,
    mediaSourceId = versionId.value,
    positionTicks = (positionSeconds * TICKS_PER_SECOND).toLong(),
    isPaused = isPaused,
    playMethod = if (isTranscoded) "Transcode" else "DirectPlay",
)

private val BaseItemDto.extraKind: ExtraKind?
    get() = when (extraType ?: type?.takeIf { it == "Trailer" }) {
        null -> null
        "Trailer" -> ExtraKind.Trailer
        "Featurette" -> ExtraKind.Featurette
        "BehindTheScenes" -> ExtraKind.BehindTheScenes
        "DeletedScene" -> ExtraKind.DeletedScene
        "Interview" -> ExtraKind.Interview
        "Scene" -> ExtraKind.Scene
        "Short" -> ExtraKind.Short
        "Clip" -> ExtraKind.Clip
        else -> ExtraKind.Other
    }
