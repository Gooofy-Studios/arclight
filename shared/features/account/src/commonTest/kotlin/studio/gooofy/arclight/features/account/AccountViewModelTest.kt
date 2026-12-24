package studio.gooofy.arclight.features.account

import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import studio.gooofy.arclight.core.common.AccountLink
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.InMemorySecureStore
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.account.data.DefaultAccountRepository
import studio.gooofy.arclight.features.account.data.StoredSyncChoices
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.core.model.SyncGroup
import studio.gooofy.arclight.features.account.presentation.AccountAction
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountViewModelTest {
    private val backend = FakeAccountBackend()
    private val repository = DefaultAccountRepository(backend, FakeAccountCrypto(mutableListOf("1111222233334444")), InMemorySecureStore(), AccountLink.None)

    @Test
    fun aNewAccountShowsItsNumber() = runViewModelTest {
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)

        viewModel.onAction(AccountAction.Create)
        advanceUntilIdle()

        val state = viewModel.state.value
        assertEquals("1111 2222 3333 4444", state.account?.number?.formatted)
        assertTrue(state.isNew)
        assertFalse(state.isBusy)
    }

    @Test
    fun savingTheNumberLeavesTheNewAccountScreen() = runViewModelTest {
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)
        viewModel.onAction(AccountAction.Create)
        advanceUntilIdle()

        viewModel.onAction(AccountAction.SavedNumber)

        assertFalse(viewModel.state.value.isNew)
    }

    @Test
    fun syncCanBeTurnedOffPerGroup() = runViewModelTest {
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)

        viewModel.onAction(AccountAction.SetSync(SyncGroup.Servers, enabled = false))
        advanceUntilIdle()

        assertEquals(SyncGroup.entries.toSet() - SyncGroup.Servers, viewModel.state.value.syncGroups)
    }

    @Test
    fun aRefusedCreateShowsWhy() = runViewModelTest {
        backend.error = AccountError.TooManyAttempts
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)

        viewModel.onAction(AccountAction.Create)
        advanceUntilIdle()

        assertEquals(AccountError.TooManyAttempts, viewModel.state.value.error)
        assertNull(viewModel.state.value.account)
        assertFalse(viewModel.state.value.isBusy)
    }

    @Test
    fun signInWaitsForAFullNumber() = runViewModelTest {
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)

        viewModel.onAction(AccountAction.EntryChanged("1234 5678"))
        assertFalse(viewModel.state.value.canSignIn)

        viewModel.onAction(AccountAction.EntryChanged("1234 5678 1234 5678"))
        assertTrue(viewModel.state.value.canSignIn)
    }

    @Test
    fun theEntryKeepsOnlyWhatACodeCanHold() = runViewModelTest {
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)

        viewModel.onAction(AccountAction.EntryChanged("7kqm-2xtd 9hrb!4vno 999"))

        assertEquals("7KQM2XTD9HRB4VN0", viewModel.state.value.entry)
    }

    @Test
    fun aFailedSignInShowsWhy() = runViewModelTest {
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)

        signIn(viewModel, "1234 5678 1234 5678")

        assertEquals(AccountError.NotFound, viewModel.state.value.error)
        assertNull(viewModel.state.value.account)
    }

    @Test
    fun signingInOnAnotherDeviceFindsTheAccount() = runViewModelTest {
        backend.accounts["1234567812345678@test"] = "user-9"
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), IdleSyncEngine)

        signIn(viewModel, "1234 5678 1234 5678")

        assertEquals("user-9", viewModel.state.value.account?.userId)
        assertFalse(viewModel.state.value.isNew)
        assertEquals("", viewModel.state.value.entry)
    }

    @Test
    fun signingOutRemovesThingsOnlyWhenAskedTo() = runViewModelTest {
        val engine = RecordingSyncEngine(repository)
        val viewModel = AccountViewModel(repository, StoredSyncChoices(InMemoryPreferenceStore()), engine)
        viewModel.onAction(AccountAction.Create)
        advanceUntilIdle()

        viewModel.onAction(AccountAction.SignOut(removesItems = false))
        advanceUntilIdle()
        assertEquals(emptyList(), engine.calls)

        backend.accounts["1234567812345678@test"] = "user-9"
        signIn(viewModel, "1234 5678 1234 5678")
        viewModel.onAction(AccountAction.SignOut(removesItems = true))
        advanceUntilIdle()

        assertEquals(listOf("sync signed in", "remove signed out"), engine.calls)
        assertNull(viewModel.state.value.account)
    }

    private class RecordingSyncEngine(private val repository: AccountRepository) : SyncEngine by IdleSyncEngine {
        val calls = mutableListOf<String>()

        override suspend fun sync() {
            calls += "sync $signedIn"
        }

        override suspend fun removeFromDevice() {
            calls += "remove $signedIn"
        }

        private val signedIn get() = if (repository.account.value != null) "signed in" else "signed out"
    }

    private fun TestScope.signIn(viewModel: AccountViewModel, number: String) {
        viewModel.onAction(AccountAction.EntryChanged(number))
        viewModel.onAction(AccountAction.SignIn)
        advanceUntilIdle()
    }
}
