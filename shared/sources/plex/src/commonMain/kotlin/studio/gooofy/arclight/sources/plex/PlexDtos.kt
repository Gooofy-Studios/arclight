package studio.gooofy.arclight.sources.plex

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
internal data class PinDto(val id: Long, val code: String, val authToken: String? = null)

@Serializable
internal data class AccountDto(val uuid: String, val title: String = "", val username: String? = null, val authToken: String? = null)

@Serializable
internal data class HomeDto(val users: List<HomeUserDto> = emptyList())

@Serializable
internal data class HomeUserDto(val uuid: String, val title: String = "", val protected: Boolean = false)

@Serializable
internal data class ResourceDto(
    val name: String,
    val clientIdentifier: String,
    val provides: String = "",
    val accessToken: String? = null,
    val owned: Boolean = true,
    val sourceTitle: String? = null,
    val httpsRequired: Boolean = false,
    val connections: List<ConnectionDto> = emptyList(),
)

@Serializable
internal data class ConnectionDto(
    val address: String,
    val port: Int,
    val uri: String,
    val local: Boolean = false,
    val relay: Boolean = false,
    @SerialName("IPv6") val isIpv6: Boolean = false,
)

@Serializable
internal data class ContainerResponseDto(@SerialName("MediaContainer") val container: ContainerDto = ContainerDto())

@Serializable
internal data class ContainerDto(
    val size: Int = 0,
    val totalSize: Int? = null,
    val machineIdentifier: String? = null,
    @SerialName("Metadata") val metadata: List<MetadataDto> = emptyList(),
    @SerialName("Directory") val directories: List<DirectoryDto> = emptyList(),
    @SerialName("SearchResult") val searchResults: List<SearchResultDto> = emptyList(),
)

@Serializable
internal data class SearchResultDto(
    @SerialName("Metadata") val metadata: MetadataDto? = null,
    @SerialName("Directory") val directory: DirectoryDto? = null,
)

@Serializable
internal data class DirectoryDto(
    val key: String? = null,
    val type: String? = null,
    val title: String? = null,
    val composite: String? = null,
    val id: Long? = null,
    val tag: String? = null,
    val thumb: String? = null,
)

@Serializable
internal data class MetadataDto(
    val ratingKey: String = "",
    val type: String = "",
    val subtype: String? = null,
    val title: String = "",
    val titleSort: String? = null,
    val summary: String? = null,
    val year: Int? = null,
    val index: Int? = null,
    val parentIndex: Int? = null,
    val parentRatingKey: String? = null,
    val grandparentRatingKey: String? = null,
    val parentTitle: String? = null,
    val grandparentTitle: String? = null,
    val thumb: String? = null,
    val art: String? = null,
    val composite: String? = null,
    val parentThumb: String? = null,
    val grandparentThumb: String? = null,
    val grandparentArt: String? = null,
    val duration: Long? = null,
    val viewOffset: Long? = null,
    val viewCount: Int? = null,
    val lastViewedAt: Long? = null,
    val addedAt: Long? = null,
    val leafCount: Int? = null,
    val viewedLeafCount: Int? = null,
    val childCount: Int? = null,
    val contentRating: String? = null,
    val rating: Double? = null,
    val ratingImage: String? = null,
    val audienceRating: Double? = null,
    val originallyAvailableAt: String? = null,
    val librarySectionID: Int? = null,
    @SerialName("Media") val media: List<MediaDto> = emptyList(),
    @SerialName("Genre") val genres: List<TagDto> = emptyList(),
    @SerialName("Role") val roles: List<TagDto> = emptyList(),
    @SerialName("Collection") val collections: List<TagDto> = emptyList(),
    @SerialName("Guid") val guids: List<GuidDto> = emptyList(),
    @SerialName("Rating") val ratings: List<RatingDto> = emptyList(),
    @SerialName("Image") val images: List<ImageDto> = emptyList(),
    @SerialName("Chapter") val chapters: List<ChapterDto> = emptyList(),
    @SerialName("Marker") val markers: List<MarkerDto> = emptyList(),
    @SerialName("OnDeck") val onDeck: OnDeckDto? = null,
)

@Serializable
internal data class OnDeckDto(@SerialName("Metadata") val metadata: JsonElement? = null)

@Serializable
internal data class TagDto(val id: Long? = null, val tag: String = "", val role: String? = null, val thumb: String? = null)

@Serializable
internal data class GuidDto(val id: String)

@Serializable
internal data class RatingDto(val image: String = "", val value: Double = 0.0, val type: String = "")

@Serializable
internal data class ImageDto(val type: String = "", val url: String = "")

@Serializable
internal data class ChapterDto(val tag: String? = null, val startTimeOffset: Long = 0, val thumb: String? = null)

@Serializable
internal data class MarkerDto(val type: String = "", val startTimeOffset: Long = 0, val endTimeOffset: Long? = null)

@Serializable
internal data class MediaDto(
    val id: Long = 0,
    val container: String? = null,
    val bitrate: Long? = null,
    val aspectRatio: Double? = null,
    @SerialName("Part") val parts: List<PartDto> = emptyList(),
)

@Serializable
internal data class PartDto(
    val id: Long = 0,
    val key: String = "",
    val file: String? = null,
    val size: Long? = null,
    val container: String? = null,
    @SerialName("Stream") val streams: List<StreamDto> = emptyList(),
)

@Serializable
internal data class StreamDto(
    val id: Long = 0,
    val streamType: Int = 0,
    val index: Int? = null,
    val key: String? = null,
    val codec: String? = null,
    val language: String? = null,
    val languageCode: String? = null,
    val title: String? = null,
    val displayTitle: String? = null,
    val extendedDisplayTitle: String? = null,
    val default: Boolean = false,
    val forced: Boolean = false,
    val hearingImpaired: Boolean = false,
    val bitrate: Long? = null,
    val bitDepth: Int? = null,
    val width: Int? = null,
    val height: Int? = null,
    val profile: String? = null,
    val level: Double? = null,
    val frameRate: Double? = null,
    val scanType: String? = null,
    val colorPrimaries: String? = null,
    val colorTrc: String? = null,
    val channels: Int? = null,
    val audioChannelLayout: String? = null,
    val samplingRate: Int? = null,
    @SerialName("DOVIPresent") val hasDolbyVision: Boolean = false,
    @SerialName("DOVIProfile") val dolbyVisionProfile: Int? = null,
    @SerialName("DOVILevel") val dolbyVisionLevel: Int? = null,
    @SerialName("DOVIBLCompatID") val dolbyVisionCompatibilityId: Int? = null,
)
