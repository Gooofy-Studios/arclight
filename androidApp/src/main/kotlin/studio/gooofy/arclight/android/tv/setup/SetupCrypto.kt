package studio.gooofy.arclight.android.tv.setup

import com.ionspin.kotlin.crypto.LibsodiumInitializer
import com.ionspin.kotlin.crypto.box.Box
import com.ionspin.kotlin.crypto.box.BoxKeyPair
import com.ionspin.kotlin.crypto.box.crypto_box_NONCEBYTES
import com.ionspin.kotlin.crypto.util.LibsodiumRandom
import com.ionspin.kotlin.crypto.util.encodeToUByteArray
import kotlin.io.encoding.Base64
import kotlinx.serialization.Serializable

@Serializable
class SealedMessage(val key: String = "", val nonce: String, val box: String)

interface SetupCrypto {
    val publicKey: String
    fun open(message: SealedMessage): String?
    fun seal(text: String, recipientKey: String): SealedMessage
}

@OptIn(ExperimentalUnsignedTypes::class)
class SodiumSetupCrypto private constructor(private val keys: BoxKeyPair) : SetupCrypto {
    override val publicKey: String = keys.publicKey.encoded()

    override fun open(message: SealedMessage): String? = try {
        Box.openEasy(message.box.decoded(), message.nonce.decoded(), message.key.decoded(), keys.secretKey).toByteArray().decodeToString()
    } catch (_: Throwable) {
        null
    }

    override fun seal(text: String, recipientKey: String): SealedMessage {
        val nonce = LibsodiumRandom.buf(crypto_box_NONCEBYTES)
        return SealedMessage(nonce = nonce.encoded(), box = Box.easy(text.encodeToUByteArray(), nonce, recipientKey.decoded(), keys.secretKey).encoded())
    }

    private fun UByteArray.encoded(): String = Base64.encode(toByteArray())

    private fun String.decoded(): UByteArray = Base64.decode(this).toUByteArray()

    companion object {
        suspend fun create(): SodiumSetupCrypto {
            if (!LibsodiumInitializer.isInitialized()) LibsodiumInitializer.initialize()
            return SodiumSetupCrypto(Box.keypair())
        }
    }
}
