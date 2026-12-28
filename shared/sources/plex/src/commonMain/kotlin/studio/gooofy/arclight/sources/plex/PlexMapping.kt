package studio.gooofy.arclight.sources.plex

import io.ktor.http.encodeURLParameter
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import studio.gooofy.arclight.core.model.Chapter
import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.ExtraKind
import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MarkerKind
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaMarker
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.Person
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.StreamDetails
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.UserData
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.model.YearMonth
import studio.gooofy.arclight.core.network.networkJson
import kotlin.math.roundToInt
import kotlin.time.Instant

private const val MILLIS = 1000.0
private const val BITS_PER_KILOBIT = 1000
private const val EXTERNAL_STREAM_INDEX = 1000
private const val VIDEO_STREAM = 1
private val yearMonth = Regex("""^(\d{4})-(\d{2})""")
private val TEXT_SUBTITLES = setOf("srt", "subrip", "ass", "ssa", "webvtt", "vtt", "mov_text", "tx3g", "ttml", "smi")
private val CODEC_NAMES = mapOf("dca" to "dts", "mpeg2" to "mpeg2video")
private val CONTAINER_NAMES = mapOf("mpegts" to "ts")

internal fun MetadataDto.toMediaItem(session: SourceSession): MediaItem {
    val mediaType = itemType
    val isEpisode = mediaType == MediaItemType.Episode
    val seriesKey = if (isEpisode) grandparentRatingKey else parentRatingKey.takeIf { mediaType == MediaItemType.Season }
    val seriesPoster = if (isEpisode) grandparentThumb else parentThumb.takeIf { mediaType == MediaItemType.Season }
    return MediaItem(
        id = ItemId(ratingKey),
        sourceId = session.sourceId,
        type = mediaType,
        title = title,
        year = year,
        overview = summary?.takeIf { it.isNotBlank() },
        posterUrl = session.poster(thumb ?: composite),
        backdropUrl = session.backdrop(art),
        userData = userData(),
        versions = media.map { it.toMediaVersion() },
        thumbUrl = session.wide(thumb.takeIf { isEpisode } ?: art ?: thumb),
        seriesName = if (isEpisode) grandparentTitle else parentTitle.takeIf { mediaType == MediaItemType.Season },
        seasonNumber = parentIndex.takeIf { isEpisode },
        episodeNumber = index.takeIf { isEpisode || mediaType == MediaItemType.Season },
        runtimeSeconds = duration?.let { it / MILLIS },
        addedAt = addedAt?.let(Instant::fromEpochSeconds),
        details = details(session, seriesKey),
        sortName = titleSort ?: title,
        logoUrl = images.firstOrNull { it.type == "clearLogo" }?.let { session.image(it.url, width = 800, height = 400, format = "png") },
        providerIds = guids.associate { it.id.substringBefore("://") to it.id.substringAfter("://") },
        seriesPosterUrl = session.poster(seriesPoster),
        seriesThumbUrl = session.wide(grandparentArt.takeIf { isEpisode }),
        seriesBackdropUrl = session.backdrop(grandparentArt.takeIf { isEpisode }),
        largePortraitArtUrl = session.image(seriesPoster ?: thumb ?: composite, width = 1200, height = 1800),
        canBeFavorite = false,
    )
}

internal val MetadataDto.itemType: MediaItemType
    get() = when (type) {
        "movie" -> MediaItemType.Movie
        "show" -> MediaItemType.Series
        "season" -> MediaItemType.Season
        "episode" -> MediaItemType.Episode
        "collection" -> MediaItemType.Collection
        "playlist" -> MediaItemType.Playlist
        else -> MediaItemType.Video
    }

private fun MetadataDto.userData() = UserData(
    played = leafCount?.let { it > 0 && (viewedLeafCount ?: 0) >= it } ?: ((viewCount ?: 0) > 0),
    positionSeconds = (viewOffset ?: 0) / MILLIS,
    lastPlayedAt = lastViewedAt?.let(Instant::fromEpochSeconds),
)

private fun MetadataDto.details(session: SourceSession, seriesKey: String?) = MediaDetails(
    officialRating = contentRating,
    communityRating = communityRating(),
    premiered = originallyAvailableAt?.let(yearMonth::find)?.let { YearMonth(it.groupValues[1].toInt(), it.groupValues[2].toInt()) },
    seasonCount = childCount.takeIf { itemType == MediaItemType.Series },
    seriesId = seriesKey?.let(::ItemId),
    seasonId = parentRatingKey?.takeIf { itemType == MediaItemType.Episode }?.let(::ItemId),
    cast = roles.mapNotNull { it.toPerson(session) },
    chapters = chapters.map { Chapter(it.tag?.takeIf(String::isNotBlank), it.startTimeOffset / MILLIS, session.wide(it.thumb)) },
    markers = markers.mapNotNull { it.toMediaMarker() },
    extraKind = extraKind,
    criticRating = criticRating(),
    genres = genres.map { it.tag },
)

private fun MetadataDto.communityRating(): Double? =
    ratings.firstOrNull { it.image.startsWith("imdb") }?.value
        ?: ratings.firstOrNull { it.image.startsWith("themoviedb") }?.value
        ?: audienceRating

private fun MetadataDto.criticRating(): Int? {
    val rottenTomatoes = ratings.firstOrNull { it.type == "critic" && it.image.startsWith("rottentomatoes") }?.value
        ?: rating?.takeIf { ratingImage?.startsWith("rottentomatoes") == true }
    return rottenTomatoes?.let { (it * 10).roundToInt() }
}

private fun MarkerDto.toMediaMarker(): MediaMarker? = when (type) {
    "intro" -> MediaMarker(MarkerKind.Intro, startTimeOffset / MILLIS, endTimeOffset?.let { it / MILLIS })
    "credits" -> MediaMarker(MarkerKind.Credits, startTimeOffset / MILLIS, endSeconds = null)
    else -> null
}

