package studio.gooofy.arclight.features.settings.domain

import studio.gooofy.arclight.core.storage.PreferenceStore

class CrashReportConsent(private val store: PreferenceStore) {
    var isGiven: Boolean
        get() = store.getString(KEY)?.toBooleanStrictOrNull() ?: true
        set(value) = store.putString(KEY, value.toString())

    private companion object {
        const val KEY = "sends_crash_reports"
    }
}
