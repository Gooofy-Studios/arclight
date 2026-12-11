import Shared

enum Route: Hashable {
    case browse(sourceId: String, parentId: String, title: String)
    case player(sourceId: String, itemId: String)

    init(opening item: MediaItem) {
        self = item.isPlayable
            ? .player(sourceId: item.sourceIdString, itemId: item.itemId)
            : .browse(sourceId: item.sourceIdString, parentId: item.itemId, title: item.title)
    }
}
