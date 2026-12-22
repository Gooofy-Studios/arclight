package studio.gooofy.arclight.features.account.data

import studio.gooofy.arclight.core.storage.SyncedSecrets
import studio.gooofy.arclight.features.account.domain.Exported
import studio.gooofy.arclight.features.account.domain.SyncCollection
import studio.gooofy.arclight.features.account.domain.SyncGroup

class SecretsSyncCollection(private val secrets: SyncedSecrets) : SyncCollection {
    override val name: String = SyncedSecrets.COLLECTION
    override val group: SyncGroup = SyncGroup.Servers

    override fun localKeys(): List<String> = secrets.values.value.keys.toList()

    override fun export(key: String): Exported = secrets.values.value[key]?.let(Exported::Present) ?: Exported.Absent

    override suspend fun apply(key: String, value: String?) {
        if (value == null) secrets.removeSynced(key) else secrets.putSynced(key, value)
    }
}
