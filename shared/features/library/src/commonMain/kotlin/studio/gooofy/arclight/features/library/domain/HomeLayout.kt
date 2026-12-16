package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import studio.gooofy.arclight.core.model.ItemFilters

@Serializable
sealed interface HomeRow {
    @Serializable
    @SerialName("continue_watching")
    data object ContinueWatching : HomeRow

    @Serializable
    @SerialName("next_up")
    data object NextUp : HomeRow

    @Serializable
    @SerialName("my_library")
    data object MyLibrary : HomeRow

    @Serializable
    @SerialName("recently_added")
    data class RecentlyAdded(val library: String) : HomeRow

    @Serializable
    @SerialName("filtered")
    data class Filtered(val library: String, val filters: ItemFilters) : HomeRow

    @Serializable
    @SerialName("folder")
    data class Folder(val sourceId: String, val itemId: String, val name: String, val isPlaylist: Boolean) : HomeRow

    val isCustom: Boolean get() = this is Filtered || this is Folder
}

@Serializable
data class HomeRowSetting(val row: HomeRow, val shown: Boolean = true)

interface HomeLayoutRepository {
    val saved: StateFlow<List<HomeRowSetting>?>

    fun save(rows: List<HomeRowSetting>)
}

object HomeLayout {
    fun rows(saved: List<HomeRowSetting>?, libraries: List<LibraryGroup>): List<HomeRowSetting> {
        val defaults = defaults(libraries)
        if (saved == null) return defaults
        val savedRows = saved.mapTo(mutableSetOf()) { it.row }
        return saved + defaults.filterNot { it.row in savedRows }
    }

    private fun defaults(libraries: List<LibraryGroup>): List<HomeRowSetting> =
        (listOf(HomeRow.ContinueWatching, HomeRow.NextUp, HomeRow.MyLibrary) + libraries.map { HomeRow.RecentlyAdded(it.name) })
            .map(::HomeRowSetting)
}
