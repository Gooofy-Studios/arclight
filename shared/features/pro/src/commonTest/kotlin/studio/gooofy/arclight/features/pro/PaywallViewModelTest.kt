package studio.gooofy.arclight.features.pro

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import studio.gooofy.arclight.core.common.ProFeature
import studio.gooofy.arclight.core.testing.InMemoryPreferenceStore
import studio.gooofy.arclight.core.testing.runViewModelTest
import studio.gooofy.arclight.features.pro.data.DefaultProRepository
import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.PlansResult
import studio.gooofy.arclight.features.pro.domain.ProStatus
import studio.gooofy.arclight.features.pro.domain.PurchaseResult
import studio.gooofy.arclight.features.pro.domain.StoreError
import studio.gooofy.arclight.features.pro.presentation.PaywallAction
import studio.gooofy.arclight.features.pro.presentation.PaywallEffect
import studio.gooofy.arclight.features.pro.presentation.PaywallMessage
import studio.gooofy.arclight.features.pro.presentation.PaywallViewModel
import studio.gooofy.arclight.features.pro.presentation.buttonLabel
import studio.gooofy.arclight.features.pro.presentation.detail
import studio.gooofy.arclight.features.pro.presentation.saveLabel
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PaywallViewModelTest {
    private val billing = FakeStoreBilling()
    private val repository = DefaultProRepository(billing, InMemoryPreferenceStore())

    @Test
    fun plansAreOrderedWithYearlyPicked() = runViewModelTest {
        val state = paywall().state.value

        assertEquals(listOf(PlanPeriod.Monthly, PlanPeriod.Yearly, PlanPeriod.Lifetime), state.plans.map { it.period })
        assertEquals(PlanPeriod.Yearly, state.selected)
        assertEquals("Start free trial", state.buttonLabel)
        assertEquals("14 days free, then $14.99 a year", state.selectedPlan?.detail)
        assertEquals("Save 37%", state.saveLabel(state.plans.first { it.period == PlanPeriod.Yearly }))
        assertNull(state.saveLabel(state.plans.first { it.period == PlanPeriod.Monthly }))
    }

    @Test
    fun buyingUnlocksPro() = runViewModelTest {
        val paywall = paywall()

        paywall.onAction(PaywallAction.Select(PlanPeriod.Lifetime))
        assertEquals("Buy for $59.99", paywall.state.value.buttonLabel)
        paywall.onAction(PaywallAction.Purchase)
        testScheduler.advanceUntilIdle()

        assertEquals(listOf(PlanPeriod.Lifetime), billing.purchased)
        assertEquals(PaywallEffect.Unlocked, paywall.effects.first())
        assertTrue(repository.allows(ProFeature.AutoSkip))
    }

    @Test
    fun cancellingLeavesThePaywallAsItWas() = runViewModelTest {
        billing.purchaseResult = PurchaseResult.Cancelled
        val paywall = paywall()

        paywall.onAction(PaywallAction.Purchase)
        testScheduler.advanceUntilIdle()

        assertNull(paywall.state.value.message)
        assertNull(paywall.state.value.activity)
    }

    @Test
    fun aPendingPurchaseSaysSo() = runViewModelTest {
        billing.purchaseResult = PurchaseResult.Pending
        val paywall = paywall()

        paywall.onAction(PaywallAction.Purchase)
        testScheduler.advanceUntilIdle()

        assertEquals(PaywallMessage.Pending, paywall.state.value.message)
    }

    @Test
    fun restoringWithNothingToRestoreSaysSo() = runViewModelTest {
        val paywall = paywall()

        paywall.onAction(PaywallAction.Restore)
        testScheduler.advanceUntilIdle()

        assertEquals(PaywallMessage.NothingToRestore, paywall.state.value.message)
    }

    @Test
    fun aFailedLoadCanBeRetried() = runViewModelTest {
        billing.plans = PlansResult.Failed(StoreError.Network)
        val paywall = paywall()
        assertEquals(PaywallMessage.Failed(StoreError.Network), paywall.state.value.message)

        billing.plans = PlansResult.Loaded(listOf(FakeStoreBilling().let { (it.plans as PlansResult.Loaded).plans.first() }))
        paywall.onAction(PaywallAction.Retry)
        testScheduler.advanceUntilIdle()

        assertNull(paywall.state.value.message)
        assertEquals(PlanPeriod.Monthly, paywall.state.value.selected)
    }

    private fun TestScope.paywall() = PaywallViewModel(repository).also { testScheduler.advanceUntilIdle() }
}
