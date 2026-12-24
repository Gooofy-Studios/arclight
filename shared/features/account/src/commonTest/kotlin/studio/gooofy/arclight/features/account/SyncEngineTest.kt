package studio.gooofy.arclight.features.account

import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AccountLink
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.storage.PendingEdits
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.InMemorySecureStore
import studio.gooofy.arclight.features.account.data.DefaultAccountRepository
import studio.gooofy.arclight.features.account.data.DefaultSyncEngine
import studio.gooofy.arclight.features.account.data.StoredSyncChoices
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.SwitchAnswer
import studio.gooofy.arclight.features.account.domain.SyncProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SyncEngineTest {
    private var clock = 1_000L
    private val backend = FakeSyncBackend { clock }
    private val settings = FakeCollection()
    private val preferences = InMemoryPreferenceStore()
    private val edits = PendingEdits(preferences) { clock }
    private val accountBackend = FakeAccountBackend().apply { accounts["1111222233334444@test"] = "user-1" }
    private val accounts = DefaultAccountRepository(accountBackend, FakeAccountCrypto(mutableListOf("5555666677778888")), InMemorySecureStore(), AccountLink.None)
    private val cipher = FakeSyncCipher("vault-1111222233334444")
    private val choices = StoredSyncChoices(InMemoryPreferenceStore())

    private fun TestScope.engine(pro: ProAccess = ProAccess.Unlocked) =
        DefaultSyncEngine(accounts, pro, backend, FakeAccountCrypto(mutableListOf()), listOf(settings), choices, edits, preferences, backgroundScope) { clock }
            .also { it.start() }

    private fun TestScope.settle() {
        runCurrent()
        advanceTimeBy(SETTLE_MS)
        runCurrent()
    }

    private val servers = FakeCollection("sources", SyncGroup.Servers)

    private fun TestScope.engineAfterAnotherAccount(): DefaultSyncEngine {
        preferences.putString("sync_account", "user-0")
        servers.values["old"] = "http://old"
        settings.values["theme"] = "storm"
        edits.edited("sources", "gone")
        return DefaultSyncEngine(accounts, ProAccess.Unlocked, backend, FakeAccountCrypto(mutableListOf()), listOf(servers, settings), choices, edits, preferences, backgroundScope) { clock }
            .also { it.start() }
    }

    private fun remoteServer(key: String) =
        backend.put("sources", cipher.itemKey("sources", key), cipher.seal("""{"key":"$key","value":"http://$key"}"""))

    private fun uploaded() = backend.rows.values.map { cipher.open(it.payload) }

    private suspend fun signIn() = accounts.signIn(AccountNumber.parse("1111222233334444")!!)

    private fun remote(key: String, value: String) =
        backend.put("settings", cipher.itemKey("settings", key), cipher.seal("""{"key":"$key","value":"$value"}"""))

    @Test
    fun syncReportsProgressThenGoesIdle() = runTest {
        settings.values["theme"] = "storm"
        remote("volume", "loud")
        val engine = engine()
        val seen = mutableListOf<SyncProgress?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { engine.progress.collect { seen += it } }

        signIn()
        settle()

        assertTrue(SyncProgress(done = 2, total = 2) in seen)
        assertNull(engine.progress.value)
    }

    @Test
    fun signingInUploadsWhatThisDeviceHas() = runTest {
        settings.values["theme"] = "storm"
        engine()

        signIn()
        settle()

        val row = backend.rows.values.single()
        assertEquals("""{"key":"theme","value":"storm"}""", cipher.open(row.payload))
        assertTrue(edits.edits.value.isEmpty())
    }

    @Test
    fun theAccountsSettingsWinOverOnesFromBeforeSigningIn() = runTest {
        settings.values["theme"] = "storm"
        remote("theme", "charcoal")
        engine()

        signIn()
        settle()

        assertEquals("charcoal", settings.values["theme"])
    }

    @Test
    fun aLaterChangeHereIsPushed() = runTest {
        engine()
        signIn()
        settle()

        clock += 1_000
        settings.values["subtitles"] = "large"
        edits.edited("settings", "subtitles")
        settle()

        assertEquals("""{"key":"subtitles","value":"large"}""", cipher.open(backend.rows.values.single().payload))
    }

    @Test
    fun aNewerChangeFromAnotherDeviceArrivesOnResume() = runTest {
        val engine = engine()
        signIn()
        settle()

        clock += 1_000
        remote("subtitles", "small")
        engine.resume()
        settle()

        assertEquals("small", settings.values["subtitles"])
    }

    @Test
    fun aChangeFromAnotherDeviceArrivesWhileTheAppIsOpen() = runTest {
        val engine = engine()
        signIn()
        engine.resume()
        settle()

        clock += 1_000
        remote("subtitles", "small")
        backend.changes.emit(Unit)
        settle()

        assertEquals("small", settings.values["subtitles"])
    }

    @Test
    fun aPausedAppStopsListening() = runTest {
        val engine = engine()
        signIn()
        engine.resume()
        settle()
        assertEquals(1, backend.changes.subscriptionCount.value)

        engine.pause()
        settle()

        assertEquals(0, backend.changes.subscriptionCount.value)
    }

    @Test
    fun aChangeSentFromHereIsNotAppliedAgain() = runTest {
        settings.values["theme"] = "storm"
        val engine = engine()
        signIn()
        settle()

        engine.resume()
        settle()

        assertTrue(settings.applied.isEmpty())
    }

    @Test
    fun settingsTurnedOffBeforeTheSplitStayOff() {
        val store = InMemoryPreferenceStore().apply { putString("sync_settings", "off") }

        assertEquals(setOf(SyncGroup.Servers, SyncGroup.Trakt), StoredSyncChoices(store).enabled.value)
    }

    @Test
    fun turningServersOffLeavesTraktOnAfterARestart() {
        val store = InMemoryPreferenceStore()
        StoredSyncChoices(store).set(SyncGroup.Servers, enabled = false)

        assertEquals(SyncGroup.entries.toSet() - SyncGroup.Servers, StoredSyncChoices(store).enabled.value)
    }

    @Test
    fun anUnpushedChangeHereBeatsAnOlderRemoteOne() = runTest {
        remote("subtitles", "small")
        clock += 1_000
        settings.values["subtitles"] = "large"
        edits.edited("settings", "subtitles")
        engine()

        signIn()
        settle()

        assertEquals("large", settings.values["subtitles"])
        assertEquals("""{"key":"subtitles","value":"large"}""", cipher.open(backend.rows.values.single().payload))
    }

    @Test
    fun aRemovalReachesOtherDevices() = runTest {
        settings.values["server"] = "home"
        engine()
        signIn()
        settle()

        clock += 1_000
        backend.put("settings", cipher.itemKey("settings", "server"), cipher.seal("""{"key":"server"}"""), deleted = true)
        val other = FakeCollection().apply { values["server"] = "home" }
        DefaultSyncEngine(accounts, ProAccess.Unlocked, backend, FakeAccountCrypto(mutableListOf()), listOf(other), StoredSyncChoices(InMemoryPreferenceStore()), PendingEdits(InMemoryPreferenceStore()), InMemoryPreferenceStore(), backgroundScope).start()
        settle()

        assertNull(other.values["server"])
    }

    @Test
    fun aGroupTurnedOffNeitherSendsNorReceives() = runTest {
        choices.set(SyncGroup.Playback, enabled = false)
        settings.values["theme"] = "storm"
        remote("subtitles", "small")
        engine()

        signIn()
        settle()

        assertEquals(1, backend.rows.size)
        assertNull(settings.values["subtitles"])
    }

    @Test
    fun aGroupTurnedBackOnCatchesUp() = runTest {
        choices.set(SyncGroup.Playback, enabled = false)
        settings.values["theme"] = "storm"
        remote("subtitles", "small")
        engine()
        signIn()
        settle()

        choices.set(SyncGroup.Playback, enabled = true)
        settle()

        assertEquals("small", settings.values["subtitles"])
        assertEquals(2, backend.rows.size)
    }

    @Test
    fun localOnlyItemsStayOnTheDevice() = runTest {
        settings.values["server"] = "home"
        settings.localOnly += "server"
        engine()

        signIn()
        settle()

        assertTrue(backend.rows.isEmpty())
    }

    @Test
    fun nothingSyncsWithoutPro() = runTest {
        settings.values["theme"] = "storm"
        remote("subtitles", "small")
        engine(ProAccess.Locked)

        signIn()
        settle()

        assertEquals(1, backend.rows.size)
        assertNull(settings.values["subtitles"])
    }

    @Test
    fun accessIsRenewedOnlyWhenItRunsOut() = runTest {
        backend.paidUntil = clock + 1_000
        val engine = engine()
        signIn()
        settle()
        engine.resume()
        settle()
        assertEquals(1, backend.renewals)

        clock += 1_000
        engine.resume()
        settle()

        assertEquals(2, backend.renewals)
    }

    @Test
    fun changesWaitWhileTheServerSaysPaymentIsNeeded() = runTest {
        backend.paidUntil = null
        settings.values["theme"] = "storm"
        val engine = engine()
        signIn()
        settle()
        assertTrue(backend.rows.isEmpty())

        backend.paidUntil = Long.MAX_VALUE
        engine.resume()
        settle()

        assertEquals(1, backend.rows.size)
    }

    @Test
    fun resumingSignsOutOfAnAccountDeletedElsewhere() = runTest {
        val engine = engine()
        signIn()
        settle()
        accountBackend.error = AccountError.Network
        engine.resume()
        settle()
        assertNotNull(accounts.account.value)

        accountBackend.error = null
        accountBackend.accounts.clear()
        engine.resume()
        settle()

        assertNull(accounts.account.value)
    }

    private companion object {
        const val SETTLE_MS = 5_000L
    }

    @Test
    fun switchingAccountsWaitsForAnAnswer() = runTest {
        remoteServer("new")
        val engine = engineAfterAnotherAccount()

        signIn()
        settle()
        engine.sync()

        assertTrue(engine.asksAboutSwitch.value)
        assertEquals(1, backend.rows.size)
        assertEquals(setOf("old"), servers.values.keys)
    }

    @Test
    fun addingTheDeviceToTheNewAccountMergesBoth() = runTest {
        remoteServer("new")
        val engine = engineAfterAnotherAccount()
        signIn()
        settle()

        engine.answerSwitch(SwitchAnswer.AddDevice)
        settle()

        assertFalse(engine.asksAboutSwitch.value)
        assertEquals(setOf("old", "new"), servers.values.keys)
        assertTrue(uploaded().any { "http://old" in it })
    }

    @Test
    fun keepingOnlyTheAccountRemovesTheDevicesServersAndUploadsNothing() = runTest {
        remoteServer("new")
        val engine = engineAfterAnotherAccount()
        signIn()
        settle()

        engine.answerSwitch(SwitchAnswer.AccountOnly)
        settle()

        assertEquals(setOf("new"), servers.values.keys)
        assertEquals("storm", settings.values["theme"])
        assertEquals(1, backend.rows.size)
        assertTrue(edits.edits.value.isEmpty())
        assertEquals("user-1", preferences.getString("sync_account"))
    }

    @Test
    fun aServerInBothAccountsStays() = runTest {
        remoteServer("old")
        val engine = engineAfterAnotherAccount()
        signIn()
        settle()

        engine.answerSwitch(SwitchAnswer.AccountOnly)
        settle()

        assertEquals(setOf("old"), servers.values.keys)
    }

    @Test
    fun nothingIsRemovedWhenTheAccountCantBeRead() = runTest {
        backend.paidUntil = null
        val engine = engineAfterAnotherAccount()
        signIn()
        settle()

        engine.answerSwitch(SwitchAnswer.AccountOnly)
        settle()

        assertTrue(engine.asksAboutSwitch.value)
        assertEquals(setOf("old"), servers.values.keys)
    }

    @Test
    fun signingOutInsteadOfAnsweringLeavesTheDeviceAlone() = runTest {
        remoteServer("new")
        val engine = engineAfterAnotherAccount()
        signIn()
        settle()

        accounts.signOut()
        settle()

        assertFalse(engine.asksAboutSwitch.value)
        assertEquals(setOf("old"), servers.values.keys)
        assertEquals("user-0", preferences.getString("sync_account"))
    }

    @Test
    fun aNewAccountStartsWithWhatIsOnTheDevice() = runTest {
        val engine = engineAfterAnotherAccount()

        accounts.create()
        settle()

        assertFalse(engine.asksAboutSwitch.value)
        assertNotEquals("user-0", preferences.getString("sync_account"))
    }

    @Test
    fun removingFromTheDeviceKeepsTheAccountsCopiesAndSigningInBringsThemBack() = runTest {
        val engine = engineAfterAnotherAccount()
        preferences.putString("sync_account", "")
        signIn()
        settle()
        val synced = backend.rows.toMap()

        accounts.signOut()
        engine.removeFromDevice()
        settle()

        assertTrue(servers.values.isEmpty())
        assertEquals("storm", settings.values["theme"])
        assertEquals(synced, backend.rows.toMap())

        signIn()
        settle()

        assertFalse(engine.asksAboutSwitch.value)
        assertEquals(setOf("old"), servers.values.keys)
    }

    private fun TestScope.engineWithServers(pro: ProAccess = ProAccess.Unlocked) =
        DefaultSyncEngine(accounts, pro, backend, FakeAccountCrypto(mutableListOf()), listOf(servers), choices, edits, preferences, backgroundScope) { clock }
            .also { it.start() }

    @Test
    fun fetchingServersBringsTheAccountsServers() = runTest {
        remoteServer("new")
        val engine = engineWithServers()
        signIn()

        assertTrue(engine.fetchServers())
        assertEquals(setOf("new"), servers.values.keys)
    }

    @Test
    fun fetchingServersFromAnEmptyAccountFindsNone() = runTest {
        val engine = engineWithServers()
        signIn()

        assertFalse(engine.fetchServers())
    }

    @Test
    fun fetchingServersSaysWhenTheAccountIsNotPaidFor() = runTest {
        backend.paidUntil = null
        val engine = engineWithServers()
        signIn()

        assertEquals(AccountError.NeedsPro, assertFailsWith<AccountException> { engine.fetchServers() }.error)
    }

    @Test
    fun fetchingServersGivesUpWhenSyncNeverStarts() = runTest {
        val engine = engineWithServers(ProAccess.Locked)
        signIn()

        assertEquals(AccountError.Unknown, assertFailsWith<AccountException> { engine.fetchServers() }.error)
    }
}
