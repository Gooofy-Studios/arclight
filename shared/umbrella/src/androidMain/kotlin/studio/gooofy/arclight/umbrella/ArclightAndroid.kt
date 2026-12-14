package studio.gooofy.arclight.umbrella

import android.content.Context
import android.os.Build
import org.koin.core.module.Module
import java.util.Locale
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.storage.KeystoreSecureStore
import studio.gooofy.arclight.core.storage.SharedPreferencesStore

fun arclightAndroidModules(context: Context, appVersion: String): List<Module> =
    arclightModules(
        ClientInfo("Arclight", appVersion, Build.MODEL, Locale.getDefault().language),
        secureStore = { KeystoreSecureStore(context) },
        preferenceStore = { SharedPreferencesStore(context) },
    )
