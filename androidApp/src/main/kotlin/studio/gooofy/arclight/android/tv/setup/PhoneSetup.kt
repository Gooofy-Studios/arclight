package studio.gooofy.arclight.android.tv.setup

import android.content.res.AssetManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.seconds
import org.koin.compose.koinInject
import studio.gooofy.arclight.android.open
import studio.gooofy.arclight.core.network.currentLocalSubnet
import studio.gooofy.arclight.features.account.domain.AccountRepository
import studio.gooofy.arclight.features.sources.domain.ServerRepository

private const val PORT = 4680
private val NETWORK_CHECK = 2.seconds
private const val NACL_RESOURCE = "META-INF/resources/webjars/tweetnacl/1.0.3/nacl-fast.min.js"

data class PhoneSetupInvite(val address: String, val code: String) {
    val url: String get() = "http://$address/#$code"
}

@Composable
fun rememberPhoneSetup(isActive: Boolean, onEvent: (PhoneSetupEvent) -> Unit): PhoneSetupInvite? {
    val assets = LocalContext.current.applicationContext.assets
    val servers: ServerRepository = koinInject()
    val accounts: AccountRepository = koinInject()
    val currentOnEvent by rememberUpdatedState(onEvent)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var invite by remember { mutableStateOf<PhoneSetupInvite?>(null) }
    LaunchedEffect(isActive) {
        if (!isActive) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val session = PhoneSetupSession(servers, accounts, SodiumSetupCrypto.create(), assets::setupAsset, { launch { currentOnEvent(it) } })
            try {
                host(session) { invite = it }
            } finally {
                invite = null
            }
        }
    }
    return invite
}

private suspend fun host(session: PhoneSetupSession, onInvite: (PhoneSetupInvite) -> Unit): Unit = coroutineScope {
    val ip = withContext(Dispatchers.IO) { waitForLocalAddress() }
    val server = withContext(Dispatchers.IO) { SetupHttpServer(PORT, session::handle) }
    try {
        server.start(this)
        session.code.collect { onInvite(PhoneSetupInvite("$ip:${server.port}", it)) }
    } finally {
        server.close()
    }
}

private suspend fun waitForLocalAddress(): String {
    while (true) {
        currentLocalSubnet()?.let { return it.address }
        delay(NETWORK_CHECK)
    }
}

private fun AssetManager.setupAsset(name: String): ByteArray {
    val stream = if (name == "nacl.js") checkNotNull(PhoneSetupInvite::class.java.classLoader?.getResourceAsStream(NACL_RESOURCE)) else open("tv-setup/$name")
    return stream.use { it.readBytes() }
}
