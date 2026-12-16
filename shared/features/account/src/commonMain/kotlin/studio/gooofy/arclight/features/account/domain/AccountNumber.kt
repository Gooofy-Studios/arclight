package studio.gooofy.arclight.features.account.domain

@ConsistentCopyVisibility
data class AccountNumber private constructor(val digits: String) {
    val formatted: String get() = digits.chunked(GROUP).joinToString(" ")

    companion object {
        const val LENGTH = 16
        private const val GROUP = 4

        fun parse(text: String): AccountNumber? {
            val digits = text.filterNot { it.isWhitespace() || it == '-' }
            return digits.takeIf { it.length == LENGTH && it.all(Char::isDigit) }?.let(::AccountNumber)
        }

        fun random(digit: () -> Int): AccountNumber = AccountNumber(List(LENGTH) { digit() }.joinToString(""))
    }
}
