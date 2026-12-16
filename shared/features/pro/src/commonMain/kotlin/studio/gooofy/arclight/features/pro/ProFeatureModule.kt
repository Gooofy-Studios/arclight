package studio.gooofy.arclight.features.pro

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.binds
import org.koin.dsl.module
import studio.gooofy.arclight.core.common.AccountLink
import studio.gooofy.arclight.core.common.PlaybackMilestones
import studio.gooofy.arclight.core.common.ProAccess
import studio.gooofy.arclight.features.pro.data.DefaultProRepository
import studio.gooofy.arclight.features.pro.domain.ProRepository
import studio.gooofy.arclight.features.pro.domain.StoreBilling
import studio.gooofy.arclight.features.pro.presentation.PaywallViewModel
import studio.gooofy.arclight.features.pro.presentation.ProViewModel

fun proFeatureModule(billing: StoreBilling?) = module {
    single { DefaultProRepository(billing, get()) } binds arrayOf(ProRepository::class, ProAccess::class, PlaybackMilestones::class, AccountLink::class)
    viewModelOf(::ProViewModel)
    viewModelOf(::PaywallViewModel)
}
