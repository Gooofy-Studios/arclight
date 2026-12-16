package studio.gooofy.arclight.core.storage

import studio.gooofy.arclight.core.model.MAIN_PROFILE_ID

class ActiveProfile(
    private val profiles: ProfileStore,
    private val sessions: SessionStore,
    private val settings: () -> List<SyncedSettings>,
) {
    fun select(id: String) {
        profiles.select(id)
        refresh()
    }

    fun refresh() {
        if (profiles.profile(profiles.activeId.value) == null) profiles.select(MAIN_PROFILE_ID)
        sessions.refresh()
        settings().filter { it.isPerProfile }.forEach { it.reload() }
    }
}
