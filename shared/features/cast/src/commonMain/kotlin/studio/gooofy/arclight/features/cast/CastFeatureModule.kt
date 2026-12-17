package studio.gooofy.arclight.features.cast

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.features.cast.data.ArclightDevices
import studio.gooofy.arclight.features.cast.data.CastAccounts
import studio.gooofy.arclight.features.cast.data.CastReceiverHost
import studio.gooofy.arclight.features.cast.data.TcpCastTransport
import studio.gooofy.arclight.features.cast.domain.CastRemote
import studio.gooofy.arclight.features.cast.domain.CastTransport
import studio.gooofy.arclight.features.cast.domain.DeviceCasting
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork
import studio.gooofy.arclight.features.cast.presentation.CastDevicesViewModel
import studio.gooofy.arclight.features.cast.presentation.CastSignInViewModel

fun castFeatureModule(network: () -> NearbyNetwork) = module {
    single { network() }
    single<CastTransport> { TcpCastTransport() }
    single { CastAccounts(get(), get()) }
    single { CastReceiverHost(get(), get(), get(), get(), get()) } bind CastRemote::class
    single { ArclightDevices(get(), get(), get(), get()) } bind DeviceCasting::class
    viewModelOf(::CastDevicesViewModel)
    viewModelOf(::CastSignInViewModel)
}
