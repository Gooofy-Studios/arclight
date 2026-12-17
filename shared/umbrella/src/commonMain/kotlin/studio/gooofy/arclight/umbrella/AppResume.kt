package studio.gooofy.arclight.umbrella

import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.features.cast.data.CastReceiverHost

class AppResume(private val sources: SourceAccess, private val sync: SyncEngine, private val castReceiver: CastReceiverHost) {
    fun resumed() {
        sources.recheck()
        sync.resume()
        castReceiver.start()
    }

    fun paused() {
        castReceiver.stop()
    }
}
