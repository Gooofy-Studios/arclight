package studio.gooofy.arclight.core.common

enum class ProFeature { AutoSkip }

fun interface ProAccess {
    fun allows(feature: ProFeature): Boolean

    companion object {
        val Unlocked = ProAccess { true }
    }
}
