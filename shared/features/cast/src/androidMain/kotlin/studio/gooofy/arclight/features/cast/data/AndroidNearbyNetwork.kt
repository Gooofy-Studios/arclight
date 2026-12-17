package studio.gooofy.arclight.features.cast.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import studio.gooofy.arclight.features.cast.domain.AdvertisedDevice
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork
import kotlin.coroutines.resume

class AndroidNearbyNetwork(context: Context) : NearbyNetwork {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val resolving = Mutex()

    override fun advertise(device: AdvertisedDevice): AutoCloseable {
        val info = NsdServiceInfo().apply {
            serviceName = device.name
            serviceType = NEARBY_SERVICE_TYPE
            port = device.port
            setAttribute(DEVICE_ID_KEY, device.id)
        }
        val listener = RegistrationListener()
        nsd.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        return AutoCloseable { runCatching { nsd.unregisterService(listener) } }
    }

    override fun browse(): Flow<List<NearbyDevice>> = callbackFlow {
        val found = mutableMapOf<String, NearbyDevice>()
        fun publish() = trySend(synchronized(found) { found.values.toList() })
        val listener = DiscoveryListener(
            onFound = { info ->
                launch {
                    val device = resolve(info) ?: return@launch
                    synchronized(found) { found[info.serviceName] = device }
                    publish()
                }
            },
            onLost = { info ->
                synchronized(found) { found.remove(info.serviceName) }
                publish()
            },
        )
        publish()
        nsd.discoverServices(NEARBY_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose { runCatching { nsd.stopServiceDiscovery(listener) } }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolve(info: NsdServiceInfo): NearbyDevice? = resolving.withLock {
        suspendCancellableCoroutine { continuation ->
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = continuation.resume(null)

                override fun onServiceResolved(serviceInfo: NsdServiceInfo) = continuation.resume(serviceInfo.toDevice())
            })
        }
    }

    @Suppress("DEPRECATION")
    private fun NsdServiceInfo.toDevice(): NearbyDevice? {
        val id = attributes[DEVICE_ID_KEY]?.decodeToString() ?: return null
        val address = host?.hostAddress ?: return null
        return NearbyDevice(id, serviceName, address, port)
    }
}

private class RegistrationListener : NsdManager.RegistrationListener {
    override fun onServiceRegistered(serviceInfo: NsdServiceInfo) = Unit

    override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit

    override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) = Unit

    override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) = Unit
}

private class DiscoveryListener(
    private val onFound: (NsdServiceInfo) -> Unit,
    private val onLost: (NsdServiceInfo) -> Unit,
) : NsdManager.DiscoveryListener {
    override fun onServiceFound(serviceInfo: NsdServiceInfo) = onFound(serviceInfo)

    override fun onServiceLost(serviceInfo: NsdServiceInfo) = onLost(serviceInfo)

    override fun onDiscoveryStarted(serviceType: String) = Unit

    override fun onDiscoveryStopped(serviceType: String) = Unit

    override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) = Unit

    override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) = Unit
}
