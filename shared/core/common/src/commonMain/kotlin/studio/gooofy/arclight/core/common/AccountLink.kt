package studio.gooofy.arclight.core.common

fun interface AccountLink {
    fun accountChanged(userId: String?)

    companion object {
        val None = AccountLink {}
    }
}
