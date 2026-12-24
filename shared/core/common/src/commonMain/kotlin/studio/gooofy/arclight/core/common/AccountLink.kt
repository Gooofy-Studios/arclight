package studio.gooofy.arclight.core.common

fun interface AccountLink {
    val customerId: String? get() = null

    fun accountChanged(userId: String?)

    companion object {
        val None = AccountLink {}
    }
}
