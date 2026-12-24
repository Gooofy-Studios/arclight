package studio.gooofy.arclight.features.account.domain

@ConsistentCopyVisibility
data class AccountNumber private constructor(val code: String) {
    val formatted: String get() = code.chunked(GROUP).joinToString(" ")

    companion object {
        const val LENGTH = 16
        const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        private const val GROUP = 4
        private val lookalikes = mapOf('I' to '1', 'L' to '1', 'O' to '0')

        fun parse(text: String): AccountNumber? {
            val code = text.filterNot { it.isWhitespace() || it == '-' }.uppercase().map { lookalikes[it] ?: it }.joinToString("")
            return code.takeIf { it.length == LENGTH && it.all(ALPHABET::contains) }?.let(::AccountNumber)
        }

        fun random(index: () -> Int): AccountNumber = AccountNumber(List(LENGTH) { ALPHABET[index()] }.joinToString(""))
    }
}
