package studio.gooofy.arclight.sources.jellyfin

import studio.gooofy.arclight.sources.embycommon.ServerRoutes

internal object JellyfinRoutes : ServerRoutes {
    override fun views(userId: String) = "UserViews?userId=$userId"
    override fun items(userId: String) = "Items?userId=$userId"
    override fun item(userId: String, itemId: String) = "Items/$itemId?userId=$userId"
    override fun localTrailers(userId: String, itemId: String) = "Items/$itemId/LocalTrailers?userId=$userId"
    override fun specialFeatures(userId: String, itemId: String) = "Items/$itemId/SpecialFeatures?userId=$userId"
    override fun resume(userId: String) = "UserItems/Resume?userId=$userId"
    override fun latest(userId: String) = "Items/Latest?userId=$userId"
    override fun played(userId: String, itemId: String) = "UserPlayedItems/$itemId?userId=$userId"
    override fun favorite(userId: String, itemId: String) = "UserFavoriteItems/$itemId?userId=$userId"
}
