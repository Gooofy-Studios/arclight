package studio.gooofy.arclight.features.pro.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.suspendCancellableCoroutine
import studio.gooofy.arclight.core.common.AccountLink
import studio.gooofy.arclight.core.common.PlaybackMilestones
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.common.ProFeature
import studio.gooofy.arclight.core.storage.PreferenceStore
import studio.gooofy.arclight.features.pro.domain.PlanPeriod
import studio.gooofy.arclight.features.pro.domain.PlansResult
import studio.gooofy.arclight.features.pro.domain.ProRepository
import studio.gooofy.arclight.features.pro.domain.ProStatus
import studio.gooofy.arclight.features.pro.domain.PurchaseResult
import studio.gooofy.arclight.features.pro.domain.RestoreResult
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.pro.domain.StoreError
import kotlin.coroutines.resume

class DefaultProRepository(
    private val billing: StoreBilling?,
    private val store: PreferenceStore,
) : ProRepository, ProAccess, PlaybackMilestones, AccountLink {
    private val _status = MutableStateFlow(loadStatus())
    private val _hasIntroOffer = MutableStateFlow(false)

    override val isAvailable: Boolean = billing != null
    override val status: StateFlow<ProStatus> = _status.asStateFlow()
    override val hasIntroOffer: StateFlow<Boolean> = _hasIntroOffer.asStateFlow()
    override val isPro: Flow<Boolean> = status.map { isUnlocked(it) }

    init {
        billing?.start(::update)
    }

    override fun allows(feature: ProFeature): Boolean = isUnlocked(_status.value)

    override fun playbackStarted() {
        if (isAvailable && !_status.value.isActive && store.getString(INTRO_OFFER_KEY) == null) _hasIntroOffer.value = true
    }

    override fun accountChanged(userId: String?) {
        if (userId != null) billing?.logIn(userId) else billing?.logOut()
    }

    override fun introOfferShown() {
        store.putString(INTRO_OFFER_KEY, true.toString())
        _hasIntroOffer.value = false
    }

    override suspend fun plans(): PlansResult {
        val billing = billing ?: return PlansResult.Failed(StoreError.Unavailable)
        return awaitResult { billing.loadPlans(it) }
    }

    override suspend fun purchase(period: PlanPeriod): PurchaseResult {
        val billing = billing ?: return PurchaseResult.Failed(StoreError.Unavailable)
        return awaitResult<PurchaseResult> { billing.purchase(period, it) }.also { if (it is PurchaseResult.Purchased) update(it.status) }
    }

    override suspend fun restore(): RestoreResult {
        val billing = billing ?: return RestoreResult.Failed(StoreError.Unavailable)
        return awaitResult<RestoreResult> { billing.restore(it) }.also { if (it is RestoreResult.Restored) update(it.status) }
    }

    private fun isUnlocked(status: ProStatus) = !isAvailable || status.isActive

    private fun update(status: ProStatus) {
        store.putString(ACTIVE_KEY, status.isActive.toString())
        store.putString(LIFETIME_KEY, status.isLifetime.toString())
        store.putString(PERIOD_KEY, status.period?.name.orEmpty())
        store.putString(ENDS_ON_KEY, status.endsOn.orEmpty())
        store.putString(WILL_RENEW_KEY, status.willRenew.toString())
        _status.value = status
        if (status.isActive) _hasIntroOffer.value = false
    }

    private fun loadStatus() = ProStatus(
        isActive = store.getString(ACTIVE_KEY).toBoolean(),
        isLifetime = store.getString(LIFETIME_KEY).toBoolean(),
        period = PlanPeriod.entries.firstOrNull { it.name == store.getString(PERIOD_KEY) },
        endsOn = store.getString(ENDS_ON_KEY)?.ifEmpty { null },
        willRenew = store.getString(WILL_RENEW_KEY)?.toBoolean() ?: true,
    )

    private suspend fun <T> awaitResult(request: ((T) -> Unit) -> Unit): T =
        suspendCancellableCoroutine { continuation -> request { if (continuation.isActive) continuation.resume(it) } }

    private companion object {
        const val ACTIVE_KEY = "pro_active"
        const val LIFETIME_KEY = "pro_lifetime"
        const val PERIOD_KEY = "pro_period"
        const val ENDS_ON_KEY = "pro_ends_on"
        const val WILL_RENEW_KEY = "pro_will_renew"
        const val INTRO_OFFER_KEY = "pro_intro_offer_shown"
    }
}
