package studio.gooofy.arclight.core.storage

import android.content.Context

class SharedPreferencesStore(context: Context) : PreferenceStore {
    private val preferences = context.getSharedPreferences("arclight_preferences", Context.MODE_PRIVATE)

    override fun getString(key: String): String? = preferences.getString(key, null)

    override fun putString(key: String, value: String) {
        preferences.edit().putString(key, value).apply()
    }
}
