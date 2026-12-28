package studio.gooofy.arclight.features.library.presentation

import studio.gooofy.arclight.core.model.SourceSession

data class HomeServerOption(val sourceId: String?, val name: String)

data class HomeServerMenu(val options: List<HomeServerOption>, val chosen: String?) {
    val label: String get() = options.firstOrNull { it.sourceId == chosen }?.name ?: ALL_SERVERS

    companion object {
        const val ALL_SERVERS = "All"

        fun of(sessions: List<SourceSession>, chosen: String?): HomeServerMenu? {
            if (sessions.size < 2) return null
            val servers = sessions.map { HomeServerOption(it.sourceId.value, it.name) }
            return HomeServerMenu(listOf(HomeServerOption(null, ALL_SERVERS)) + servers, chosen)
        }
    }
}

internal fun List<SourceSession>.chosenServer(server: String?): String? =
    server?.takeIf { id -> size > 1 && any { it.sourceId.value == id } }

internal fun List<SourceSession>.shown(server: String?): List<SourceSession> =
    chosenServer(server)?.let { id -> filter { it.sourceId.value == id } } ?: this
