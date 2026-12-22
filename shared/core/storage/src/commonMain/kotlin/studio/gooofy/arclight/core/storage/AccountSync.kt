package studio.gooofy.arclight.core.storage

fun interface AccountSync {
    suspend fun sync()

    companion object {
        val None = AccountSync {}
    }
}
