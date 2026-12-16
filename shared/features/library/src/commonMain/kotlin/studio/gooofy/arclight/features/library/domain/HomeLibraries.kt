package studio.gooofy.arclight.features.library.domain

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.Library
import studio.gooofy.arclight.core.model.SourceSession

class HomeLibraries(val sessions: List<SourceSession>, val libraries: List<LibraryGroup>) {
    fun serverNames(row: HomeRow): List<String> = when (row) {
        is HomeRow.RecentlyAdded -> serverNames(row.library)
        is HomeRow.Filtered -> serverNames(row.library)
        is HomeRow.Folder -> sessions.filter { it.sourceId.value == row.sourceId }.map { it.name }
        else -> emptyList()
    }

    fun rows(layout: HomeLayoutRepository): List<HomeRowSetting> = HomeLayout.rows(layout.saved.value, libraries)

    private fun serverNames(library: String): List<String> {
        val sources = libraries.firstOrNull { it.name.equals(library, ignoreCase = true) }?.libraries?.map { it.sourceId }.orEmpty()
        return sessions.filter { it.sourceId in sources }.map { it.name }
    }

    companion object {
        suspend fun load(repository: LibraryRepository): HomeLibraries = coroutineScope {
            val sessions = repository.sessions.value
            val libraries = sessions.map { async { librariesOrEmpty(repository, it) } }.awaitAll().flatten()
            HomeLibraries(sessions, LibraryGroup.group(libraries))
        }

        private suspend fun librariesOrEmpty(repository: LibraryRepository, session: SourceSession): List<Library> = try {
            repository.libraries(session.sourceId)
        } catch (_: AppException) {
            emptyList()
        }
    }
}
