package studio.gooofy.arclight.core.storage

import platform.Foundation.NSUserDefaults

class UserDefaultsStore : PreferenceStore {
    private val defaults = NSUserDefaults.standardUserDefaults

    override fun getString(key: String): String? = defaults.stringForKey(key)

    override fun putString(key: String, value: String) = defaults.setObject(value, forKey = key)
}
