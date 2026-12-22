package studio.gooofy.arclight.umbrella

import android.content.Context
import android.os.Build
import org.koin.core.module.Module
import java.util.Locale
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.storage.KeystoreSecureStore
import studio.gooofy.arclight.core.storage.SharedPreferencesStore
import studio.gooofy.arclight.features.account.data.AccountServer
import studio.gooofy.arclight.features.cast.data.AndroidNearbyNetwork
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.settings.domain.CrashReportConsent

fun arclightAndroidModules(context: Context, appVersion: String, isDebugBuild: Boolean, billing: StoreBilling?, accountServer: AccountServer?, traktClientId: String): List<Module> =
    arclightModules(
        ClientInfo("Arclight", appVersion, Build.MODEL, Locale.getDefault().language, isDebugBuild),
        secureStore = { KeystoreSecureStore(context) },
        preferenceStore = { SharedPreferencesStore(context) },
        billing = billing,
        accountServer = accountServer,
        nearbyNetwork = { AndroidNearbyNetwork(context) },
        traktClientId = traktClientId,
    )

fun crashReportConsent(context: Context) = CrashReportConsent(SharedPreferencesStore(context))
