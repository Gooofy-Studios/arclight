package studio.gooofy.arclight.features.trakt.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.player.ListedTitle
import studio.gooofy.arclight.core.player.TitleList
import studio.gooofy.arclight.core.player.TitleLists
import studio.gooofy.arclight.features.trakt.domain.TraktApi
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.WATCHLIST_ID

class TraktLists(private val client: TraktClient) : TitleLists {
    private val _changes = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    private val mutex = Mutex()
    private val cached = mutableMapOf<String, List<ListedTitle>>()
    private var shown: ActiveConnection? = null
    private var activity: String? = null

    override val changes: Flow<Unit> = _changes.asSharedFlow()

    override suspend fun lists(): List<TitleList> {
        val profileId = shown?.profileId ?: return emptyList()
        return listOf(TitleList(WATCHLIST_ID, WATCHLIST_NAME)) + request(profileId) { lists(it) }
    }

    override suspend fun titles(listId: String): List<ListedTitle> = mutex.withLock {
        val profileId = shown?.profileId ?: throw AppException(AppError.Unauthorized)
        cached.getOrPut(listId) { request(profileId) { titles(it, listId) } }
    }

    suspend fun show(connected: ActiveConnection?) {
        mutex.withLock {
            shown = connected
            activity = null
            cached.clear()
        }
        _changes.emit(Unit)
    }

    suspend fun noteActivity(latest: String) {
        val hasChanged = mutex.withLock {
            val changed = activity != null && activity != latest
            activity = latest
            if (changed) cached.clear()
            changed
        }
        if (hasChanged) _changes.emit(Unit)
    }

    private suspend fun <T> request(profileId: String, block: suspend TraktApi.(String) -> T): T = try {
        client.call(profileId, block)
    } catch (e: TraktException) {
        throw AppException(e.error.appError, e)
    }

    private val TraktError.appError: AppError
        get() = when (this) {
            TraktError.Offline -> AppError.Unexpected("Can't reach Trakt. Check your internet connection.")
            is TraktError.Busy -> AppError.Unexpected("Trakt is busy. Try again in a moment.")
            else -> AppError.Unexpected("Couldn't load this list from Trakt.")
        }

    private companion object {
        const val WATCHLIST_NAME = "Trakt watchlist"
    }
}
