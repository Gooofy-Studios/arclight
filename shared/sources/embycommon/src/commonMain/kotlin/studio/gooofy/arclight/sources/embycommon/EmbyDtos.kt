package studio.gooofy.arclight.sources.embycommon

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.gooofy.arclight.core.model.Suggestion
import studio.gooofy.arclight.core.model.SuggestionReason

@Serializable
internal data class AuthenticateByNameRequest(
    @SerialName("Username") val username: String,
    @SerialName("Pw") val password: String,
)

@Serializable
internal data class AuthenticationResultDto(
    @SerialName("User") val user: UserDto,
    @SerialName("AccessToken") val accessToken: String,
)

@Serializable
internal data class UserDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("Policy") val policy: UserPolicyDto? = null,
)

@Serializable
internal data class UserPolicyDto(
    @SerialName("IsAdministrator") val isAdministrator: Boolean = false,
)

@Serializable
internal data class RemoteImagesDto(
    @SerialName("Images") val images: List<RemoteImageDto> = emptyList(),
)

@Serializable
internal data class RemoteImageDto(
    @SerialName("Url") val url: String? = null,
    @SerialName("ThumbnailUrl") val thumbnailUrl: String? = null,
    @SerialName("ProviderName") val providerName: String? = null,
    @SerialName("Width") val width: Int? = null,
    @SerialName("Height") val height: Int? = null,
)

@Serializable
internal data class PublicUserDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("HasPassword") val hasPassword: Boolean = true,
)

@Serializable
internal data class SystemInfoDto(
    @SerialName("ServerName") val serverName: String? = null,
    @SerialName("Id") val id: String? = null,
    @SerialName("ProductName") val productName: String? = null,
    @SerialName("LocalAddress") val localAddress: String? = null,
    @SerialName("LocalAddresses") val localAddresses: List<String> = emptyList(),
    @SerialName("WanAddress") val wanAddress: String? = null,
    @SerialName("RemoteAddresses") val remoteAddresses: List<String> = emptyList(),
) {
    val addresses: List<String>
        get() = (listOfNotNull(localAddress) + localAddresses + listOfNotNull(wanAddress) + remoteAddresses).map(::normalizeBaseUrl).distinct()
}

@Serializable
internal data class ItemsResultDto(
    @SerialName("Items") val items: List<BaseItemDto> = emptyList(),
    @SerialName("TotalRecordCount") val totalRecordCount: Int = 0,
)

@Serializable
internal data class RecommendationDto(
    @SerialName("Items") val items: List<BaseItemDto> = emptyList(),
    @SerialName("RecommendationType") val type: String? = null,
    @SerialName("BaselineItemName") val baselineItemName: String? = null,
) {
    val suggestion: Suggestion
        get() = Suggestion(reason, baselineItemName)

    private val reason: SuggestionReason?
        get() = when (type) {
            "SimilarToRecentlyPlayed" -> SuggestionReason.Watched
            "SimilarToLikedItem" -> SuggestionReason.Liked
            "HasDirectorFromRecentlyPlayed", "HasLikedDirector" -> SuggestionReason.Director
            "HasActorFromRecentlyPlayed", "HasLikedActor" -> SuggestionReason.Actor
            else -> null
        }
}

@Serializable
internal data class BaseItemDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String? = null,
    @SerialName("SortName") val sortName: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("IsFolder") val isFolder: Boolean = false,
    @SerialName("CollectionType") val collectionType: String? = null,
    @SerialName("ProductionYear") val productionYear: Int? = null,
    @SerialName("Overview") val overview: String? = null,
    @SerialName("ImageTags") val imageTags: Map<String, String> = emptyMap(),
    @SerialName("BackdropImageTags") val backdropImageTags: List<String> = emptyList(),
    @SerialName("UserData") val userData: UserDataDto? = null,
    @SerialName("MediaSources") val mediaSources: List<MediaSourceDto> = emptyList(),
    @SerialName("SeriesName") val seriesName: String? = null,
    @SerialName("ParentIndexNumber") val parentIndexNumber: Int? = null,
    @SerialName("IndexNumber") val indexNumber: Int? = null,
    @SerialName("RunTimeTicks") val runTimeTicks: Long? = null,
    @SerialName("DateCreated") val dateCreated: String? = null,
    @SerialName("ParentThumbItemId") val parentThumbItemId: String? = null,
    @SerialName("ParentThumbImageTag") val parentThumbImageTag: String? = null,
    @SerialName("ParentBackdropItemId") val parentBackdropItemId: String? = null,
    @SerialName("ParentBackdropImageTags") val parentBackdropImageTags: List<String> = emptyList(),
    @SerialName("ParentLogoItemId") val parentLogoItemId: String? = null,
    @SerialName("ParentLogoImageTag") val parentLogoImageTag: String? = null,
    @SerialName("RemoteTrailers") val remoteTrailers: List<RemoteTrailerDto> = emptyList(),
    @SerialName("OfficialRating") val officialRating: String? = null,
    @SerialName("CommunityRating") val communityRating: Double? = null,
    @SerialName("CriticRating") val criticRating: Double? = null,
    @SerialName("ProductionLocations") val productionLocations: List<String> = emptyList(),
    @SerialName("PremiereDate") val premiereDate: String? = null,
    @SerialName("EndDate") val endDate: String? = null,
    @SerialName("Status") val status: String? = null,
    @SerialName("ChildCount") val childCount: Int? = null,
    @SerialName("SeriesId") val seriesId: String? = null,
    @SerialName("SeriesPrimaryImageTag") val seriesPrimaryImageTag: String? = null,
    @SerialName("SeasonId") val seasonId: String? = null,
    @SerialName("People") val people: List<PersonDto> = emptyList(),
    @SerialName("Chapters") val chapters: List<ChapterDto> = emptyList(),
    @SerialName("ExtraType") val extraType: String? = null,
    @SerialName("Genres") val genres: List<String> = emptyList(),
    @SerialName("ProviderIds") val providerIds: Map<String, String> = emptyMap(),
)

