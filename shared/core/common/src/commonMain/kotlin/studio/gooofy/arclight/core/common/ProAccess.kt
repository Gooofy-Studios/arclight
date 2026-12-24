package studio.gooofy.arclight.core.common

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

interface ProAccess {
    val isPro: Flow<Boolean>

    companion object {
        val Unlocked: ProAccess = FixedProAccess(true)
        val Locked: ProAccess = FixedProAccess(false)
    }
}

private class FixedProAccess(pro: Boolean) : ProAccess {
    override val isPro: Flow<Boolean> = flowOf(pro)
}
