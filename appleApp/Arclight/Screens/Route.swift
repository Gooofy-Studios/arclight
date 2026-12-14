import Shared

enum Route: Hashable {
    case browse(sourceId: String, parentId: String, title: String)
    case detail(sourceId: String, itemId: String)
    case player(sourceId: String, itemId: String, start: PlaybackStart)
    case appearance
    case audioLanguage

    init(opening item: MediaItem) {
        switch item.type {
        case .movie, .episode, .series, .video: self = .detail(sourceId: item.sourceIdValue, itemId: item.idValue)
        default: self = .browse(sourceId: item.sourceIdValue, parentId: item.idValue, title: item.title)
        }
    }

    init(playing item: MediaItem, start: PlaybackStart = PlaybackStart(selection: nil, fromBeginning: false)) {
        self = .player(sourceId: item.sourceIdValue, itemId: item.idValue, start: start)
    }
}
