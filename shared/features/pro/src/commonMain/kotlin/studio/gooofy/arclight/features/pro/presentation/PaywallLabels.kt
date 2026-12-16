package studio.gooofy.arclight.features.pro.presentation

import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.StoreError
import studio.gooofy.arclight.features.pro.domain.StorePlan

object PaywallCopy {
    const val TITLE = "Arclight Pro"
    const val SUBTITLE = "Picture and sound quality are free, always. Pro is for bigger setups, and it keeps Arclight going."
    val features = listOf(
        "Add as many servers as you like",
        "Skip intros and credits automatically",
        "Every Pro feature we add next",
    )
    const val RESTORE = "Restore purchases"
    const val RETRY = "Try again"
    const val RENEWAL_NOTE = "Subscriptions renew automatically until you cancel them in your store account."
}

val StorePlan.title: String
    get() = when (period) {
        PlanPeriod.Yearly -> "Yearly"
        PlanPeriod.Monthly -> "Monthly"
        PlanPeriod.Lifetime -> "Lifetime"
    }

val StorePlan.priceLabel: String
    get() = when (period) {
        PlanPeriod.Yearly -> "$price a year"
        PlanPeriod.Monthly -> "$price a month"
        PlanPeriod.Lifetime -> "$price once"
    }

val StorePlan.detail: String?
    get() = listOfNotNull(
        trialDays.takeIf { it > 0 }?.let { "$it days free" },
        monthlyPrice?.takeIf { period == PlanPeriod.Yearly }?.let { "$it a month" },
        "Pay once, keep it".takeIf { period == PlanPeriod.Lifetime },
    ).joinToString(", ").ifEmpty { null }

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
        status.isActive -> "Active"
        else -> "Not active"
    }
