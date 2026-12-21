package studio.gooofy.arclight.features.library

import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.library.data.DefaultHomeLayoutRepository
import studio.gooofy.arclight.features.library.domain.HiddenItem
import studio.gooofy.arclight.features.library.domain.HomeRow
import studio.gooofy.arclight.features.library.domain.HomeRowSetting
import kotlin.test.Test
import kotlin.test.assertEquals

class HomeLayoutStorageTest {
    @Test
    fun rowsThisVersionDoesNotKnowAreSkipped() {
        val store = InMemoryPreferenceStore().apply {
            putString("home_layout", """[{"row":{"type":"next_up"}},{"row":{"type":"continue_watching"},"shown":false}]""")
        }

        assertEquals(listOf(HomeRowSetting(HomeRow.ContinueWatching, shown = false)), DefaultHomeLayoutRepository(store).saved.value)
    }

    @Test
    fun chosenServerIsStoredAndReloaded() {
        val store = InMemoryPreferenceStore()
        DefaultHomeLayoutRepository(store).chooseServer("office")
        assertEquals("office", DefaultHomeLayoutRepository(store).server.value)

        DefaultHomeLayoutRepository(store).chooseServer(null)
        assertEquals(null, DefaultHomeLayoutRepository(store).server.value)
    }

    @Test
    fun hiddenItemsAreStoredAndReloaded() {
        val store = InMemoryPreferenceStore()
        val item = HiddenItem(HomeRow.ContinueWatching, "server", "movie")
        DefaultHomeLayoutRepository(store).setHidden(item, isHidden = true)

        assertEquals(setOf(item), DefaultHomeLayoutRepository(store).hidden.value)
    }
}
