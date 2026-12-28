package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.gooofy.arclight.core.model.ItemFilters
import studio.gooofy.arclight.core.model.MediaItem
import studio.gooofy.arclight.core.model.MediaItemType

@Serializable
sealed interface HomeRow {
    @Serializable
    @SerialName("continue_watching")
    data object ContinueWatching : HomeRow

    @Serializable
    @SerialName("recently_added")
    data class RecentlyAdded(val library: String) : HomeRow

    @Serializable
    @SerialName("filtered")
    data class Filtered(val library: String, val filters: ItemFilters) : HomeRow

    @Serializable
    @SerialName("folder")
    data class Folder(val sourceId: String, val itemId: String, val name: String, val isPlaylist: Boolean) : HomeRow

    @Serializable
    @SerialName("title_list")
    data class Listed(val listId: String, val name: String) : HomeRow

    val isCustom: Boolean get() = this is Filtered || this is Folder || this is Listed
}

@Serializable
data class HomeRowSetting(val row: HomeRow, val shown: Boolean = true, val poster: RowPoster = RowPoster.Auto)

@Serializable
enum class RowPoster {
    @SerialName("auto") Auto,
    @SerialName("portrait") Portrait,
    @SerialName("landscape") Landscape,
}

fun RowPoster.isLandscape(items: List<MediaItem>): Boolean = when (this) {
    RowPoster.Auto -> items.count { it.type in PORTRAIT_TYPES } * 2 < items.size
    RowPoster.Portrait -> false
    RowPoster.Landscape -> true
}

private val PORTRAIT_TYPES = setOf(MediaItemType.Movie, MediaItemType.Series, MediaItemType.Season, MediaItemType.Collection, MediaItemType.Playlist)

interface HomeLayoutRepository {
    val saved: StateFlow<List<HomeRowSetting>?>
    val hidden: StateFlow<Set<HiddenItem>>
    val server: StateFlow<String?>

    fun save(rows: List<HomeRowSetting>)
    fun setHidden(item: HiddenItem, isHidden: Boolean)
    fun chooseServer(sourceId: String?)
}

@Serializable
data class HiddenItem(val row: HomeRow, val sourceId: String, val itemId: String)

fun List<MediaItem>.withoutHidden(row: HomeRow, hidden: Collection<HiddenItem>): List<MediaItem> {
    val keys = hidden.filter { it.row == row }.mapTo(mutableSetOf()) { it.sourceId to it.itemId }
    return if (keys.isEmpty()) this else filterNot { (it.sourceId.value to it.id.value) in keys }
}

object HomeLayout {
    fun rows(saved: List<HomeRowSetting>?, libraries: List<LibraryGroup>): List<HomeRowSetting> {
        val defaults = defaults(libraries)
        if (saved == null) return defaults
        val savedRows = saved.mapTo(mutableSetOf()) { it.row }
        return saved + defaults.filterNot { it.row in savedRows }
    }

    private fun defaults(libraries: List<LibraryGroup>): List<HomeRowSetting> =
        (listOf(HomeRow.ContinueWatching) + libraries.map { HomeRow.RecentlyAdded(it.name) })
            .map(::HomeRowSetting)
}
