package studio.gooofy.arclight.features.account.domain

import kotlinx.coroutines.flow.StateFlow

data class Account(val userId: String, val number: AccountNumber, val isNew: Boolean = false)

interface AccountRepository {
    val isAvailable: Boolean
    val account: StateFlow<Account?>
    suspend fun create(): Account
    suspend fun signIn(number: AccountNumber): Account
    suspend fun signOut()
    suspend fun signOutIfDeleted()
    suspend fun delete()
    fun vaultKey(): String?
}
