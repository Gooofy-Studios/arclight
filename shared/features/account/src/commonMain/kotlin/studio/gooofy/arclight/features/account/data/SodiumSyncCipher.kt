package studio.gooofy.arclight.features.account.data

import com.ionspin.kotlin.crypto.generichash.GenericHash
import com.ionspin.kotlin.crypto.secretbox.SecretBox
import com.ionspin.kotlin.crypto.secretbox.crypto_secretbox_NONCEBYTES
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import com.ionspin.kotlin.crypto.util.LibsodiumUtil
import com.ionspin.kotlin.crypto.util.encodeToUByteArray
import studio.gooofy.arclight.features.account.domain.SyncCipher
import kotlin.io.encoding.Base64

@OptIn(ExperimentalUnsignedTypes::class)
internal class SodiumSyncCipher(private val key: UByteArray) : SyncCipher {
    override fun seal(plain: String): String {
        val nonce = LibsodiumRandom.buf(crypto_secretbox_NONCEBYTES)
        val box = SecretBox.easy(plain.encodeToUByteArray(), nonce, key)
        return Base64.encode((nonce + box).toByteArray())
    }

    override fun open(sealed: String): String {
        val bytes = Base64.decode(sealed).toUByteArray()
        val nonce = bytes.copyOfRange(0, crypto_secretbox_NONCEBYTES)
        val box = bytes.copyOfRange(crypto_secretbox_NONCEBYTES, bytes.size)
        return SecretBox.openEasy(box, nonce, key).toByteArray().decodeToString()
    }

    override fun itemKey(collection: String, key: String): String =
        LibsodiumUtil.toHex(GenericHash.genericHash("$collection:$key".encodeToUByteArray(), ITEM_KEY_BYTES, this.key))

    private companion object {
        const val ITEM_KEY_BYTES = 16
    }
}
