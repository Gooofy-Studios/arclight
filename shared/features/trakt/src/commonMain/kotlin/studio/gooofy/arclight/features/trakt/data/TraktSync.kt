package studio.gooofy.arclight.features.trakt.data

import studio.gooofy.arclight.core.common.AppError
import studio.gooofy.arclight.core.common.AppException
import studio.gooofy.arclight.core.model.ItemId
import studio.gooofy.arclight.core.model.MediaItemType
import studio.gooofy.arclight.core.model.SourceId
import studio.gooofy.arclight.core.storage.AccountSync
import studio.gooofy.arclight.core.storage.SessionStore
import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.trakt.domain.LocalWatch
import studio.gooofy.arclight.features.trakt.domain.QueuedChange
import studio.gooofy.arclight.features.trakt.domain.RemoteWatch
import studio.gooofy.arclight.features.trakt.domain.SentPlays
import studio.gooofy.arclight.features.trakt.domain.TraktActivities
import studio.gooofy.arclight.features.trakt.domain.TraktConnection
import studio.gooofy.arclight.features.trakt.domain.TraktError
import studio.gooofy.arclight.features.trakt.domain.TraktException
import studio.gooofy.arclight.features.trakt.domain.WatchChange
import studio.gooofy.arclight.features.trakt.domain.about
import studio.gooofy.arclight.features.trakt.domain.adding
import studio.gooofy.arclight.features.trakt.domain.includes
import studio.gooofy.arclight.features.trakt.domain.isSamePlay
import studio.gooofy.arclight.features.trakt.domain.localWatch
import studio.gooofy.arclight.features.trakt.domain.newWatches
import studio.gooofy.arclight.features.trakt.domain.removing
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

data class SyncOutcome(val activities: TraktActivities, val imported: Int, val isComplete: Boolean)

