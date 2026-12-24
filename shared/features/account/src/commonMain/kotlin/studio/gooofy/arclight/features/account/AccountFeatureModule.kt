package studio.gooofy.arclight.features.account

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module
import studio.gooofy.arclight.core.storage.AccountSync
import studio.gooofy.arclight.core.storage.SyncedPreferenceStore
import studio.gooofy.arclight.features.account.data.AccountServer
import studio.gooofy.arclight.features.account.data.DefaultAccountRepository
import studio.gooofy.arclight.features.account.data.DefaultSyncEngine
import studio.gooofy.arclight.features.account.data.ProfilesSyncCollection
import studio.gooofy.arclight.features.account.data.SecretsSyncCollection
import studio.gooofy.arclight.features.account.data.SettingsSyncCollection
import studio.gooofy.arclight.features.account.data.SodiumAccountCrypto
import studio.gooofy.arclight.features.account.data.SourcesSyncCollection
import studio.gooofy.arclight.features.account.data.StoredSyncChoices
import studio.gooofy.arclight.features.account.data.SupabaseAccountBackend
import studio.gooofy.arclight.features.account.data.SupabaseSyncBackend
import studio.gooofy.arclight.features.account.data.supabaseClient
import studio.gooofy.arclight.features.account.domain.AccountCrypto
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.domain.SyncChoices
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.features.account.presentation.AccountViewModel
import studio.gooofy.arclight.features.account.presentation.WelcomeViewModel

fun accountFeatureModule(server: AccountServer?) = module {
    if (server != null) single { supabaseClient(server, get()) }
    single<AccountCrypto> { SodiumAccountCrypto() }
    single<AccountRepository> { DefaultAccountRepository(server?.let { SupabaseAccountBackend(get()) }, get(), get(), get()) }
    single<SyncChoices> { StoredSyncChoices(get()) }
    single<SyncEngine> {
        val preferences = get<SyncedPreferenceStore>()
        DefaultSyncEngine(
            accounts = get(),
            pro = get(),
            backend = server?.let { SupabaseSyncBackend(get()) },
            crypto = get(),
            collections = listOf(
                ProfilesSyncCollection(get(), get()),
                SettingsSyncCollection(preferences, get()) { getAll() },
                SourcesSyncCollection(get(), get(), get()),
                SecretsSyncCollection(get()),
            ),
            choices = get(),
            edits = preferences.edits,
            store = preferences,
        )
    } bind AccountSync::class
    viewModelOf(::AccountViewModel)
    viewModelOf(::WelcomeViewModel)
}
