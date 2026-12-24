package studio.gooofy.arclight.features.pro

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.features.pro.data.DefaultProRepository
import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.ProStatus
import studio.gooofy.arclight.features.pro.presentation.ProState
import studio.gooofy.arclight.features.pro.presentation.settingsValue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProRepositoryTest {
    private val billing = FakeStoreBilling()
    private val store = InMemoryPreferenceStore()
    private val active = ProStatus(isActive = true, isLifetime = false)

    @Test
    fun proFollowsTheStore() = runTest {
        val repository = DefaultProRepository(billing, store)
        assertFalse(repository.isPro.first())

        billing.report(active)

        assertTrue(repository.isPro.first())
    }

    @Test
    fun proIsUnlockedWithoutAStore() = runTest {
        val repository = DefaultProRepository(billing = null, store)

        assertTrue(repository.isPro.first())
    }

    @Test
    fun theLastKnownStatusIsUsedAtLaunch() = runTest {
        DefaultProRepository(billing, store)
        billing.report(active)

        assertTrue(DefaultProRepository(FakeStoreBilling(), store).isPro.first())
    }

    @Test
    fun thePlanAndRenewalAreRememberedForSettings() {
        DefaultProRepository(billing, store)
        billing.report(ProStatus(isActive = true, isLifetime = false, period = PlanPeriod.Yearly, endsOn = "12 Dec 2027"))

        val status = DefaultProRepository(FakeStoreBilling(), store).status.value
        assertEquals("Yearly, renews 12 Dec 2027", ProState(isAvailable = true, status).settingsValue)
        assertEquals("Yearly, ends 12 Dec 2027", ProState(isAvailable = true, status.copy(willRenew = false)).settingsValue)
    }

    @Test
    fun theStoreFollowsTheAccount() {
        val repository = DefaultProRepository(billing, store)

        repository.accountChanged("user-1", isNewSignIn = false)
        assertEquals("user-1", billing.userId)
        assertFalse(billing.broughtPurchase)

        repository.accountChanged(null, isNewSignIn = false)
        assertNull(billing.userId)
    }

    @Test
    fun signingInBringsThePurchaseToTheAccount() {
        DefaultProRepository(billing, store).accountChanged("user-1", isNewSignIn = true)

        assertTrue(billing.broughtPurchase)
    }
}