private val MetadataDto.extraKind: ExtraKind?
    get() = when (subtype.takeIf { type == "clip" }) {
        null -> null
        "trailer" -> ExtraKind.Trailer
        "featurette" -> ExtraKind.Featurette
        "behindTheScenes" -> ExtraKind.BehindTheScenes
        "deletedScene" -> ExtraKind.DeletedScene
        "interview" -> ExtraKind.Interview
        "scene", "sceneOrSample" -> ExtraKind.Scene
        "short" -> ExtraKind.Short
        else -> ExtraKind.Other
    }

private fun TagDto.toPerson(session: SourceSession): Person? =
    id?.let { Person(ItemId(it.toString()), tag, role?.takeIf(String::isNotBlank), session.portrait(thumb)) }

internal fun DirectoryDto.toPerson(session: SourceSession): Person? =
    id?.let { Person(ItemId(it.toString()), tag.orEmpty(), role = null, session.portrait(thumb)) }

internal val OnDeckDto.episode: MetadataDto?
    get() = when (val element = metadata) {
        is JsonObject -> element
        is JsonArray -> element.firstOrNull()
        else -> null
    }?.let { networkJson.decodeFromJsonElement<MetadataDto>(it) }

private fun MediaDto.toMediaVersion(): MediaVersion {
    val part = parts.firstOrNull()
    val container = (part?.container ?: container).orEmpty()
    return MediaVersion(
        id = VersionId(id.toString()),
        name = part?.file?.substringAfterLast('/')?.substringAfterLast('\\')?.substringBeforeLast('.'),
        container = CONTAINER_NAMES[container] ?: container,
        sizeBytes = part?.size,
        bitrate = bitrate?.let { it * BITS_PER_KILOBIT },
        streams = part?.indexedStreams.orEmpty().mapNotNull { (index, stream) -> stream.toMediaStream(index, aspectRatio) },
    )
}

internal val PartDto.indexedStreams: List<Pair<Int, StreamDto>>
    get() = streams.mapIndexed { position, stream -> (stream.index ?: (EXTERNAL_STREAM_INDEX + position)) to stream }

internal val StreamDto.isExternal: Boolean get() = key != null

private fun StreamDto.toMediaStream(index: Int, aspectRatio: Double?): MediaStream? {
    val type = when (streamType) {
        VIDEO_STREAM -> StreamType.Video
        2 -> StreamType.Audio
        3 -> StreamType.Subtitle
        else -> return null
    }
    val name = codec.orEmpty().lowercase()
    return MediaStream(
        index = index,
        type = type,
        codec = CODEC_NAMES[name] ?: name,
        language = languageCode,
        title = fullTitle,
        width = width,
        height = height,
        bitDepth = bitDepth,
        dvProfile = dolbyVisionProfile?.takeIf { hasDolbyVision }?.let { DvProfile(it, dolbyVisionLevel, dolbyVisionCompatibilityId) },
        hdrFormat = hdrFormat(),
        channels = channels,
        isAtmos = listOfNotNull(profile, extendedDisplayTitle, title).any { "atmos" in it.lowercase() },
        isDefault = default,
        isForced = forced,
        isExternal = isExternal,
        isTextSubtitle = type == StreamType.Subtitle && name in TEXT_SUBTITLES,
        details = streamDetails(aspectRatio.takeIf { type == StreamType.Video }),
    )
}

private val StreamDto.fullTitle: String?
    get() {
        val ownTitle = title?.takeIf { it.isNotBlank() && displayTitle?.contains(it, ignoreCase = true) != true && streamType != VIDEO_STREAM }
        return listOfNotNull(displayTitle, ownTitle).joinToString(", ").ifEmpty { null }
    }

private fun StreamDto.streamDetails(aspectRatio: Double?) = StreamDetails(
    languageName = language,
    profile = profile,
    level = level?.takeIf { it > 0 },
    aspectRatio = aspectRatio?.let { "$it:1" },
    frameRate = frameRate?.takeIf { it > 0 },
    bitrate = bitrate?.takeIf { it > 0 }?.let { it * BITS_PER_KILOBIT },
    colorPrimaries = colorPrimaries,
    colorTransfer = colorTrc,
    isInterlaced = scanType == "interlaced",
    channelLayout = audioChannelLayout?.substringBefore('('),
    sampleRate = samplingRate,
    isHearingImpaired = hearingImpaired || title?.contains("SDH") == true,
)

private fun StreamDto.hdrFormat(): HdrFormat? = when {
    hasDolbyVision -> HdrFormat.DolbyVision
    listOfNotNull(displayTitle, extendedDisplayTitle).any { "HDR10+" in it } -> HdrFormat.HDR10Plus
    colorTrc == "smpte2084" -> HdrFormat.HDR10
    colorTrc == "arib-std-b67" -> HdrFormat.HLG
    else -> null
}

internal fun SourceSession.poster(path: String?): String? = image(path, width = 600, height = 900)

private fun SourceSession.wide(path: String?): String? = image(path, width = 1280, height = 720)

private fun SourceSession.backdrop(path: String?): String? = image(path, width = 2560, height = 1440)

internal fun SourceSession.portrait(path: String?): String? = image(path, width = 300, height = 300)

internal fun SourceSession.image(path: String?, width: Int, height: Int, format: String = "jpeg"): String? = path?.takeIf { it.isNotBlank() }?.let {
    "$baseUrl/photo/:/transcode?width=$width&height=$height&minSize=1&upscale=0&format=$format&url=${it.encodeURLParameter()}&$TOKEN_PARAMETER=$accessToken"
}
