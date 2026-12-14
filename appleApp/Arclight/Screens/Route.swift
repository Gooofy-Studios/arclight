import Shared

enum Route: Hashable {
    case browse(sourceId: String, parentId: String, title: String)
    case player(sourceId: String, itemId: String)
    case appearance

    init(opening item: MediaItem) {
        self = item.isPlayable
            ? .player(sourceId: item.sourceIdValue, itemId: item.idValue)
            : .browse(sourceId: item.sourceIdValue, parentId: item.idValue, title: item.title)
    }
}
