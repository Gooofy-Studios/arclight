import Shared

enum Route: Hashable, Identifiable {
    case browse(target: BrowseTarget, title: String)
    case detail(sourceId: String, itemId: String)
    case playlist(sourceId: String, itemId: String, title: String)
    case collection(sourceId: String, itemId: String)
    case titleList(listId: String, title: String)
    case person(sourceId: String, personId: String)
    case favorites
    case player(sourceId: String, itemId: String, start: PlaybackStart)
    case servers
    case server(sourceId: String)
    case playbackSettings
    case subtitleSettings
    case appearance
    case motionSettings
    case trakt
    case about
    case whatsNew
    case controls
    case playbackTest
    case licenses
    case license(name: String)
    case homeLayout
    case addHomeRow
    case account
    case audioLanguage
    case subtitleLanguage
    case playerSettings
    case profile(ProfileRoute)

    var id: Self { self }

    var isPlayer: Bool {
        if case .player = self { true } else { false }
    }

    init(opening item: MediaItem) {
        switch item.type {
        case .movie, .episode, .series, .video: self = .detail(sourceId: item.sourceIdValue, itemId: item.idValue)
        case .playlist: self = .playlist(sourceId: item.sourceIdValue, itemId: item.idValue, title: item.title)
        case .collection: self = .collection(sourceId: item.sourceIdValue, itemId: item.idValue)
        default: self = .browse(target: item.folderTarget, title: item.title)
        }
    }

    init(seeAll: HomeSeeAll) {
        switch onEnum(of: seeAll) {
        case .browse(let browse): self = .browse(target: browse.target, title: browse.title)
        case .listed(let listed): self = .titleList(listId: listed.row.listId, title: listed.row.name)
        case .folder(let folder):
            let row = folder.row
            self = row.isPlaylist ? .playlist(sourceId: row.sourceId, itemId: row.itemId, title: row.name) : .collection(sourceId: row.sourceId, itemId: row.itemId)
        }
    }

    init(playing item: MediaItem, start: PlaybackStart = PlaybackStart(selection: nil, fromBeginning: false, isExtra: false, playlistId: nil, positionSeconds: nil, isCast: false, savesHistory: true, keepsCopy: false)) {
        self = .player(sourceId: item.sourceIdValue, itemId: item.idValue, start: start)
    }
}
