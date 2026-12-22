package studio.gooofy.arclight.features.trakt.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.storage.ProfileStore
import studio.gooofy.arclight.core.storage.SyncedSecrets
import studio.gooofy.arclight.features.trakt.domain.LocalUnwatches
import studio.gooofy.arclight.features.trakt.domain.TraktConnection
import studio.gooofy.arclight.features.trakt.domain.TraktOptions
import studio.gooofy.arclight.features.trakt.domain.TraktTokens
import kotlin.time.Instant

data class ActiveConnection(val profileId: String, val connection: TraktConnection, val needsReconnect: Boolean)

class TraktAccounts(private val secrets: SyncedSecrets, private val profiles: ProfileStore) {
    private val refusedTokens = MutableStateFlow(emptySet<String>())

    val active: Flow<ActiveConnection?> = combine(profiles.activeId, secrets.values, refusedTokens) { _, _, _ -> current }.distinctUntilChanged()

    val activeOptions: Flow<TraktOptions> = combine(profiles.activeId, secrets.values) { _, _ -> options(activeProfileId) }.distinctUntilChanged()

    val activeProfileId: String get() = profiles.active.id

    val current: ActiveConnection?
        get() = activeProfileId.let { profile ->
            connection(profile)?.let { ActiveConnection(profile, it, needsReconnect = it.tokens.refresh in refusedTokens.value) }
        }

    fun connection(profileId: String): TraktConnection? = read(profileId, CONNECTION, TraktConnection.serializer())

    fun connect(profileId: String, connection: TraktConnection) {
        val previous = connection(profileId)
        if (previous?.id != connection.id) {
            secrets.remove(profileId, MERGED)
            secrets.remove(profileId, UNWATCHED)
        }
        write(profileId, CONNECTION, TraktConnection.serializer(), connection)
    }

    fun renew(profileId: String, tokens: TraktTokens) {
        connection(profileId)?.let { write(profileId, CONNECTION, TraktConnection.serializer(), it.copy(tokens = tokens)) }
    }

    fun refuse(tokens: TraktTokens) = refusedTokens.update { it + tokens.refresh }

    fun disconnect(profileId: String) = listOf(CONNECTION, MERGED, UNWATCHED).forEach { secrets.remove(profileId, it) }

    fun options(profileId: String): TraktOptions = read(profileId, OPTIONS, TraktOptions.serializer()) ?: TraktOptions()

    fun setOptions(profileId: String, options: TraktOptions) = write(profileId, OPTIONS, TraktOptions.serializer(), options)

    fun mergedSources(profileId: String): Set<String> = read(profileId, MERGED, merged).orEmpty()

    fun markMerged(profileId: String, sourceId: String) = write(profileId, MERGED, merged, mergedSources(profileId) + sourceId)

    fun unwatches(profileId: String): LocalUnwatches = LocalUnwatches(unwatchTimes(profileId))

    fun noteUnwatched(profileId: String, keys: Set<String>, at: Instant) {
        if (keys.isNotEmpty()) write(profileId, UNWATCHED, times, unwatchTimes(profileId) + keys.associateWith { at.epochSeconds })
    }

    private fun unwatchTimes(profileId: String): Map<String, Long> = read(profileId, UNWATCHED, times).orEmpty()

    private fun <T> write(profileId: String, name: String, serializer: KSerializer<T>, value: T) =
        secrets.put(profileId, name, json.encodeToString(serializer, value))

    private fun <T> read(profileId: String, name: String, serializer: KSerializer<T>): T? = try {
        secrets.get(profileId, name)?.let { json.decodeFromString(serializer, it) }
    } catch (_: SerializationException) {
        null
    }

    private companion object {
        const val CONNECTION = "trakt"
        const val MERGED = "trakt_merged"
        const val UNWATCHED = "trakt_unwatched"
        const val OPTIONS = "trakt_options"
        val json = Json { ignoreUnknownKeys = true }
        val merged = SetSerializer(String.serializer())
        val times = MapSerializer(String.serializer(), Long.serializer())
    }
}
