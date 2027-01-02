package studio.gooofy.arclight.features.trakt.domain

import kotlinx.coroutines.flow.StateFlow

data class SignInCode(val code: String, val url: String)

data class SignInState(val isWorking: Boolean = false, val error: TraktError? = null, val code: SignInCode? = null)

interface TraktSignIn {
    val isAvailable: Boolean
    val state: StateFlow<SignInState>

    suspend fun begin(): String
    fun beginWithCode()
    fun finish(returnUrl: String)
    fun cancel(error: TraktError? = null)
    suspend fun disconnect()
}
