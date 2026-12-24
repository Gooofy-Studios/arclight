package studio.gooofy.arclight.features.account.data

import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.model.Profile
import studio.gooofy.arclight.core.storage.ActiveProfile
import studio.gooofy.arclight.core.storage.ProfileStore
import studio.gooofy.arclight.features.account.domain.Exported
import studio.gooofy.arclight.features.account.domain.SyncCollection
import studio.gooofy.arclight.core.model.SyncGroup

class ProfilesSyncCollection(
    private val profiles: ProfileStore,
    private val active: ActiveProfile,
) : SyncCollection {
    override val name: String = ProfileStore.COLLECTION

    override fun group(key: String): SyncGroup = SyncGroup.Servers

    override fun localKeys(): List<String> = profiles.storedIds

    override fun export(key: String): Exported {
        if (key !in profiles.storedIds) return Exported.Absent
        val profile = profiles.profile(key) ?: return Exported.Absent
        return Exported.Present(json.encodeToString(Profile.serializer(), profile))
    }

    override suspend fun apply(key: String, value: String?) {
        if (value == null) profiles.removeSynced(key) else profiles.saveSynced(json.decodeFromString(Profile.serializer(), value))
        active.refresh()
    }

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
    }
}
