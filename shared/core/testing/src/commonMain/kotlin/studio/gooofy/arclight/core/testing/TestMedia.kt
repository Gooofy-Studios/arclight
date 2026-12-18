package studio.gooofy.arclight.core.testing

import studio.gooofy.arclight.core.model.DvProfile
import studio.gooofy.arclight.core.model.HdrFormat
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.LibraryId
import studio.gooofy.arclight.core.model.LibraryType
import studio.gooofy.arclight.core.model.MediaDetails
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.MediaStream
import studio.gooofy.arclight.core.model.MediaVersion
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.model.SourceSession
import studio.gooofy.arclight.core.model.StreamType
import studio.gooofy.arclight.core.model.UserData
import studio.gooofy.arclight.core.model.VersionId
import studio.gooofy.arclight.core.player.DeviceCapabilities
import kotlin.time.Instant

val appleCapabilities = DeviceCapabilities(
    containers = setOf("mkv", "mp4"),
    videoCodecs = setOf("hevc", "h264"),
    videoLimits = emptyMap(),
    audioCodecs = setOf("eac3", "ac3", "aac"),
    dolbyVisionProfiles = setOf(5, 8),
    convertsProfileSeven = true,
    streamCopyVideoCodecs = setOf("hevc", "h264"),
)

fun testSession(
    id: String = "server",
    name: String = "Server",
    baseUrl: String = "http://$id.local:8096",
    deviceId: String = "device",
) = SourceSession(SourceId(id), SourceKind.Emby, name, baseUrl, userId = "user", accessToken = "token", deviceId = deviceId)

fun testLibrary(sourceId: SourceId, name: String = "Movies") =
    Library(LibraryId(name), sourceId, name, LibraryType.Movies, imageUrl = null)

fun testItem(
    id: String = "item",
    versions: List<MediaVersion> = listOf(testVersion()),
    positionSeconds: Double = 0.0,
    type: MediaItemType = MediaItemType.Movie,
    sourceId: SourceId = SourceId("server"),
    title: String = "Film $id",
    lastPlayedAt: Instant? = null,
    addedAt: Instant? = null,
    played: Boolean = false,
    runtimeSeconds: Double? = null,
    details: MediaDetails = MediaDetails(),
    providerIds: Map<String, String> = emptyMap(),
    seasonNumber: Int? = null,
    episodeNumber: Int? = null,
) = MediaItem(
    id = ItemId(id), sourceId = sourceId, type = type, title = title, year = 2024,
    overview = null, posterUrl = null, backdropUrl = null, userData = UserData(played, positionSeconds, lastPlayedAt), versions = versions,
    runtimeSeconds = runtimeSeconds, addedAt = addedAt, details = details, providerIds = providerIds,
    seasonNumber = seasonNumber, episodeNumber = episodeNumber,
)

fun testVersion(
    id: String = "version",
    name: String? = null,
    container: String = "mkv",
    bitrate: Long? = null,
    streams: List<MediaStream> = listOf(testStream(0, StreamType.Video, "hevc"), testStream(1, StreamType.Audio, "eac3")),
) = MediaVersion(id = VersionId(id), name = name, container = container, sizeBytes = null, bitrate = bitrate, streams = streams)

fun testStream(
    index: Int,
    type: StreamType,
    codec: String,
    dvProfile: DvProfile? = null,
    width: Int? = null,
    height: Int? = null,
    bitDepth: Int? = null,
    hdrFormat: HdrFormat? = null,
    language: String? = null,
    channels: Int? = null,
    isAtmos: Boolean = false,
    isDefault: Boolean = true,
    isForced: Boolean = false,
    isTextSubtitle: Boolean = false,
) = MediaStream(
    index = index, type = type, codec = codec, language = language, title = null, width = width, height = height,
    bitDepth = bitDepth, dvProfile = dvProfile, hdrFormat = hdrFormat, channels = channels, isAtmos = isAtmos, isDefault = isDefault, isForced = isForced,
    isExternal = false, isTextSubtitle = isTextSubtitle,
)
