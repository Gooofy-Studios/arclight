package studio.gooofy.arclight.features.pro

import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.PlansResult
import studio.gooofy.arclight.features.pro.domain.ProStatus
import studio.gooofy.arclight.features.pro.domain.PurchaseResult
import studio.gooofy.arclight.features.pro.domain.RestoreResult
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.pro.domain.StorePlan

class FakeStoreBilling : StoreBilling {
    var plans: PlansResult = PlansResult.Loaded(
        listOf(
            StorePlan(PlanPeriod.Monthly, "$0.99", 0.99, null, trialDays = 0),
            StorePlan(PlanPeriod.Lifetime, "$24.99", 24.99, null, trialDays = 0),
            StorePlan(PlanPeriod.Yearly, "$7.99", 7.99, "$0.67", trialDays = 7),
        ),
    )
    var purchaseResult: PurchaseResult = PurchaseResult.Purchased(ProStatus(isActive = true, isLifetime = false))
    var restoreResult: RestoreResult = RestoreResult.Restored(ProStatus.Inactive)
    val purchased = mutableListOf<PlanPeriod>()
    var userId: String? = null
    var broughtPurchase = false
    override val customerId: String get() = userId ?: "anonymous"
    private var onStatusChanged: (ProStatus) -> Unit = {}

    fun report(status: ProStatus) = onStatusChanged(status)

    override fun start(onStatusChanged: (ProStatus) -> Unit) {
        this.onStatusChanged = onStatusChanged
    }

    override fun loadPlans(onResult: (PlansResult) -> Unit) = onResult(plans)

    override fun purchase(period: PlanPeriod, onResult: (PurchaseResult) -> Unit) {
        purchased += period
        onResult(purchaseResult)
    }

    override fun restore(onResult: (RestoreResult) -> Unit) = onResult(restoreResult)

    override fun logIn(userId: String, bringsPurchase: Boolean) {
        this.userId = userId
        broughtPurchase = bringsPurchase
    }

    override fun logOut() {
        userId = null
    }
}
