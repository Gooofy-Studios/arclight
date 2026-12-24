package studio.gooofy.arclight.features.account.data

import com.ionspin.kotlin.crypto.LibsodiumInitializer
import com.ionspin.kotlin.crypto.generichash.GenericHash
import com.ionspin.kotlin.crypto.kdf.Kdf
import com.ionspin.kotlin.crypto.pwhash.PasswordHash
import com.ionspin.kotlin.crypto.pwhash.crypto_pwhash_argon2id_ALG_ARGON2ID13
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import com.ionspin.kotlin.crypto.util.LibsodiumUtil
import com.ionspin.kotlin.crypto.util.encodeToUByteArray
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import studio.gooofy.arclight.features.account.domain.AccountCrypto
import studio.gooofy.arclight.features.account.domain.AccountKeys
import studio.gooofy.arclight.features.account.domain.AccountNumber
import studio.gooofy.arclight.features.account.domain.SyncCipher

@OptIn(ExperimentalUnsignedTypes::class)
class SodiumAccountCrypto : AccountCrypto {
    override suspend fun randomNumber(): AccountNumber {
        ensureInitialized()
        return AccountNumber.random { LibsodiumRandom.uniform(AccountNumber.ALPHABET.length.toUInt()).toInt() }
    }

    override suspend fun deriveKeys(number: AccountNumber): AccountKeys = withContext(Dispatchers.IO) {
        ensureInitialized()
        val master = PasswordHash.pwhash(KEY_BYTES, number.code, SALT, OPS_LIMIT, MEM_LIMIT, crypto_pwhash_argon2id_ALG_ARGON2ID13)
        val loginKey = Kdf.deriveFromKey(LOGIN_KEY_ID, KEY_BYTES, CONTEXT, master)
        val vaultKey = Kdf.deriveFromKey(VAULT_KEY_ID, KEY_BYTES, CONTEXT, master)
        AccountKeys(
            email = LibsodiumUtil.toHex(GenericHash.genericHash(loginKey, EMAIL_HASH_BYTES)) + EMAIL_DOMAIN,
            loginKey = LibsodiumUtil.toHex(loginKey),
            vaultKey = LibsodiumUtil.toHex(vaultKey),
        )
    }

    override suspend fun syncCipher(vaultKey: String): SyncCipher {
        ensureInitialized()
        return SodiumSyncCipher(LibsodiumUtil.fromHex(vaultKey))
    }

    private suspend fun ensureInitialized() {
        if (!LibsodiumInitializer.isInitialized()) LibsodiumInitializer.initialize()
    }

    private companion object {
        val SALT = "arclight-acct-v1".encodeToUByteArray()
        const val CONTEXT = "arclacct"
        const val KEY_BYTES = 32
        const val EMAIL_HASH_BYTES = 16
        const val EMAIL_DOMAIN = "@accounts.gooofystudios.com"
        const val OPS_LIMIT = 3UL
        const val MEM_LIMIT = 64 * 1024 * 1024
        const val LOGIN_KEY_ID = 1u
        const val VAULT_KEY_ID = 2u
    }
}
