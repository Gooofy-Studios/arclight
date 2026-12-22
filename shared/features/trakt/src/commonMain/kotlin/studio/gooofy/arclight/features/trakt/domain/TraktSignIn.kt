package studio.gooofy.arclight.features.trakt.domain

import kotlinx.coroutines.flow.StateFlow

data class SignInState(val isWorking: Boolean = false, val error: TraktError? = null)

interface TraktSignIn {
    val isAvailable: Boolean
    val state: StateFlow<SignInState>

    suspend fun begin(): String
    fun finish(returnUrl: String)
    fun cancel(error: TraktError? = null)
    suspend fun disconnect()
}
