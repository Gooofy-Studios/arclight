package studio.gooofy.arclight.features.account.domain

data class AccountKeys(val email: String, val loginKey: String, val vaultKey: String)

interface AccountCrypto {
    suspend fun randomNumber(): AccountNumber
    suspend fun deriveKeys(number: AccountNumber): AccountKeys
    suspend fun syncCipher(vaultKey: String): SyncCipher
}
