package studio.gooofy.arclight.core.storage

import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings

@OptIn(ExperimentalSettingsImplementation::class)
class KeychainSecureStore : SecureStore {
    private val keychain = KeychainSettings(service = "com.gooofystudios.arclight")

    override fun getString(key: String): String? = keychain.getStringOrNull(key)

    override fun putString(key: String, value: String) = keychain.putString(key, value)

    override fun remove(key: String) = keychain.remove(key)
}
