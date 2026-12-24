package studio.gooofy.arclight.features.pro.domain

interface StoreBilling {
    val customerId: String

    fun start(onStatusChanged: (ProStatus) -> Unit)
    fun loadPlans(onResult: (PlansResult) -> Unit)
    fun purchase(period: PlanPeriod, onResult: (PurchaseResult) -> Unit)
    fun restore(onResult: (RestoreResult) -> Unit)
    fun logIn(userId: String, bringsPurchase: Boolean)
    fun logOut()
}

enum class PlanPeriod { Monthly, Yearly, Lifetime }

data class StorePlan(val period: PlanPeriod, val price: String, val amount: Double, val monthlyPrice: String?, val trialDays: Int)

data class ProStatus(
    val isActive: Boolean,
    val isLifetime: Boolean,
    val period: PlanPeriod? = null,
    val endsOn: String? = null,
    val willRenew: Boolean = true,
) {
    val renews: Boolean get() = isActive && !isLifetime && willRenew

    companion object {
        val Inactive = ProStatus(isActive = false, isLifetime = false)
    }
}

enum class StoreError { Network, NotAllowed, Unavailable, Unknown }

sealed interface PlansResult {
    data class Loaded(val plans: List<StorePlan>) : PlansResult
    data class Failed(val error: StoreError) : PlansResult
}

sealed interface PurchaseResult {
    data class Purchased(val status: ProStatus) : PurchaseResult
    data object Cancelled : PurchaseResult
    data object Pending : PurchaseResult
    data class Failed(val error: StoreError) : PurchaseResult
}

sealed interface RestoreResult {
    data class Restored(val status: ProStatus) : RestoreResult
    data class Failed(val error: StoreError) : RestoreResult
}
