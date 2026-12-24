package studio.gooofy.arclight.features.account

import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.common.AccountLink
import studio.gooofy.arclight.core.testing.InMemorySecureStore
import studio.gooofy.arclight.features.account.data.DefaultAccountRepository
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountRepositoryTest {
    private val backend = FakeAccountBackend()
    private val store = InMemorySecureStore()
    private val linked = mutableListOf<String?>()
    private var newSignIns = 0
    private val numbers = mutableListOf("1111222233334444", "5555666677778888")

    private val link = object : AccountLink {
        override val customerId = "customer"
        override fun accountChanged(userId: String?, isNewSignIn: Boolean) {
            linked += userId
            if (isNewSignIn) newSignIns++
        }
    }

    private fun repository(backend: FakeAccountBackend? = this.backend) =
        DefaultAccountRepository(backend, FakeAccountCrypto(numbers), store, link)

    @Test
    fun creatingSignsInAndLinksTheStore() = runTest {
        val account = repository().create()

        assertEquals("1111 2222 3333 4444", account.number.formatted)
        assertEquals(listOf<String?>("user-1"), linked)
        assertEquals("vault-1111222233334444", store.getString("account_vault_key"))
        assertEquals("customer", backend.customerId)
    }

    @Test
    fun aTakenNumberIsReplacedWithANewOne() = runTest {
        backend.accounts["1111222233334444@test"] = "someone-else"

        val account = repository().create()

        assertEquals("5555666677778888", account.number.code)
    }

    @Test
    fun theAccountIsRememberedAcrossLaunches() = runTest {
        val created = repository().create()

        assertEquals(created.copy(isNew = false), repository().account.value)
        assertEquals(listOf<String?>("user-1", "user-1"), linked)
        assertEquals(1, newSignIns)
    }

    @Test
    fun signingInWithAnUnknownNumberFails() = runTest {
        val error = assertFailsWith<AccountException> { repository().signIn(AccountNumber.parse("9999 9999 9999 9999")!!) }

        assertEquals(AccountError.NotFound, error.error)
        assertNull(store.getString("account_number"))
    }

    @Test
    fun signingOutForgetsTheAccountAndUnlinksTheStore() = runTest {
        val repository = repository()
        repository.create()

        repository.signOut()

        assertNull(repository.account.value)
        assertNull(store.getString("account_vault_key"))
        assertTrue(backend.signedOut)
        assertEquals(listOf("user-1", null), linked)
    }

    @Test
    fun deletingRemovesTheAccountAndUnlinksTheStore() = runTest {
        val repository = repository()
        repository.create()

        repository.delete()

        assertTrue(backend.accounts.isEmpty())
        assertNull(repository.account.value)
        assertNull(store.getString("account_vault_key"))
        assertEquals(listOf("user-1", null), linked)
    }

    @Test
    fun aFailedDeleteKeepsTheAccount() = runTest {
        val repository = repository()
        val account = repository.create()
        backend.deleteError = AccountError.Network

        assertFailsWith<AccountException> { repository.delete() }

        assertEquals(account, repository.account.value)
        assertEquals("vault-1111222233334444", store.getString("account_vault_key"))
    }

    @Test
    fun anAccountDeletedElsewhereIsForgottenHere() = runTest {
        val repository = repository()
        repository.create()
        backend.accounts.clear()

        repository.delete()

        assertNull(repository.account.value)
    }

    @Test
    fun anAccountDeletedElsewhereSignsThisDeviceOut() = runTest {
        val repository = repository()
        repository.create()
        backend.accounts.clear()

        repository.signOutIfDeleted()

        assertNull(repository.account.value)
        assertEquals(listOf("user-1", null), linked)
    }

    @Test
    fun aLostSessionAloneDoesNotSignOut() = runTest {
        val repository = repository()
        val account = repository.create()
        backend.sessionValid = false

        repository.signOutIfDeleted()

        assertEquals(account, repository.account.value)
    }

    @Test
    fun beingOfflineDoesNotSignOut() = runTest {
        val repository = repository()
        val account = repository.create()
        backend.error = AccountError.Network

        assertFailsWith<AccountException> { repository.signOutIfDeleted() }

        assertEquals(account, repository.account.value)
    }

    @Test
    fun withoutABackendAccountsAreUnavailable() = runTest {
        val repository = repository(backend = null)

        assertFalse(repository.isAvailable)
        assertEquals(AccountError.Unavailable, assertFailsWith<AccountException> { repository.create() }.error)
    }

    @Test
    fun numbersAcceptSpacesAndDashesOnly() {
        assertEquals("1234567812345678", AccountNumber.parse("1234-5678 1234 5678")?.code)
        assertNull(AccountNumber.parse("1234 5678 1234 567"))
        assertNull(AccountNumber.parse("1234 5678 1234 567_"))
    }

    @Test
    fun codesAreCaseInsensitiveAndReadLookalikes() {
        assertEquals("7KQM2XTD9HRB4VNP", AccountNumber.parse("7kqm 2xtd 9hrb 4vnp")?.code)
        assertEquals("1100ABCDEFGHJKMN", AccountNumber.parse("ilOo abcd efgh jkmn")?.code)
        assertNull(AccountNumber.parse("UUUU UUUU UUUU UUUU"))
    }

    @Test
    fun randomCodesUseTheWholeAlphabet() {
        val indexes = (0 until AccountNumber.LENGTH).iterator()
        assertEquals("0123456789ABCDEF", AccountNumber.random { indexes.next() }.code)
        assertEquals("ZZZZ ZZZZ ZZZZ ZZZZ", AccountNumber.random { AccountNumber.ALPHABET.lastIndex }.formatted)
    }
}
