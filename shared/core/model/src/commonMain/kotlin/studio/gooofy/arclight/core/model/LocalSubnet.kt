package studio.gooofy.arclight.core.model

private const val SCANNED_PREFIX_LENGTH = 24

data class LocalSubnet(val address: String, val prefixLength: Int) {
    val neighbours: List<String>
        get() {
            val own = ipv4ToInt(address) ?: return emptyList()
            val bits = 32 - prefixLength.coerceAtLeast(SCANNED_PREFIX_LENGTH)
            val network = own and (-1 shl bits)
            val hostCount = (1 shl bits) - 2
            return (1..hostCount).map { network + it }.filter { it != own }.map(::intToIpv4)
        }
}

private fun ipv4ToInt(address: String): Int? {
    val parts = address.split('.').map { it.toIntOrNull()?.takeIf { part -> part in 0..255 } ?: return null }
    return parts.takeIf { it.size == 4 }?.fold(0) { value, part -> (value shl 8) or part }
}

private fun intToIpv4(value: Int): String = (3 downTo 0).joinToString(".") { ((value ushr (it * 8)) and 0xFF).toString() }
