package studio.gooofy.arclight.core.model

fun isHomeAddress(url: String): Boolean {
    val host = hostOf(url).lowercase().let { plexDirectIpv4(it) ?: it }
    return host == "localhost" || host.endsWith(".local") || isPrivateIpv4(host) || isPrivateIpv6(host)
}

fun isRelayAddress(url: String): Boolean {
    val host = hostOf(url).lowercase()
    return host.endsWith(PLEX_DIRECT) && !isHomeAddress(url) && url.substringAfter("://").substringBefore('/').endsWith(":$PLEX_RELAY_PORT")
}

private fun plexDirectIpv4(host: String): String? =
    host.takeIf { it.endsWith(PLEX_DIRECT) }?.substringBefore('.')?.replace('-', '.')

private const val PLEX_DIRECT = ".plex.direct"
private const val PLEX_RELAY_PORT = 8443

private fun hostOf(url: String): String {
    val authority = url.substringAfter("://").substringBefore('/').substringAfterLast('@')
    return if (authority.startsWith("[")) authority.substringAfter('[').substringBefore(']') else authority.substringBefore(':')
}

private fun isPrivateIpv4(host: String): Boolean {
    val parts = host.split('.').map { it.toIntOrNull() ?: return false }
    if (parts.size != 4) return false
    val (first, second) = parts
    return first == 10 || first == 127 ||
        (first == 172 && second in 16..31) ||
        (first == 192 && second == 168) ||
        (first == 169 && second == 254)
}

private fun isPrivateIpv6(host: String): Boolean =
    ':' in host && (host == "::1" || host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd"))
