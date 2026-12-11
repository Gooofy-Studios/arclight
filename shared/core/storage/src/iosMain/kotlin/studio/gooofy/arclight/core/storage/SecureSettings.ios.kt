package studio.gooofy.arclight.core.storage

import com.russhwolf.settings.ExperimentalSettingsImplementation
import com.russhwolf.settings.KeychainSettings
import com.russhwolf.settings.Settings

@OptIn(ExperimentalSettingsImplementation::class)
fun secureSettings(): Settings = KeychainSettings(service = "studio.gooofy.arclight")
