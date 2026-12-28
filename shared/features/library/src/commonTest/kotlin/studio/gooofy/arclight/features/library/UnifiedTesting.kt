package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.library.data.DefaultUnifiedLibraryRepository
import studio.gooofy.arclight.features.library.data.UnifiedCopyFinder
import studio.gooofy.arclight.features.library.domain.LibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedLibraryRepository
import studio.gooofy.arclight.features.library.domain.UnifiedTitles

internal class Unified(val repository: LibraryRepository, val settings: UnifiedLibraryRepository = DefaultUnifiedLibraryRepository(InMemoryPreferenceStore())) {
    val titles = UnifiedTitles(repository, settings)
    val finder = UnifiedCopyFinder(repository, settings, titles)
}
