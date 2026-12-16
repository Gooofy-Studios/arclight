package studio.gooofy.arclight.features.account

import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module
import studio.gooofy.arclight.features.account.data.AccountServer
import studio.gooofy.arclight.features.account.data.DefaultAccountRepository
import studio.gooofy.arclight.features.account.data.SodiumAccountCrypto
import studio.gooofy.arclight.features.account.data.SupabaseAccountBackend
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.account.presentation.AccountViewModel

fun accountFeatureModule(server: AccountServer?) = module {
    single<AccountRepository> {
        DefaultAccountRepository(server?.let { SupabaseAccountBackend(it, get()) }, SodiumAccountCrypto(), get(), get())
    }
    viewModelOf(::AccountViewModel)
}
