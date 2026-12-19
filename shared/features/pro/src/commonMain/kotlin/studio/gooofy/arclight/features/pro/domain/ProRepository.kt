package studio.gooofy.arclight.features.pro.domain

import kotlinx.coroutines.flow.StateFlow

interface ProRepository {
    val isAvailable: Boolean
    val status: StateFlow<ProStatus>

    suspend fun plans(): PlansResult
    suspend fun purchase(period: PlanPeriod): PurchaseResult
    suspend fun restore(): RestoreResult
}
