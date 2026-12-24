package studio.gooofy.arclight.features.account.data

import studio.gooofy.arclight.core.storage.ProfileStore
import studio.gooofy.arclight.core.storage.SyncedPreferenceStore
import studio.gooofy.arclight.core.storage.SyncedSettings
import studio.gooofy.arclight.features.account.domain.Exported
import studio.gooofy.arclight.features.account.domain.SyncCollection
import studio.gooofy.arclight.core.model.SyncGroup

class SettingsSyncCollection(
    private val store: SyncedPreferenceStore,
    private val profiles: ProfileStore,
    private val settings: () -> List<SyncedSettings>,
) : SyncCollection {
    override val name: String = SyncedPreferenceStore.COLLECTION

    override fun group(key: String): SyncGroup? = owner(key)?.group

    override fun localKeys(): List<String> = settings().flatMap(::storedKeys).filter { store.getSynced(it) != null }

    override fun export(key: String): Exported = store.getSynced(key)?.let(Exported::Present) ?: Exported.Absent

    override suspend fun apply(key: String, value: String?) {
        if (value == null) return
        val owner = owner(key) ?: return
        store.putSynced(key, value)
        owner.reload()
    }

    private fun owner(key: String): SyncedSettings? {
        val base = SyncedPreferenceStore.baseKey(key)
        return settings().firstOrNull { base in it.keys }
    }

    private fun storedKeys(settings: SyncedSettings): List<String> {
        if (!settings.isPerProfile) return settings.keys.toList()
        val otherProfiles = profiles.profiles.value.filterNot { it.isMain }
        return settings.keys.toList() + otherProfiles.flatMap { profile -> settings.keys.map { SyncedPreferenceStore.profileKey(profile.id, it) } }
    }
}
