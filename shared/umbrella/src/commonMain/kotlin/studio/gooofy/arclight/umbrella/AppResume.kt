package studio.gooofy.arclight.umbrella

import studio.gooofy.arclight.core.storage.SourceAccess
import studio.gooofy.arclight.features.account.domain.SyncEngine

class AppResume(private val sources: SourceAccess, private val sync: SyncEngine) {
    fun resumed() {
        sources.recheck()
        sync.resume()
    }
}
