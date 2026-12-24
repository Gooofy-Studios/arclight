package studio.gooofy.arclight.features.account.domain

interface AccountBackend {
    suspend fun create(keys: AccountKeys, customerId: String?): CreateResult
    suspend fun signIn(keys: AccountKeys): String
    suspend fun isSessionValid(): Boolean
    suspend fun signOut()
    suspend fun delete()
}

enum class CreateResult { Created, AlreadyExists }

enum class AccountError { NotFound, TooManyAttempts, NeedsPro, PurchaseInUse, Network, Unavailable, Unknown }

class AccountException(val error: AccountError, cause: Throwable? = null) : Exception(error.name, cause)
