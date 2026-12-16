package studio.gooofy.arclight.core.common

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

enum class ProFeature { AutoSkip, MoreSources, CustomHome, Profiles }

interface ProAccess {
    val isPro: Flow<Boolean>

    fun allows(feature: ProFeature): Boolean

    companion object {
        val Unlocked: ProAccess = FixedProAccess(true)
        val Locked: ProAccess = FixedProAccess(false)
    }
}

private class FixedProAccess(private val pro: Boolean) : ProAccess {
    override val isPro: Flow<Boolean> = flowOf(pro)

    override fun allows(feature: ProFeature): Boolean = pro
}

fun interface PlaybackMilestones {
    fun playbackStarted()

    companion object {
        val None = PlaybackMilestones {}
    }
}
