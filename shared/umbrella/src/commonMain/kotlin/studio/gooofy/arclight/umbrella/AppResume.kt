package studio.gooofy.arclight.umbrella

import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.account.domain.SyncEngine
import studio.gooofy.arclight.features.cast.data.CastReceiverHost
import studio.gooofy.arclight.features.trakt.domain.TraktEngine

class AppResume(private val sources: SourceAccess, private val sync: SyncEngine, private val castReceiver: CastReceiverHost, private val trakt: TraktEngine) {
    fun resumed() {
        sources.recheck()
        sync.resume()
        trakt.resume()
        castReceiver.start()
    }

    fun paused() {
        sync.pause()
        castReceiver.stop()
    }
}
