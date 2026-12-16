package studio.gooofy.arclight.core.testing

import studio.gooofy.arclight.core.storage.SecureStore

class InMemorySecureStore : SecureStore {
    private val values = mutableMapOf<String, String>()

    override fun getString(key: String): String? = values[key]

    override fun putString(key: String, value: String) {
        values[key] = value
    }

    override fun remove(key: String) {
        values.remove(key)
    }
}
