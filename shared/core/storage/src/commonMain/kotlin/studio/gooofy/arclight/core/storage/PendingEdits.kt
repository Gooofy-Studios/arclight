package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlin.time.Clock

fun interface SyncEdits {
    fun edited(collection: String, key: String)

    companion object {
        val None = SyncEdits { _, _ -> }
    }
}

@Serializable
data class SyncItemKey(val collection: String, val key: String)

class PendingEdits(
    private val store: PreferenceStore,
    private val now: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) : SyncEdits {
    private val _edits = MutableStateFlow(load())

    val edits: StateFlow<Map<SyncItemKey, Long>> = _edits.asStateFlow()

    override fun edited(collection: String, key: String) = change { it + (SyncItemKey(collection, key) to now()) }

    fun include(keys: Collection<SyncItemKey>) = change { pending -> pending + keys.filterNot(pending::containsKey).associateWith { 0L } }

    fun settled(key: SyncItemKey, editedAt: Long) = change { pending -> if (pending[key] == editedAt) pending - key else pending }

    fun discardAll() = change { emptyMap() }

    private fun change(transform: (Map<SyncItemKey, Long>) -> Map<SyncItemKey, Long>) {
        _edits.update(transform)
        store.putString(KEY, Json.encodeToString(serializer, _edits.value.map { (key, at) -> Edit(key, at) }))
    }

    private fun load(): Map<SyncItemKey, Long> =
        store.getString(KEY)?.let { Json.decodeFromString(serializer, it) }.orEmpty().associate { it.item to it.editedAt }

    @Serializable
    private data class Edit(val item: SyncItemKey, val editedAt: Long)

    private companion object {
        const val KEY = "sync_pending_edits"
        val serializer = ListSerializer(Edit.serializer())
    }
}