@Serializable
internal data class RemoteTrailerDto(
    @SerialName("Url") val url: String? = null,
)

@Serializable
internal data class PersonDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String,
    @SerialName("Role") val role: String? = null,
    @SerialName("Type") val type: String? = null,
    @SerialName("PrimaryImageTag") val primaryImageTag: String? = null,
)

@Serializable
internal data class ChapterDto(
    @SerialName("StartPositionTicks") val startPositionTicks: Long = 0,
    @SerialName("Name") val name: String? = null,
    @SerialName("MarkerType") val markerType: String? = null,
    @SerialName("ImageTag") val imageTag: String? = null,
    @SerialName("ChapterIndex") val chapterIndex: Int? = null,
)

@Serializable
internal data class UserDataDto(
    @SerialName("Played") val played: Boolean = false,
    @SerialName("PlaybackPositionTicks") val playbackPositionTicks: Long = 0,
    @SerialName("LastPlayedDate") val lastPlayedDate: String? = null,
    @SerialName("IsFavorite") val isFavorite: Boolean = false,
)

@Serializable
internal data class MediaSourceDto(
    @SerialName("Id") val id: String,
    @SerialName("Name") val name: String? = null,
    @SerialName("Container") val container: String? = null,
    @SerialName("Size") val size: Long? = null,
    @SerialName("Bitrate") val bitrate: Long? = null,
    @SerialName("MediaStreams") val mediaStreams: List<MediaStreamDto> = emptyList(),
)

@Serializable
internal data class MediaStreamDto(
    @SerialName("Index") val index: Int,
    @SerialName("Type") val type: String,
    @SerialName("Codec") val codec: String? = null,
    @SerialName("Profile") val profile: String? = null,
    @SerialName("Language") val language: String? = null,
    @SerialName("Title") val title: String? = null,
    @SerialName("DisplayTitle") val displayTitle: String? = null,
    @SerialName("Width") val width: Int? = null,
    @SerialName("Height") val height: Int? = null,
    @SerialName("BitDepth") val bitDepth: Int? = null,
    @SerialName("Channels") val channels: Int? = null,
    @SerialName("IsDefault") val isDefault: Boolean = false,
    @SerialName("IsForced") val isForced: Boolean = false,
    @SerialName("IsExternal") val isExternal: Boolean = false,
    @SerialName("IsTextSubtitleStream") val isTextSubtitleStream: Boolean = false,
    @SerialName("VideoRange") val videoRange: String? = null,
    @SerialName("VideoRangeType") val videoRangeType: String? = null,
    @SerialName("ExtendedVideoType") val extendedVideoType: String? = null,
    @SerialName("ExtendedVideoSubType") val extendedVideoSubType: String? = null,
    @SerialName("DvProfile") val dvProfile: Int? = null,
    @SerialName("DvLevel") val dvLevel: Int? = null,
    @SerialName("DvBlSignalCompatibilityId") val dvBlSignalCompatibilityId: Int? = null,
    @SerialName("DisplayLanguage") val displayLanguage: String? = null,
    @SerialName("Level") val level: Double? = null,
    @SerialName("AspectRatio") val aspectRatio: String? = null,
    @SerialName("AverageFrameRate") val averageFrameRate: Double? = null,
    @SerialName("RealFrameRate") val realFrameRate: Double? = null,
    @SerialName("BitRate") val bitRate: Long? = null,
    @SerialName("ColorPrimaries") val colorPrimaries: String? = null,
    @SerialName("ColorTransfer") val colorTransfer: String? = null,
    @SerialName("IsInterlaced") val isInterlaced: Boolean = false,
    @SerialName("ChannelLayout") val channelLayout: String? = null,
    @SerialName("SampleRate") val sampleRate: Int? = null,
    @SerialName("IsHearingImpaired") val isHearingImpaired: Boolean = false,
)

@Serializable
internal data class PlaybackProgressDto(
    @SerialName("PlaySessionId") val playSessionId: String,
    @SerialName("ItemId") val itemId: String,
    @SerialName("MediaSourceId") val mediaSourceId: String,
    @SerialName("PositionTicks") val positionTicks: Long,
    @SerialName("IsPaused") val isPaused: Boolean,
    @SerialName("CanSeek") val canSeek: Boolean = true,
    @SerialName("PlayMethod") val playMethod: String = "DirectPlay",
)
