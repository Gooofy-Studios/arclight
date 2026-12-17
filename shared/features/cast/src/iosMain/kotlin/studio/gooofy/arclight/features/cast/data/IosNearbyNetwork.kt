package studio.gooofy.arclight.features.cast.data

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ObjCSignatureOverride
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import platform.Foundation.NSData
import platform.Foundation.NSNetService
import platform.Foundation.NSNetServiceBrowser
import platform.Foundation.NSNetServiceBrowserDelegateProtocol
import platform.Foundation.NSNetServiceDelegateProtocol
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.darwin.NSObject
import studio.gooofy.arclight.features.cast.domain.AdvertisedDevice
import studio.gooofy.arclight.features.cast.domain.NearbyDevice
import studio.gooofy.arclight.features.cast.domain.NearbyNetwork

class IosNearbyNetwork : NearbyNetwork {
    @OptIn(BetaInteropApi::class)
    override fun advertise(device: AdvertisedDevice): AutoCloseable {
        val service = NSNetService(domain = LOCAL_DOMAIN, type = SERVICE_TYPE, name = device.name, port = device.port)
        val id = NSString.create(string = device.id).dataUsingEncoding(NSUTF8StringEncoding)
        service.setTXTRecordData(NSNetService.dataFromTXTRecordDictionary(mapOf<Any?, Any?>(DEVICE_ID_KEY to id)))
        service.publish()
        return AutoCloseable { service.stop() }
    }

    override fun browse(): Flow<List<NearbyDevice>> = callbackFlow {
        val browser = NSNetServiceBrowser()
        val delegate = BrowserDelegate { trySend(it) }
        browser.delegate = delegate
        trySend(emptyList())
        browser.searchForServicesOfType(SERVICE_TYPE, inDomain = LOCAL_DOMAIN)
        awaitClose {
            browser.stop()
            delegate.stop()
        }
    }
}

private class BrowserDelegate(private val onChange: (List<NearbyDevice>) -> Unit) :
    NSObject(), NSNetServiceBrowserDelegateProtocol, NSNetServiceDelegateProtocol {
    private val services = mutableListOf<NSNetService>()
    private val devices = mutableMapOf<String, NearbyDevice>()

    @ObjCSignatureOverride
    override fun netServiceBrowser(browser: NSNetServiceBrowser, didFindService: NSNetService, moreComing: Boolean) {
        services += didFindService
        didFindService.delegate = this
        didFindService.resolveWithTimeout(RESOLVE_TIMEOUT_SECONDS)
    }

    @ObjCSignatureOverride
    override fun netServiceBrowser(browser: NSNetServiceBrowser, didRemoveService: NSNetService, moreComing: Boolean) {
        services.removeAll { it.name == didRemoveService.name }
        devices.remove(didRemoveService.name)
        onChange(devices.values.toList())
    }

    override fun netServiceDidResolveAddress(sender: NSNetService) {
        val device = sender.toDevice() ?: return
        devices[sender.name] = device
        onChange(devices.values.toList())
    }

    fun stop() {
        services.forEach { it.stop() }
        services.clear()
    }
}

@OptIn(BetaInteropApi::class)
private fun NSNetService.toDevice(): NearbyDevice? {
    val host = hostName ?: return null
    val record = TXTRecordData()?.let { NSNetService.dictionaryFromTXTRecordData(it) } ?: return null
    val id = (record[DEVICE_ID_KEY] as? NSData)?.let { NSString.create(data = it, encoding = NSUTF8StringEncoding)?.toString() } ?: return null
    return NearbyDevice(id, name, host, port.toInt())
}

private const val SERVICE_TYPE = "$NEARBY_SERVICE_TYPE."
private const val LOCAL_DOMAIN = "local."
private const val RESOLVE_TIMEOUT_SECONDS = 5.0
