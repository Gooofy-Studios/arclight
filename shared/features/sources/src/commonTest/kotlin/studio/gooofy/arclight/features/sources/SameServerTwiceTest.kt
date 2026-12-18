package studio.gooofy.arclight.features.sources

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ServerProbe
import studio.gooofy.arclight.core.model.ServerUser
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.sources.data.DefaultServerRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class SameServerTwiceTest {
    private val address = "http://192.168.1.11:8096"
    private val sources = TestSources(testSession(id = "added").copy(serverId = "added-id", userId = "ahmed-id")).apply {
        connector.probes[address] = ServerProbe("added-id", emptyList())
        connector.publicUsers[address] = listOf(ServerUser("ahmed-id", "ahmed", hasPassword = false), ServerUser("guest-id", "guest", hasPassword = false))
    }

    @Test
    fun debugBuildsAddTheSameServerWithAnotherUser() = runTest {
        val repository = repository(allowsOtherUsers = true)

        repository.checkNotAdded(address)
        repository.addServer(address, "guest", "")

        assertEquals(listOf("ahmed-id", "guest-id"), sources.sessionStore.sessions.value.map { it.userId })
    }

    @Test
    fun debugBuildsStillRefuseTheSameUserTwice() = runTest {
        val error = assertFailsWith<AppException> { repository(allowsOtherUsers = true).addServer(address, "ahmed", "") }

        assertEquals(AppError.AlreadyAdded, error.error)
    }

    @Test
    fun releaseBuildsRefuseTheSameServerForAnyUser() = runTest {
        val error = assertFailsWith<AppException> { repository(allowsOtherUsers = false).addServer(address, "guest", "") }

        assertEquals(AppError.AlreadyAdded, error.error)
    }

    private fun repository(allowsOtherUsers: Boolean) =
        DefaultServerRepository(sources.connectors, sources.sessionStore, allowsOtherUsers) { emptyList() }
}
