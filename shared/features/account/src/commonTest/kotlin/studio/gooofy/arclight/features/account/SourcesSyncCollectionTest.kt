package studio.gooofy.arclight.features.account

import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.model.SourceKind
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.testing.TestSources
import studio.gooofy.arclight.core.testing.testSession
import studio.gooofy.arclight.features.account.data.SourcesSyncCollection
import studio.gooofy.arclight.features.account.domain.Exported
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class SourcesSyncCollectionTest {
    private val home = testSession(id = "emby:https://den.example/emby:user-1").copy(username = "ahmed", password = "secret")
    private val key = home.sourceId.value

    private val thisDevice = TestSources()
    private val collection = SourcesSyncCollection(thisDevice.sessionStore, thisDevice.connectors, thisDevice.secureStore)

    private fun exportedFromAnotherDevice(): String {
        val other = TestSources(home)
        val exported = SourcesSyncCollection(other.sessionStore, other.connectors, other.secureStore).export(key)
        return assertIs<Exported.Present>(exported).value
    }

    @Test
    fun onlyServersWithSavedSignInsAreShared() {
        val sources = TestSources(home, testSession(id = "old"))
        val collection = SourcesSyncCollection(sources.sessionStore, sources.connectors, sources.secureStore)

        assertEquals(listOf(key), collection.localKeys())
        assertEquals(Exported.LocalOnly, collection.export("old"))
        assertEquals(Exported.Absent, collection.export("gone"))
    }

    @Test
    fun aSyncedServerSignsInAsThisDevice() = runTest {
        collection.apply(key, exportedFromAnotherDevice())
        collection.finish()

        val request = thisDevice.connector.authRequests.single()
        assertEquals(thisDevice.sessionStore.deviceId, request.deviceId)
        assertEquals("ahmed", request.username)
        assertEquals("secret", thisDevice.sessionStore.sessions.value.single().password)
    }

    @Test
    fun aServerHiddenByAnEarlierVersionComesBack() = runTest {
        val hidden = home.copy(sourceId = SourceId("/den.example/emby:user-1"), profileId = "emby:https:")
        thisDevice.sessionStore.saveSynced(hidden)

        val reopened = SessionStore(thisDevice.secureStore, thisDevice.profiles)

        assertEquals(listOf(home), reopened.sessions.value)
    }

    @Test
    fun aHiddenServerAddedAgainByHandIsNotDoubled() = runTest {
        thisDevice.sessionStore.saveSynced(home.copy(sourceId = SourceId("/den.example/emby:user-1"), profileId = "emby:https:", accessToken = "hidden"))
        thisDevice.sessionStore.saveSynced(home)

        val reopened = SessionStore(thisDevice.secureStore, thisDevice.profiles)

        assertEquals(listOf(home), reopened.allSessions)
    }

    @Test
    fun anUnreachableServerIsTriedAgainLater() = runTest {
        thisDevice.connector.failure = AppError.Unreachable
        collection.apply(key, exportedFromAnotherDevice())
        collection.finish()
        assertTrue(thisDevice.sessionStore.sessions.value.isEmpty())

        thisDevice.connector.failure = null
        collection.finish()

        assertEquals(listOf(key), thisDevice.sessionStore.sessions.value.map { it.sourceId.value })
    }

    @Test
    fun aServerSurvivesTheAppClosingDuringSignIn() = runTest {
        thisDevice.connector.authenticatesAfter = Job()
        collection.apply(key, exportedFromAnotherDevice())
        val signIn = launch { collection.finish() }
        runCurrent()
        signIn.cancelAndJoin()
        thisDevice.connector.authenticatesAfter = null

        SourcesSyncCollection(thisDevice.sessionStore, thisDevice.connectors, thisDevice.secureStore).finish()

        assertEquals(listOf(key), thisDevice.sessionStore.sessions.value.map { it.sourceId.value })
    }

    @Test
    fun anotherProfilesServerKeepsItsProfile() = runTest {
        val other = TestSources(home.copy(profileId = "kids"))
        val kidsKey = "kids/$key"
        val exported = SourcesSyncCollection(other.sessionStore, other.connectors, other.secureStore).export(kidsKey)

        collection.apply(kidsKey, assertIs<Exported.Present>(exported).value)
        collection.finish()

        val session = thisDevice.sessionStore.allSessions.single()
        assertEquals("kids", session.profileId)
        assertEquals(key, session.sourceId.value)
        assertEquals("${thisDevice.sessionStore.deviceId}-kids", thisDevice.connector.authRequests.single().deviceId)
        assertEquals(listOf(kidsKey), collection.localKeys())
    }

    @Test
    fun aRemovedServerIsRemovedHere() = runTest {
        collection.apply(key, exportedFromAnotherDevice())
        collection.finish()

        collection.apply(key, null)

        assertTrue(thisDevice.sessionStore.sessions.value.isEmpty())
    }

    @Test
    fun aLinkedServerSharesItsAccountInsteadOfAPassword() = runTest {
        val linked = testSession(id = "plex").copy(kind = SourceKind.Plex, username = "ahmed", accountToken = "account", serverId = "den-id")
        val other = TestSources(linked)
        val exported = SourcesSyncCollection(other.sessionStore, other.connectors, other.secureStore).export("plex")

        collection.apply("plex", assertIs<Exported.Present>(exported).value)
        collection.finish()

        val request = thisDevice.plex.authRequests.single()
        assertEquals("account" to "den-id", request.accountToken to request.serverId)
    }
}
