package studio.gooofy.arclight.features.library

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.ItemQuery
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testLibrary
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.library.data.DefaultLibraryRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DefaultLibraryRepositoryTest {
    private val session = testSession()
    private val sources = TestSources(session)
    private val repository = DefaultLibraryRepository(sources.access, sources.sessionStore)

    @Test
    fun readsLibrariesFromTheServer() = runTest {
        val movies = testLibrary(session.sourceId)
        sources.connector.libraries[session.sourceId] = listOf(movies)

        assertEquals(listOf(movies), repository.libraries(session.sourceId))
    }

    @Test
    fun requestsItemsOneHundredAtATime() = runTest {
        repository.items(session.sourceId, ItemId("folder"), startIndex = 100)

        assertEquals(ItemQuery(ItemId("folder"), startIndex = 100, limit = 100), sources.connector.itemQueries.single())
    }

    @Test
    fun removedServerStaysRemoved() {
        repository.removeServer(session.sourceId)

        assertTrue(repository.sessions.value.isEmpty())
        assertTrue(SessionStore(sources.secureStore, sources.profiles).sessions.value.isEmpty())
    }
}
