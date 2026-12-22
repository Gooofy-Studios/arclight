package studio.gooofy.arclight.features.sources

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.features.sources.data.DefaultServerRepository
import studio.gooofy.arclight.features.sources.domain.LocatedServer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class DefaultServerRepositoryTest {
    private val server = LocatedServer(SourceKind.Emby, "http://emby.local:8096")
    private val sources = TestSources()
    private val repository = DefaultServerRepository(sources.connectors, sources.sessionStore, discovery = { emptyList() }, linking = sources.linking)

    @Test
    fun signsInWithThisDevicesId() = runTest {
        repository.addServer(server, "ahmed", "secret")

        val request = sources.connector.authRequests.single()
        assertEquals("http://emby.local:8096", request.baseUrl)
        assertEquals("ahmed", request.username)
        assertEquals(sources.sessionStore.deviceId, request.deviceId)
    }

    @Test
    fun savedServerSurvivesRestart() = runTest {
        val session = repository.addServer(server, "ahmed", "secret")

        assertEquals(listOf(session), SessionStore(sources.secureStore, sources.profiles).sessions.value)
    }

    @Test
    fun failedSignInSavesNothing() = runTest {
        sources.connector.failure = AppError.Unauthorized

        val error = assertFailsWith<AppException> { repository.addServer(server, "ahmed", "wrong") }

        assertEquals(AppError.Unauthorized, error.error)
        assertTrue(sources.sessionStore.sessions.value.isEmpty())
    }
}
