package studio.gooofy.arclight.core.storage

interface PreferenceStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}
