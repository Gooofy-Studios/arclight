package studio.gooofy.arclight.android

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.revenuecat.purchases.CustomerInfo
import com.revenuecat.purchases.Offering
import com.revenuecat.purchases.Package
import com.revenuecat.purchases.PackageType
import com.revenuecat.purchases.PurchaseParams
import com.revenuecat.purchases.Purchases
import com.revenuecat.purchases.PurchasesConfiguration
import com.revenuecat.purchases.PurchasesError
import com.revenuecat.purchases.PurchasesErrorCode
import com.revenuecat.purchases.getCustomerInfoWith
import com.revenuecat.purchases.getOfferingsWith
import com.revenuecat.purchases.logInWith
import com.revenuecat.purchases.logOutWith
import com.revenuecat.purchases.models.Period
import com.revenuecat.purchases.models.StoreProduct
import com.revenuecat.purchases.purchaseWith
import com.revenuecat.purchases.restorePurchasesWith
import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.PlansResult
import studio.gooofy.arclight.features.pro.domain.ProStatus
import studio.gooofy.arclight.features.pro.domain.PurchaseResult
import studio.gooofy.arclight.features.pro.domain.RestoreResult
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.pro.domain.StoreError
import studio.gooofy.arclight.features.pro.domain.StorePlan
import java.lang.ref.WeakReference

private const val ENTITLEMENT = "arclight_pro"

class RevenueCatBilling private constructor(application: Application) : StoreBilling {
    private val activities = CurrentActivity().also(application::registerActivityLifecycleCallbacks)

    override fun start(onStatusChanged: (ProStatus) -> Unit) {
        Purchases.sharedInstance.updatedCustomerInfoListener = { onStatusChanged(it.proStatus) }
        Purchases.sharedInstance.getCustomerInfoWith(onError = {}, onSuccess = { onStatusChanged(it.proStatus) })
    }

    override fun loadPlans(onResult: (PlansResult) -> Unit) {
        Purchases.sharedInstance.getOfferingsWith(
            onError = { onResult(PlansResult.Failed(it.storeError)) },
            onSuccess = { offerings ->
                val plans = offerings.current?.availablePackages.orEmpty().mapNotNull { it.plan }
                onResult(if (plans.isEmpty()) PlansResult.Failed(StoreError.Unavailable) else PlansResult.Loaded(plans))
            },
        )
    }

    override fun purchase(period: PlanPeriod, onResult: (PurchaseResult) -> Unit) {
        val activity = activities.current ?: return onResult(PurchaseResult.Failed(StoreError.Unavailable))
        Purchases.sharedInstance.getOfferingsWith(
            onError = { onResult(PurchaseResult.Failed(it.storeError)) },
            onSuccess = { offerings ->
                val pkg = offerings.current?.packageFor(period) ?: return@getOfferingsWith onResult(PurchaseResult.Failed(StoreError.Unavailable))
                Purchases.sharedInstance.purchaseWith(
                    PurchaseParams.Builder(activity, pkg).build(),
                    onError = { error, userCancelled -> onResult(purchaseFailure(error, userCancelled)) },
                    onSuccess = { _, info -> onResult(PurchaseResult.Purchased(info.proStatus)) },
                )
            },
        )
    }

    override fun restore(onResult: (RestoreResult) -> Unit) {
        Purchases.sharedInstance.restorePurchasesWith(
            onError = { onResult(RestoreResult.Failed(it.storeError)) },
            onSuccess = { onResult(RestoreResult.Restored(it.proStatus)) },
        )
    }

    override fun logIn(userId: String) {
        Purchases.sharedInstance.logInWith(userId, onError = {}, onSuccess = { _, _ -> })
    }

    override fun logOut() {
        if (!Purchases.sharedInstance.isAnonymous) Purchases.sharedInstance.logOutWith(onError = {}, onSuccess = {})
    }

    private fun purchaseFailure(error: PurchasesError, userCancelled: Boolean): PurchaseResult = when {
        userCancelled || error.code == PurchasesErrorCode.PurchaseCancelledError -> PurchaseResult.Cancelled
        error.code == PurchasesErrorCode.PaymentPendingError -> PurchaseResult.Pending
        else -> PurchaseResult.Failed(error.storeError)
    }

    companion object {
        fun make(application: Application, apiKey: String): RevenueCatBilling? {
            if (apiKey.isEmpty()) return null
            Purchases.configure(PurchasesConfiguration.Builder(application, apiKey).build())
            return RevenueCatBilling(application)
        }
    }
}

private val CustomerInfo.proStatus: ProStatus
    get() {
        val pro = entitlements[ENTITLEMENT]?.takeIf { it.isActive } ?: return ProStatus.Inactive
        return ProStatus(isActive = true, isLifetime = pro.expirationDate == null)
    }

private fun Offering.packageFor(period: PlanPeriod): Package? = availablePackages.firstOrNull { it.planPeriod == period }

private val Package.planPeriod: PlanPeriod?
    get() = when (packageType) {
        PackageType.ANNUAL -> PlanPeriod.Yearly
        PackageType.MONTHLY -> PlanPeriod.Monthly
        PackageType.LIFETIME -> PlanPeriod.Lifetime
        else -> null
    }

private val Package.plan: StorePlan?
    get() {
        val period = planPeriod ?: return null
        return StorePlan(period, product.price.formatted, product.pricePerMonth()?.formatted, product.trialDays)
    }

private val StoreProduct.trialDays: Int
    get() = defaultOption?.freePhase?.billingPeriod?.days ?: 0

private val Period.days: Int
    get() = when (unit) {
        Period.Unit.DAY -> value
        Period.Unit.WEEK -> value * 7
        Period.Unit.MONTH -> value * 30
        Period.Unit.YEAR -> value * 365
        else -> value
    }

private val PurchasesError.storeError: StoreError
    get() = when (code) {
        PurchasesErrorCode.NetworkError -> StoreError.Network
        PurchasesErrorCode.PurchaseNotAllowedError -> StoreError.NotAllowed
        PurchasesErrorCode.ProductNotAvailableForPurchaseError,
        PurchasesErrorCode.ConfigurationError,
        PurchasesErrorCode.StoreProblemError,
        -> StoreError.Unavailable
        else -> StoreError.Unknown
    }

private class CurrentActivity : Application.ActivityLifecycleCallbacks {
    private var activity = WeakReference<Activity>(null)

    val current: Activity? get() = activity.get()

    override fun onActivityResumed(activity: Activity) {
        this.activity = WeakReference(activity)
    }

    override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
    override fun onActivityStarted(activity: Activity) = Unit
    override fun onActivityPaused(activity: Activity) = Unit
    override fun onActivityStopped(activity: Activity) = Unit
    override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
    override fun onActivityDestroyed(activity: Activity) = Unit
}
