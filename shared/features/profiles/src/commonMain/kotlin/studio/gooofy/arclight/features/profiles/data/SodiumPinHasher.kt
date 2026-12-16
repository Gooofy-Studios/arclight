package studio.gooofy.arclight.features.profiles.data

import com.ionspin.kotlin.crypto.LibsodiumInitializer
import com.ionspin.kotlin.crypto.generichash.GenericHash
import com.ionspin.kotlin.crypto.util.LibsodiumUtil
import com.ionspin.kotlin.crypto.util.encodeToUByteArray
import studio.gooofy.arclight.features.profiles.domain.PinHasher

internal class SodiumPinHasher : PinHasher {
    override suspend fun hash(profileId: String, pin: String): String {
        if (!LibsodiumInitializer.isInitialized()) LibsodiumInitializer.initialize()
        return LibsodiumUtil.toHex(GenericHash.genericHash("$profileId:$pin".encodeToUByteArray(), HASH_BYTES))
    }

    private companion object {
        const val HASH_BYTES = 32
    }
}
