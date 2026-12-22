package studio.gooofy.arclight.features.trakt.domain

import kotlinx.coroutines.flow.StateFlow

enum class TraktStatus { Idle, Syncing, Offline, Busy, SignedOut, LimitReached, ServersOffline, Failed }

interface TraktEngine {
    val status: StateFlow<TraktStatus>
    val waiting: StateFlow<Int>

    fun start()
    fun resume()
    fun syncNow()
}
