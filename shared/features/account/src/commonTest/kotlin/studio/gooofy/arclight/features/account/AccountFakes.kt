package studio.gooofy.arclight.features.account

import studio.gooofy.arclight.features.account.domain.AccountBackend
import studio.gooofy.arclight.features.account.domain.AccountCrypto
import studio.gooofy.arclight.features.account.domain.AccountError
import studio.gooofy.arclight.features.account.domain.AccountException
import studio.gooofy.arclight.features.account.domain.AccountKeys
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.CreateResult
import studio.gooofy.arclight.features.account.domain.SyncCipher

class FakeAccountCrypto(private val numbers: MutableList<String>) : AccountCrypto {
    override suspend fun randomNumber(): AccountNumber = AccountNumber.parse(numbers.removeFirst())!!

    override suspend fun deriveKeys(number: AccountNumber) =
        AccountKeys(email = "${number.code}@test", loginKey = "login-${number.code}", vaultKey = "vault-${number.code}")

    override suspend fun syncCipher(vaultKey: String): SyncCipher = FakeSyncCipher(vaultKey)
}

class FakeAccountBackend : AccountBackend {
    val accounts = mutableMapOf<String, String>()
    var error: AccountError? = null
    var deleteError: AccountError? = null
    var customerId: String? = null
    var signedOut = false
    var sessionValid = true
    private var signedInEmail: String? = null

    override suspend fun create(keys: AccountKeys, customerId: String?): CreateResult {
        this.customerId = customerId
        error?.let { throw AccountException(it) }
        if (keys.email in accounts) return CreateResult.AlreadyExists
        accounts[keys.email] = "user-${accounts.size + 1}"
        return CreateResult.Created
    }

    override suspend fun signIn(keys: AccountKeys): String {
        error?.let { throw AccountException(it) }
        signedInEmail = keys.email
        return accounts[keys.email] ?: throw AccountException(AccountError.NotFound)
    }

    override suspend fun isSessionValid(): Boolean {
        error?.let { throw AccountException(it) }
        return sessionValid && signedInEmail in accounts
    }

    override suspend fun signOut() {
        signedOut = true
    }

    override suspend fun delete() {
        deleteError?.let { throw AccountException(it) }
        accounts.remove(signedInEmail)
    }
}
