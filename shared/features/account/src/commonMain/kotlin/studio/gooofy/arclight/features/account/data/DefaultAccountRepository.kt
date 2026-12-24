package studio.gooofy.arclight.features.account.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.gooofy.arclight.core.common.AccountLink
import studio.gooofy.arclight.core.storage.SecureStore
import studio.gooofy.arclight.features.account.domain.Account
import studio.gooofy.arclight.features.account.domain.AccountBackend
import studio.gooofy.arclight.features.account.domain.AccountCrypto
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.domain.CreateResult

class DefaultAccountRepository(
    private val backend: AccountBackend?,
    private val crypto: AccountCrypto,
    private val store: SecureStore,
    private val link: AccountLink,
) : AccountRepository {
    private val _account = MutableStateFlow(loadAccount())

    override val isAvailable: Boolean = backend != null
    override val account: StateFlow<Account?> = _account.asStateFlow()

    init {
        _account.value?.let { link.accountChanged(it.userId, isNewSignIn = false) }
    }

    override suspend fun create(): Account {
        val backend = requireBackend()
        repeat(CREATE_ATTEMPTS) {
            val number = crypto.randomNumber()
            if (backend.create(crypto.deriveKeys(number), link.customerId) == CreateResult.Created) return signIn(number, isNew = true)
        }
        throw AccountException(AccountError.Unknown)
    }

    override suspend fun signIn(number: AccountNumber): Account = signIn(number, isNew = false)

    private suspend fun signIn(number: AccountNumber, isNew: Boolean): Account {
        val keys = crypto.deriveKeys(number)
        val userId = requireBackend().signIn(keys)
        store.putString(NUMBER_KEY, number.code)
        store.putString(USER_ID_KEY, userId)
        store.putString(VAULT_KEY, keys.vaultKey)
        return Account(userId, number, isNew).also(::update)
    }

    override suspend fun signOut() {
        backend?.signOut()
        forget()
    }

    override suspend fun signOutIfDeleted() {
        val account = _account.value ?: return
        val backend = backend ?: return
        if (backend.isSessionValid() || signsIn(backend, account.number)) return
        if (_account.value == account) signOut()
    }

    override suspend fun delete() {
        val number = _account.value?.number ?: return
        val backend = requireBackend()
        if (signsIn(backend, number)) backend.delete()
        forget()
    }

    private suspend fun signsIn(backend: AccountBackend, number: AccountNumber): Boolean = try {
        backend.signIn(crypto.deriveKeys(number))
        true
    } catch (e: AccountException) {
        if (e.error != AccountError.NotFound) throw e
        false
    }

    private fun forget() {
        listOf(NUMBER_KEY, USER_ID_KEY, VAULT_KEY).forEach(store::remove)
        update(null)
    }

    override fun vaultKey(): String? = store.getString(VAULT_KEY)

    private fun update(account: Account?) {
        _account.value = account
        link.accountChanged(account?.userId, isNewSignIn = account != null)
    }

    private fun requireBackend() = backend ?: throw AccountException(AccountError.Unavailable)

    private fun loadAccount(): Account? {
        val number = store.getString(NUMBER_KEY)?.let(AccountNumber::parse) ?: return null
        val userId = store.getString(USER_ID_KEY) ?: return null
        return Account(userId, number)
    }

    private companion object {
        const val NUMBER_KEY = "account_number"
        const val USER_ID_KEY = "account_user_id"
        const val VAULT_KEY = "account_vault_key"
        const val CREATE_ATTEMPTS = 3
    }
}
