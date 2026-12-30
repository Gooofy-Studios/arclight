package studio.gooofy.arclight.features.trakt

import kotlinx.coroutines.flow.Flow
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.core.scope.Scope
import org.koin.dsl.bind
import org.koin.dsl.binds
import org.koin.dsl.module
import studio.gooofy.arclight.core.model.ClientInfo
import studio.gooofy.arclight.core.player.OnlineRatings
import studio.gooofy.arclight.core.player.TitleLists
import studio.gooofy.arclight.core.player.WatchHistory
import studio.gooofy.arclight.features.trakt.data.DefaultTraktEngine
import studio.gooofy.arclight.features.trakt.data.DefaultTraktSignIn
import studio.gooofy.arclight.features.trakt.data.KtorTraktApi
import studio.gooofy.arclight.features.trakt.data.TraktAccounts
import studio.gooofy.arclight.features.trakt.data.TraktApp
import studio.gooofy.arclight.features.trakt.data.TraktClient
import studio.gooofy.arclight.features.trakt.data.TraktLists
import studio.gooofy.arclight.features.trakt.data.TraktRatings
import studio.gooofy.arclight.features.trakt.data.TraktRatingsStore
import studio.gooofy.arclight.features.trakt.data.TraktStateStore
import studio.gooofy.arclight.features.trakt.data.TraktSync
import studio.gooofy.arclight.features.trakt.domain.TraktApi
import studio.gooofy.arclight.features.trakt.domain.TraktEngine
import studio.gooofy.arclight.features.trakt.domain.TraktSignIn
import studio.gooofy.arclight.features.trakt.presentation.TraktViewModel

fun traktFeatureModule(clientId: String, showsOnlineRatings: Scope.() -> Flow<Boolean>) = module {
    single { TraktApp(clientId, userAgent = get<ClientInfo>().let { "${it.appName}/${it.appVersion}" }) }
    single<TraktApi> { KtorTraktApi(get(), get()) }
    singleOf(::TraktAccounts)
    singleOf(::TraktStateStore)
    singleOf(::TraktRatingsStore)
    single { TraktClient(get(), get(), get()) }
    singleOf(::TraktLists) bind TitleLists::class
    single<OnlineRatings> { TraktRatings(get(), get(), get(), showsOnlineRatings()) }
    singleOf(::TraktSync)
    single { DefaultTraktEngine(get(), get(), get(), get(), get()) } binds arrayOf(TraktEngine::class, WatchHistory::class)
    single<TraktSignIn> { DefaultTraktSignIn(get(), get(), get(), get(), get()) }
    viewModelOf(::TraktViewModel)
}
