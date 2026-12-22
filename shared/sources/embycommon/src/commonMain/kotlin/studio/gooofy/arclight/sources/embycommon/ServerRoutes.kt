package studio.gooofy.arclight.sources.embycommon

interface ServerRoutes {
    fun views(userId: String): String
    fun items(userId: String): String
    fun item(userId: String, itemId: String): String
    fun localTrailers(userId: String, itemId: String): String
    fun specialFeatures(userId: String, itemId: String): String
    fun resume(userId: String): String
    fun latest(userId: String): String
    fun played(userId: String, itemId: String): String
    fun favorite(userId: String, itemId: String): String
}
