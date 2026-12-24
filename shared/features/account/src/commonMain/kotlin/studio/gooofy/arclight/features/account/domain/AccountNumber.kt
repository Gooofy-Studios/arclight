package studio.gooofy.arclight.features.account.domain

@ConsistentCopyVisibility
data class AccountNumber private constructor(val code: String) {
    val formatted: String get() = grouped(code)

    companion object {
        const val LENGTH = 16
        const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        const val GROUP = 4
        private val lookalikes = mapOf('I' to '1', 'L' to '1', 'O' to '0')

        fun parse(text: String): AccountNumber? {
            val code = normalized(text)
            return code.takeIf { it.length == LENGTH && it.all(ALPHABET::contains) }?.let(::AccountNumber)
        }

        fun typed(text: String): String = normalized(text).filter(ALPHABET::contains).take(LENGTH)

        fun grouped(code: String): String = code.chunked(GROUP).joinToString(" ")

        private fun normalized(text: String): String =
            text.filterNot { it.isWhitespace() || it == '-' }.uppercase().map { lookalikes[it] ?: it }.joinToString("")

        fun random(index: () -> Int): AccountNumber = AccountNumber(List(LENGTH) { ALPHABET[index()] }.joinToString(""))
    }
}
