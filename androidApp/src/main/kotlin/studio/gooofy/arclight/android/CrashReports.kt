package studio.gooofy.arclight.android

import android.content.Context
import io.sentry.Sentry
import io.sentry.SentryEvent
import io.sentry.android.core.SentryAndroid
import io.sentry.android.core.SentryAndroidOptions
import studio.gooofy.arclight.features.settings.domain.CrashReportPrivacy
import studio.gooofy.arclight.umbrella.crashReportConsent

object CrashReports {
    fun start(context: Context) {
        if (BuildConfig.SENTRY_DSN.isNotEmpty() && areOn(context)) SentryAndroid.init(context) { it.reportCrashesOnly() }
    }

    fun turn(context: Context, on: Boolean) {
        crashReportConsent(context).isGiven = on
        if (on) start(context) else Sentry.close()
    }

    fun areOn(context: Context): Boolean = crashReportConsent(context).isGiven

    private fun SentryAndroidOptions.reportCrashesOnly() {
        dsn = "https://${BuildConfig.SENTRY_DSN}"
        environment = if (BuildConfig.DEBUG) "debug" else "production"
        maxBreadcrumbs = 0
        isEnableAutoSessionTracking = false
        dataCollection.forceDataCollection()
        dataCollection.userInfo = false
        setBeforeSend { event, _ -> event.withoutAddresses() }
    }

    private fun SentryEvent.withoutAddresses() = apply {
        exceptions?.forEach { exception -> exception.value = exception.value?.let(CrashReportPrivacy::withoutAddresses) }
    }
}
