package studio.gooofy.arclight.features.pro.presentation

import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.ProStatus
import studio.gooofy.arclight.features.pro.domain.StoreError
import studio.gooofy.arclight.features.pro.domain.StorePlan

object PaywallCopy {
    const val TITLE = "Arclight Pro"
    const val SUBTITLE = "Everything in Arclight is free. Pro adds an account that syncs your devices."
    val features = listOf(
        "Your servers and sign-ins on every device",
        "Settings, profiles and home screen in sync",
        "Encrypted, so only you can read it",
        "Just a code, with no email or password",
        "Supports the developer",
    )
    const val ENTER_ACCOUNT = "Enter account number"
    const val ACCOUNT_HINT = "If you have an account, enter your number instead of restoring, so Pro stays with it."
    const val RESTORE = "Restore purchases"
    const val RETRY = "Try again"
    const val RENEWAL_NOTE = "Subscriptions renew automatically until you cancel them in your store account."
    const val TERMS = "Terms of use"
    const val PRIVACY = "Privacy policy"
    const val MANAGE = "Manage subscription"
}

val StorePlan.title: String
    get() = when (period) {
        PlanPeriod.Yearly -> "Yearly"
        PlanPeriod.Monthly -> "Monthly"
        PlanPeriod.Lifetime -> "Lifetime"
    }

val StorePlan.priceUnit: String
    get() = when (period) {
        PlanPeriod.Yearly -> "per year"
        PlanPeriod.Monthly -> "per month"
        PlanPeriod.Lifetime -> "once"
    }

val StorePlan.detail: String
    get() = when (period) {
        PlanPeriod.Monthly -> "Cancel any time"
        PlanPeriod.Lifetime -> "Pay once, every platform"
        PlanPeriod.Yearly -> when {
            trialDays > 0 -> "$trialDays days free, then $price a year"
            monthlyPrice != null -> "$monthlyPrice a month"
            else -> "Billed once a year"
        }
    }

fun PaywallState.saveLabel(plan: StorePlan): String? {
    if (plan.period != PlanPeriod.Yearly) return null
    val monthly = plans.firstOrNull { it.period == PlanPeriod.Monthly }?.takeIf { it.amount > 0 } ?: return null
    val percent = ((1 - plan.amount / (monthly.amount * MONTHS_IN_YEAR)) * 100).toInt()
    return "Save $percent%".takeIf { percent > 0 }
}

private const val MONTHS_IN_YEAR = 12

val PaywallState.buttonLabel: String
    get() = when (activity) {
        PaywallActivity.Purchasing -> "Purchasing"
        PaywallActivity.Restoring -> "Restoring"
        else -> selectedPlan?.purchaseLabel ?: "Continue"
    }

private val StorePlan.purchaseLabel: String
    get() = when {
        trialDays > 0 -> "Start free trial"
        period == PlanPeriod.Lifetime -> "Buy for $price"
        else -> "Subscribe"
    }

val PaywallMessage.text: String
    get() = when (this) {
        is PaywallMessage.Failed -> error.text
        PaywallMessage.Pending -> "Your purchase is waiting for approval. Pro unlocks as soon as it goes through."
        PaywallMessage.NothingToRestore -> "There's no Pro purchase on this store account."
    }

private val StoreError.text: String
    get() = when (this) {
        StoreError.Network -> "Can't reach the store. Check your connection and try again."
        StoreError.NotAllowed -> "Purchases are turned off on this device."
        StoreError.Unavailable -> "Purchases aren't available right now."
        StoreError.Unknown -> "Something went wrong with the store. Try again."
    }

val ProState.settingsValue: String
    get() = when {
        status.isLifetime -> "Lifetime"
        !status.isActive -> "Not active"
        else -> listOfNotNull(status.period?.let(::periodName), status.renewal).joinToString(", ").ifEmpty { "Active" }
    }

fun ProState.summary(profileCount: Int): String {
    val plan = if (isPro) PaywallCopy.TITLE else "Free"
    return if (profileCount > 1) "$plan, $profileCount profiles" else plan
}

private val ProStatus.renewal: String?
    get() = endsOn?.let { if (willRenew) "renews $it" else "ends $it" }

private fun periodName(period: PlanPeriod) = when (period) {
    PlanPeriod.Yearly -> "Yearly"
    PlanPeriod.Monthly -> "Monthly"
    PlanPeriod.Lifetime -> "Lifetime"
}
