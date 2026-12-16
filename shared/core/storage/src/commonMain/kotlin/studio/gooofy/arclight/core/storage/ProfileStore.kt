package studio.gooofy.arclight.core.storage

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import studio.gooofy.arclight.core.model.MAIN_PROFILE_ID
import studio.gooofy.arclight.core.model.Profile
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

class ProfileStore(private val store: PreferenceStore, private val edits: () -> SyncEdits = { SyncEdits.None }) {
    private val _profiles = MutableStateFlow(withMain(load()))
    private val _activeId = MutableStateFlow(store.getString(ACTIVE_KEY) ?: MAIN_PROFILE_ID)

    val profiles: StateFlow<List<Profile>> = _profiles.asStateFlow()
    val activeId: StateFlow<String> = _activeId.asStateFlow()

    val active: Profile
        get() = profile(_activeId.value) ?: Profile.Main

    val storedIds: List<String>
        get() = load().map { it.id }

    fun profile(id: String): Profile? = _profiles.value.firstOrNull { it.id == id }

    fun select(id: String) {
        _activeId.value = id
        store.putString(ACTIVE_KEY, id)
    }

    fun save(profile: Profile) {
        saveSynced(profile)
        edits().edited(COLLECTION, profile.id)
    }

    fun remove(id: String) {
        removeSynced(id)
        edits().edited(COLLECTION, id)
    }

    fun saveSynced(profile: Profile) = persist { profiles ->
        if (profiles.none { it.id == profile.id }) profiles + profile
        else profiles.map { if (it.id == profile.id) profile else it }
    }

    fun removeSynced(id: String) = persist { profiles -> profiles.filterNot { it.id == id && !it.isMain } }

    @OptIn(ExperimentalUuidApi::class)
    fun newId(): String = Uuid.random().toString()

    private fun persist(change: (List<Profile>) -> List<Profile>) {
        val stored = change(load())
        store.putString(PROFILES_KEY, Json.encodeToString(serializer, stored))
        _profiles.update { withMain(stored) }
    }

    private fun load(): List<Profile> =
        store.getString(PROFILES_KEY)?.let { json.decodeFromString(serializer, it) }.orEmpty()

    private fun withMain(profiles: List<Profile>): List<Profile> =
        if (profiles.any { it.isMain }) profiles.sortedByDescending { it.isMain } else listOf(Profile.Main) + profiles

    companion object {
        const val COLLECTION = "profiles"
        private const val PROFILES_KEY = "profiles"
        private const val ACTIVE_KEY = "active_profile"
        private val json = Json { ignoreUnknownKeys = true }
        private val serializer = ListSerializer(Profile.serializer())
    }
}
