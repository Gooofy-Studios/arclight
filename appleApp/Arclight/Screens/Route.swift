import Shared

enum Route: Hashable {
    case browse(target: BrowseTarget, title: String)
    case detail(sourceId: String, itemId: String)
    case playlist(sourceId: String, itemId: String, title: String)
    case player(sourceId: String, itemId: String, start: PlaybackStart)
    case appearance
    case homeLayout
    case addHomeRow
    case account
    case audioLanguage
    case profile(ProfileRoute)

    var isPlayer: Bool {
        if case .player = self { true } else { false }
    }

    init(opening item: MediaItem) {
        switch item.type {
        case .movie, .episode, .series, .video: self = .detail(sourceId: item.sourceIdValue, itemId: item.idValue)
        case .playlist: self = .playlist(sourceId: item.sourceIdValue, itemId: item.idValue, title: item.title)
        default: self = .browse(target: item.folderTarget, title: item.title)
        }
    }

    init(library: LibraryGroup) {
        self = .browse(target: library.browseTarget, title: library.name)
    }

    init(playing item: MediaItem, start: PlaybackStart = PlaybackStart(selection: nil, fromBeginning: false, isExtra: false, playlistId: nil, positionSeconds: nil, isCast: false, savesHistory: true)) {
        self = .player(sourceId: item.sourceIdValue, itemId: item.idValue, start: start)
    }
}