class TraktSync(
    private val client: TraktClient,
    private val accounts: TraktAccounts,
    private val states: TraktStateStore,
    private val sources: SourceAccess,
    private val sessions: SessionStore,
    private val accountSync: AccountSync,
) {
    suspend fun run(profileId: String, connection: TraktConnection, comparesAll: Boolean = false): SyncOutcome {
        val pass = Pass(profileId, connection, comparesAll)
        pass.dropUnwantedChanges()
        val activities = client.call(profileId) { activities(it) }
        return if (pass.hasWork(activities)) pass.run(activities) else SyncOutcome(activities, imported = 0, isComplete = true)
    }

    suspend fun resolve(change: QueuedChange): QueuedChange {
        val seriesId = change.seriesId
        if (change.providerIds != null || seriesId == null) return change
        return try {
            change.copy(providerIds = sources.withSource(SourceId(change.sourceId)) { item(it, ItemId(seriesId)) }.providerIds)
        } catch (e: AppException) {
            if (e.error == AppError.Unreachable) change else change.copy(providerIds = emptyMap())
        }
    }

    private inner class Pass(private val profileId: String, private val connection: TraktConnection, private val comparesAll: Boolean) {
        private val options = accounts.options(profileId)
        private val sourceIds = sessions.sessions.value.map { it.sourceId }
        private var watched = emptyList<RemoteWatch>()
        private var watchedKeys = mutableSetOf<String>()

        suspend fun dropUnwantedChanges() {
            if (state().queue.any { !options.sends(it.change) }) update { state -> state.copy(queue = state.queue.filter { options.sends(it.change) }) }
        }

        suspend fun hasWork(activities: TraktActivities): Boolean {
            val state = state()
            return comparesAll || state.watchedActivity != activities.watched || state.queue.isNotEmpty() || sourceIds.any { it.value in state.pendingImports || it in unmerged }
        }

        suspend fun run(activities: TraktActivities): SyncOutcome {
            watched = client.call(profileId) { watched(it) }
            watchedKeys = watched.flatMapTo(mutableSetOf()) { it.keys }
            noteNewWatches(activities)
            if (unmerged.isNotEmpty()) accountSync.sync()
            sendQueue()
            val updates = sourceIds.map { updateSource(it) }
            return SyncOutcome(activities, updates.sumOf { it ?: 0 }, isComplete = updates.none { it == null } && state().queue.isEmpty())
        }

        private val unmerged: List<SourceId> get() = accounts.mergedSources(profileId).let { merged -> sourceIds.filterNot { it.value in merged } }

        private suspend fun noteNewWatches(activities: TraktActivities) {
            val sent = state().sent
            val new = newWatches(watched, states.knownWatches(profileId, connection.id), connection.connectedAt)
                .filterNot(sent::includes).mapTo(mutableSetOf()) { it.id }
            update { state ->
                val pending = if (new.isEmpty() || !options.receivesPlays) state.pendingImports else state.pendingImports + sourceIds.associate { it.value to state.pendingImports[it.value].orEmpty() + new }
                state.copy(watchedActivity = activities.watched, pendingImports = pending)
            }
            states.saveKnownWatches(profileId, connection.id, watched.associate { it.id to it.at.epochSeconds })
        }

        private suspend fun updateSource(sourceId: SourceId): Int? = try {
            val comparesAll = comparesAll || sourceId in unmerged
            val pending = state().pendingImports[sourceId.value].orEmpty()
            if (!comparesAll && pending.isEmpty()) 0 else updateSource(sourceId, comparesAll, pending)
        } catch (_: AppException) {
            null
        }

        private suspend fun updateSource(sourceId: SourceId, comparesAll: Boolean, pending: Set<String>): Int {
            val library = WatchedLibrary.load(sources, sourceId)
            val imported = if (options.receivesPlays) library.markWatched(watches(comparesAll, pending)) else 0
            if (comparesAll) {
                if (options.sendsPlays) sendMissing(library.watches)
                accounts.markMerged(profileId, sourceId.value)
            }
            update { it.copy(pendingImports = it.pendingImports - sourceId.value) }
            return imported
        }

        private fun watches(comparesAll: Boolean, pending: Set<String>): List<RemoteWatch> {
            val unwatches = accounts.unwatches(profileId)
            return watched.filter { (comparesAll || it.id in pending) && !unwatches.outdates(it) }
        }

        private suspend fun sendMissing(watches: List<LocalWatch>) = missing(watches).chunked(BATCH_SIZE).forEach { send(it) }

        private fun missing(watches: List<LocalWatch>): List<LocalWatch> {
            val seen = mutableSetOf<String>()
            return watches.filter { watch ->
                val keys = watch.keys
                val isMissing = keys.isNotEmpty() && keys.none { it in watchedKeys || it in seen }
                seen += keys
                isMissing
            }
        }

        private suspend fun sendQueue() {
            val queue = state().queue.map { change -> resolve(change).also { if (it != change) replace(change, it) } }.filter { it.providerIds != null }
            queue.filter { it.change == WatchChange.MarkedUnwatched }.forEach { removeSent(it) }
            queue.filter { it.change != WatchChange.MarkedUnwatched }.chunked(QUEUE_BATCH_SIZE).forEach { sendBatch(it) }
        }

        private suspend fun sendBatch(changes: List<QueuedChange>) {
            val ready = changes.mapNotNull { change -> plays(change)?.let { change to it } }
            ready.flatMap { it.second }.chunked(BATCH_SIZE).forEach { send(it) }
            settle(ready.map { it.first })
        }

        private suspend fun plays(change: QueuedChange): List<LocalWatch>? = when {
            change.type == MediaItemType.Series -> seriesWatches(change)?.let(::missing)
            change.change == WatchChange.MarkedWatched -> missing(listOf(change.toWatch()))
            else -> listOf(change.toWatch()).filter { it.keys.isNotEmpty() && !isAlreadySent(it) }
        }

        private suspend fun seriesWatches(change: QueuedChange): List<LocalWatch>? = try {
            sources.withSource(SourceId(change.sourceId)) { episodes(it, ItemId(change.itemId), seasonId = null) }
                .mapNotNull { it.localWatch(change.providerIds.orEmpty())?.copy(at = change.at) }
        } catch (e: AppException) {
            if (e.error == AppError.Unreachable) null else emptyList()
        }

        private fun isAlreadySent(watch: LocalWatch): Boolean {
            val at = watch.at ?: return false
            return watched.any { isSamePlay(it.at.epochSeconds, at.epochSeconds) && it.keys.any(watch.keys::contains) }
        }

        private suspend fun send(plays: List<LocalWatch>) {
            if (plays.isEmpty()) return
            unlessRejected { client.call(profileId) { addPlays(it, plays) } }
            watchedKeys += plays.flatMap { it.keys }
            update { it.copy(sent = it.sent.adding(plays)) }
        }

        private suspend fun removeSent(change: QueuedChange) {
            val sent = state().sent.about(change)
            if (sent.isNotEmpty()) unlessRejected { removePlays(sent) }
            update { it.copy(sent = it.sent.removing(sent)) }
            settle(listOf(change))
        }

        private suspend fun removePlays(sent: SentPlays) {
            val titles = watched.filter { watch -> watch.keys.any(sent::containsKey) }
            val ids = titles.groupBy { it.type to it.traktId }.values.flatMap { sentPlayIds(it, sent) }
            ids.chunked(BATCH_SIZE).forEach { batch -> client.call(profileId) { removePlays(it, batch) } }
        }

        private suspend fun sentPlayIds(watches: List<RemoteWatch>, sent: SentPlays): List<Long> {
            val timesByNumber = watches.associate { watch -> (watch.season to watch.episode) to watch.keys.flatMap { sent[it].orEmpty() } }
            val times = timesByNumber.values.flatten()
            val from = Instant.fromEpochSeconds(times.min()) - WINDOW
            val to = Instant.fromEpochSeconds(times.max()) + WINDOW
            return client.call(profileId) { plays(it, watches.first(), from, to) }
                .filter { play -> timesByNumber[play.season to play.episode].orEmpty().any { isSamePlay(it, play.at.epochSeconds) } }
                .map { it.id }
        }

        private suspend fun unlessRejected(request: suspend () -> Unit) = try {
            request()
        } catch (e: TraktException) {
            if (e.error != TraktError.Rejected) throw e else Unit
        }

        private fun QueuedChange.toWatch() = LocalWatch(type, providerIds.orEmpty(), at, season, episode)

        private suspend fun replace(change: QueuedChange, resolved: QueuedChange) = update { state -> state.copy(queue = state.queue.map { if (it == change) resolved else it }) }

        private suspend fun settle(changes: List<QueuedChange>) = update { it.copy(queue = it.queue - changes.toSet()) }

        private suspend fun state(): TraktSyncState = states.state(profileId, connection.id)

        private suspend fun update(change: (TraktSyncState) -> TraktSyncState) = states.update(profileId, connection.id, change)
    }

    private companion object {
        const val BATCH_SIZE = 250
        const val QUEUE_BATCH_SIZE = 100
        val WINDOW = 1.minutes
    }
}
