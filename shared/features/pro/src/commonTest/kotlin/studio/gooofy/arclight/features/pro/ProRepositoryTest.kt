package studio.gooofy.arclight.features.pro

import studio.gooofy.arclight.core.common.ProFeature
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
    fun proFeaturesFollowTheStore() {
        val repository = DefaultProRepository(billing, store)
        assertFalse(repository.allows(ProFeature.AutoSkip))

        billing.report(active)

        assertTrue(repository.allows(ProFeature.AutoSkip))
    }

    @Test
    fun everythingIsUnlockedWithoutAStore() {
        val repository = DefaultProRepository(billing = null, store)

        assertTrue(repository.allows(ProFeature.MoreSources))
    }

    @Test
    fun theLastKnownStatusIsUsedAtLaunch() {
        DefaultProRepository(billing, store)
        billing.report(active)

        assertTrue(DefaultProRepository(FakeStoreBilling(), store).allows(ProFeature.MoreSources))
    }

    @Test
    fun thePlanAndRenewalAreRememberedForSettings() {
        DefaultProRepository(billing, store)
        billing.report(ProStatus(isActive = true, isLifetime = false, period = PlanPeriod.Yearly, endsOn = "12 Dec 2027"))

        val status = DefaultProRepository(FakeStoreBilling(), store).status.value
        assertEquals("Yearly, renews 12 Dec 2027", ProState(isAvailable = true, status, hasIntroOffer = false).settingsValue)
        assertEquals("Yearly, ends 12 Dec 2027", ProState(isAvailable = true, status.copy(willRenew = false), hasIntroOffer = false).settingsValue)
    }

    @Test
    fun theStoreFollowsTheAccount() {
        val repository = DefaultProRepository(billing, store)

        repository.accountChanged("user-1")
        assertEquals("user-1", billing.userId)

        repository.accountChanged(null)
        assertNull(billing.userId)
    }

    @Test
    fun theIntroOfferComesOnceAfterTheFirstPlayback() {
        val repository = DefaultProRepository(billing, store)
        assertFalse(repository.hasIntroOffer.value)

        repository.playbackStarted()
        assertTrue(repository.hasIntroOffer.value)

        repository.introOfferShown()
        repository.playbackStarted()
        assertFalse(repository.hasIntroOffer.value)
    }

    @Test
    fun proUsersGetNoIntroOffer() {
        val repository = DefaultProRepository(billing, store)
        billing.report(active)

        repository.playbackStarted()

        assertFalse(repository.hasIntroOffer.value)
    }

    @Test
    fun theFirstServerIsFreeAndMoreNeedPro() {
        val free = ProState(isAvailable = true, status = ProStatus.Inactive, hasIntroOffer = false)

        assertTrue(free.canAddServer(serverCount = 0))
        assertFalse(free.canAddServer(serverCount = 1))
        assertTrue(free.copy(status = active).canAddServer(serverCount = 3))
    }
}
