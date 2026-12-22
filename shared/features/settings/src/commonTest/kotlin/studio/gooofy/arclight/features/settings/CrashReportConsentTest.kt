package studio.gooofy.arclight.features.settings

import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.settings.domain.CrashReportConsent
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrashReportConsentTest {
    private val store = InMemoryPreferenceStore()

    @Test
    fun isGivenByDefault() = assertTrue(CrashReportConsent(store).isGiven)

    @Test
    fun remembersWhenTurnedOff() {
        CrashReportConsent(store).isGiven = false
        assertFalse(CrashReportConsent(store).isGiven)
    }
}
