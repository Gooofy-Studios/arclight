package studio.gooofy.arclight.features.settings.domain

private const val REMOVED = "<address>"
private val ADDRESSES = listOf(
    Regex("""\b[a-zA-Z][a-zA-Z0-9+.-]*://[^\s"']+"""),
    Regex("""(?<=host ")[^"]+"""),
    Regex("""(?:[\w.-]*/)?\b\d{1,3}(?:\.\d{1,3}){3}\b(?::\d+)?"""),
    Regex("""(?:[\w.-]*/)?\[?[0-9a-fA-F]{0,4}(?::[0-9a-fA-F]{0,4}){4,}]?(?::\d+)?"""),
    Regex("""(?<![\w.])(?!(?:java|javax|kotlin|kotlinx|android|androidx|studio|com|org|io)\.)(?:[a-z0-9-]+\.)+[a-z]{2,}\b(?::\d+)?"""),
)

object CrashReportPrivacy {
    fun withoutAddresses(text: String): String = ADDRESSES.fold(text) { cleaned, address -> cleaned.replace(address, REMOVED) }
}
