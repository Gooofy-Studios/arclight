package studio.gooofy.arclight.core.testing

import studio.gooofy.arclight.core.storage.PreferenceStore

class InMemoryPreferenceStore : PreferenceStore {
    private val values = mutableMapOf<String, String>()

    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String) {
        values[key] = value
    }
}
