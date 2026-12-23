package studio.gooofy.arclight.core.model

val MediaItem.allCopies: List<MediaItem> get() = listOf(copy(copies = emptyList())) + copies

fun MediaItem.withCopies(others: List<MediaItem>): MediaItem {
    val copies = others.flatMap { it.allCopies }.filter { it.sourceId != sourceId || it.id != id }
    if (copies.isEmpty()) return copy(copies = emptyList())
    return copy(
        copies = copies,
        userData = combinedUserData(listOf(userData) + copies.map { it.userData }),
        canBeFavorite = canBeFavorite || copies.any { it.canBeFavorite },
    )
}

private fun combinedUserData(all: List<UserData>): UserData {
    val played = all.any { it.played }
    return UserData(
        played = played,
        positionSeconds = all.filter { it.played == played }.maxOf { it.positionSeconds },
        lastPlayedAt = all.mapNotNull { it.lastPlayedAt }.maxOrNull(),
        isFavorite = all.any { it.isFavorite },
    )
}
