package studio.gooofy.arclight.features.playback.domain

import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.core.common.ProFeature

enum class SkipMode {
    Ask,
    Auto,
    Off,
    ;

    fun allowedBy(pro: ProAccess): SkipMode = if (this == Auto && !pro.allows(ProFeature.AutoSkip)) Ask else this
}
