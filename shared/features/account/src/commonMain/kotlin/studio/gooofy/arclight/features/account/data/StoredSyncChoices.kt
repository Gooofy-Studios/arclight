package studio.gooofy.arclight.features.account.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.account.domain.SyncChoices
import studio.gooofy.arclight.core.model.SyncGroup

class StoredSyncChoices(private val store: PreferenceStore) : SyncChoices {
    private val _enabled = MutableStateFlow<Set<SyncGroup>>(SyncGroup.entries.filterTo(mutableSetOf()) { (store.getString(key(it)) ?: store.getString(earlierKey(it))) != OFF })

    override val enabled: StateFlow<Set<SyncGroup>> = _enabled.asStateFlow()

    override fun set(group: SyncGroup, enabled: Boolean) {
        _enabled.value = if (enabled) _enabled.value + group else _enabled.value - group
        SyncGroup.entries.forEach { store.putString(key(it), if (it in _enabled.value) ON else OFF) }
    }

    private fun key(group: SyncGroup) = "sync_${group.name.lowercase()}"

    private fun earlierKey(group: SyncGroup) = when (group) {
        SyncGroup.Servers, SyncGroup.Trakt -> "sync_servers"
        else -> "sync_settings"
    }

    private companion object {
        const val ON = "on"
        const val OFF = "off"
    }
}
