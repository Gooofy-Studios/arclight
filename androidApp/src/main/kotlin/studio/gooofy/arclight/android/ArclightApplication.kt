package studio.gooofy.arclight.android

import android.app.Application
import androidx.media3.cast.Cast
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import studio.gooofy.arclight.features.account.data.AccountServer
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.features.trakt.domain.TraktEngine
import studio.gooofy.arclight.umbrella.arclightAndroidModules

class ArclightApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        CrashReports.start(this)
        Cast.getSingletonInstance(this).initialize()
        val koin = startKoin {
            androidContext(this@ArclightApplication)
            modules(
                arclightAndroidModules(
                    this@ArclightApplication,
                    BuildConfig.VERSION_NAME,
                    BuildConfig.DEBUG,
                    RevenueCatBilling.make(this@ArclightApplication, BuildConfig.REVENUECAT_KEY),
                    AccountServer.of(BuildConfig.SUPABASE_PROJECT, BuildConfig.SUPABASE_KEY),
                    BuildConfig.TRAKT_CLIENT_ID,
                ),
            )
        }.koin
        koin.get<SyncEngine>().start()
        koin.get<TraktEngine>().start()
    }
}
