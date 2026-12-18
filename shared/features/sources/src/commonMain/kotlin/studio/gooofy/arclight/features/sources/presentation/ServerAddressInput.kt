package studio.gooofy.arclight.features.sources.presentation

enum class ServerScheme(val prefix: String, val label: String, val detail: String) {
    Auto("", "Auto", "Tries https first, then http"),
    Https("https://", "https://", "Secure, for addresses with a certificate"),
    Http("http://", "http://", "Common for servers at home"),
}

data class ServerAddressInput(
    val scheme: ServerScheme = ServerScheme.Auto,
    val host: String = "",
    val path: String = "",
) {
    val isComplete: Boolean get() = host.isNotBlank()

    val candidates: List<String>
        get() {
            val address = host.trim().trimEnd('/') + pathSuffix
            return when {
                SCHEME_SEPARATOR in address -> listOf(address)
                scheme == ServerScheme.Auto -> listOf(ServerScheme.Https.prefix + address, ServerScheme.Http.prefix + address)
                else -> listOf(scheme.prefix + address)
            }
        }

    private val pathSuffix: String
        get() = path.trim().trim('/').takeIf { it.isNotEmpty() }?.let { "/$it" }.orEmpty()

    fun withAddress(address: String): ServerAddressInput {
        val typed = withHost(address)
        return typed.copy(host = typed.host.substringBefore('/'), path = typed.host.substringAfter('/', missingDelimiterValue = ""))
    }

    fun withHost(address: String): ServerAddressInput {
        val typed = ServerScheme.entries.firstOrNull { it != ServerScheme.Auto && address.startsWith(it.prefix, ignoreCase = true) }
            ?: return copy(host = address)
        return copy(scheme = typed, host = address.drop(typed.prefix.length))
    }

    companion object {
        val schemes: List<ServerScheme> = ServerScheme.entries
    }
}

private const val SCHEME_SEPARATOR = "://"
