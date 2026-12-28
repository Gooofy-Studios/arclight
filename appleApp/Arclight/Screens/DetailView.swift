import Shared
import SwiftUI

typealias DetailStore = ViewModelStore<DetailViewModel, DetailState>

struct DetailView: View {
    let sourceId: String
    let itemId: String
    let showsMediaBadges: Bool

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.detailViewModel(sourceId: sourceId, itemId: itemId, capabilities: .current), state: \.state) }) { store in
            DetailContent(store: store, showsMediaBadges: showsMediaBadges)
        }
        .denScreen()
    }
}

enum DetailSheet: String, Identifiable {
    case version, audio, subtitles, more, mediaInfo

    var id: String { rawValue }
}

private struct DetailContent: View {
    let store: DetailStore
    let showsMediaBadges: Bool
    @State private var hasAppeared = false
    @State private var sheet: DetailSheet?
    @State private var afterSheet: (() -> Void)?
    @Environment(\.dismiss) private var dismiss
    @Environment(\.blursEpisodeBackdrops) private var blursEpisodes
    @Environment(\.episodesUseShowArt) private var episodesUseShowArt
    @Environment(\.theme) private var theme
    @Environment(\.windowLayout) private var layout

    private var state: DetailState { store.state }

    var body: some View {
        Group {
            if layout.isTablet {
                TabletDetail(store: store, showsMediaBadges: showsMediaBadges, sheet: $sheet)
            } else {
                phoneDetail
            }
        }
        .bottomSheet(item: sheet.flatMap { $0 == .mediaInfo ? nil : $0 }, onDismiss: { sheet = nil }, didDismiss: runAfterSheet) { sheet in
            sheetContent(sheet)
        }
        .sheet(item: Binding(get: { sheet == .mediaInfo ? sheet : nil }, set: { sheet = $0 })) { sheet in
            sheetContent(sheet)
        }
        .onAppear {
            if hasAppeared { store.viewModel.onAction(action: DetailActionRefresh.shared) }
            hasAppeared = true
        }
    }

    private var phoneDetail: some View {
        DetailHeroScroll(title: state.item?.title ?? "", imageUrl: state.item?.detailPortraitUrl(episodesUseShowArt: episodesUseShowArt), largeImageUrl: state.item?.detailLargePortraitUrl(episodesUseShowArt: episodesUseShowArt), showsWholeImage: state.item?.type == .episode && blursEpisodes) {
            if let item = state.item {
                VStack(alignment: .leading, spacing: Space.xl) {
                    DetailHeader(item: item, state: state)
                    PlayActions(store: store, sheet: $sheet)
                    if let overview = item.overview, !overview.isEmpty {
                        Overview(text: overview)
                    }
                    if let tracks = state.tracks {
                        TrackRows(store: store, tracks: tracks, sheet: $sheet)
                    }
                    if item.type == .series {
                        SeasonEpisodes(store: store)
                    }
                    if !state.seasonExtras.isEmpty {
                        ExtrasRow(title: state.seasonExtrasTitle, extras: state.seasonExtras, start: state.extraStart)
                    }
                    if !item.details.cast.isEmpty {
                        CastRow(sourceId: item.sourceIdValue, cast: item.details.cast)
                    }
                    if !state.extrasRow.isEmpty {
                        ExtrasRow(extras: state.extrasRow, start: state.extraStart)
                    }
                    if !state.similar.isEmpty {
                        VStack(alignment: .leading, spacing: Space.s) {
                            SectionHeader(text: "More like this")
                            PosterStrip(items: state.similar, inset: 0, showsMediaBadges: showsMediaBadges).scrollClipDisabled()
                        }
                    }
                }
                .frame(maxWidth: detailMaxWidth)
                .padding(.horizontal, Space.l)
                .padding(.bottom, Space.xxl)
                .frame(maxWidth: .infinity)
            } else if let error = state.error {
                ErrorCard(message: error.userMessage)
            }
        } buttons: {
            CircleButton(icon: .back, label: "Back") { dismiss() }
            Spacer()
            if let item = state.item, item.canBeFavorite { FavoriteButton(item: item) }
        }
    }

    @ViewBuilder
    private func sheetContent(_ sheet: DetailSheet) -> some View {
        switch sheet {
        case .version:
            if let tracks = state.tracks {
                VersionSheet(tracks: tracks, note: state.versionNote, remembersLabel: state.remembersVersionLabel) { action in
                    store.viewModel.onAction(action: action)
                    if action is DetailActionSelectVersion { self.sheet = nil }
                }
            }
        case .audio, .subtitles:
            if let tracks = state.tracks {
                TrackSheet(kind: sheet, tracks: tracks, state: state) { action in
                    store.viewModel.onAction(action: action)
                    self.sheet = nil
                }
            }
        case .more:
            MoreSheet(state: state) { action in
                afterSheet = action
                self.sheet = nil
            }
        case .mediaInfo:
            if let item = state.versionOwner {
                MediaInfoSheet(sourceId: item.sourceIdValue, itemId: item.idValue, versionId: state.tracks?.selection.versionIdValue) {
                    self.sheet = nil
                }
            }
        }
    }

    private func runAfterSheet() {
        afterSheet?()
        afterSheet = nil
    }
}

private let detailMaxWidth: CGFloat = 640
private let actionMaxWidth: CGFloat = 88

struct FavoriteButton: View {
    let item: MediaItem
    var size: CGFloat = Control.iconButton
    @State private var pending: Bool?
    @State private var flash = 0.0
    @Environment(\.sendItemMenu) private var send
    @Environment(\.theme) private var theme
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    private var isFavorite: Bool { pending ?? item.userData.isFavorite }

    var body: some View {
        Button {
            send.select(isFavorite ? .removeFromFavorites : .addToFavorites, for: item)
            if !isFavorite, !reducesMotion { flashOnce() }
            pending = !isFavorite
        } label: {
            FavoriteHeart(isOn: isFavorite, flash: flash, size: size * 0.42)
                .frame(width: size, height: size)
                .background(theme.colors.glass, in: Circle())
                .overlay(Circle().stroke(theme.colors.line))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(isFavorite ? "Remove from favorites" : "Add to favorites")
        .sensoryFeedback(.impact, trigger: isFavorite)
        .onChange(of: item.userData.isFavorite) { pending = nil }
    }

    private func flashOnce() {
        flash = 1
        withAnimation(.easeOut(duration: 0.5)) { flash = 0 }
    }
}

private struct DetailHeader: View {
    let item: MediaItem
    let state: DetailState
    @Environment(\.theme) private var theme

    private var isWide: Bool { item.type == .series || item.type == .episode }
    private var isLeading: Bool { item.type == .episode }

    var body: some View {
        VStack(alignment: isLeading ? .leading : .center, spacing: Space.s) {
            if let heading = item.episodeHeading {
                Text(heading).textStyle(.bodyStrong).foregroundStyle(theme.colors.accent)
            }
            title
            Facts(item: item, state: state, alignment: isLeading ? .leading : .center)
            if !state.badges.isEmpty { Pills(labels: state.badges) }
        }
        .frame(maxWidth: .infinity, alignment: isLeading ? .leading : .center)
    }

    @ViewBuilder
    private var title: some View {
        if item.type != .episode, let logo = item.logoUrl {
            LogoImage(url: logo, title: item.title, maxHeight: isWide ? 80 : 96).padding(.vertical, Space.xs)
        } else {
            Text(item.title)
                .textStyle(.largeTitle)
                .multilineTextAlignment(isLeading ? .leading : .center)
        }
    }
}

struct Facts: View {
    let item: MediaItem
    let state: DetailState
    var alignment = HorizontalAlignment.center
    @Environment(\.theme) private var theme

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 14) {
                facts
                ratings
            }
            VStack(alignment: alignment, spacing: Space.xs) {
                HStack(spacing: 14) { facts }
                HStack(spacing: 14) { ratings }
            }
        }
        .textStyle(.body)
        .foregroundStyle(theme.colors.muted)
        .lineLimit(1)
        .minimumScaleFactor(0.8)
    }

    private var facts: some View {
        ForEach(item.detailFacts, id: \.self) { Text($0) }
    }

    @ViewBuilder
    private var ratings: some View {
        if let score = state.imdbRatingLabel {
            Rating(name: "IMDb", score: score, spacing: 6) { ImdbMark() }
        }
        if let score = state.serverRatingLabel {
            ServerRating(score: score)
        }
        if let score = state.criticScoreLabel {
            Rating(name: "Rotten Tomatoes", score: score) { TomatoMark(isFresh: state.isCriticFresh) }
        }
        if let score = state.audienceScoreLabel {
            Rating(name: "Rotten Tomatoes audience", score: score) { PopcornMark(isFresh: state.isAudienceFresh) }
        }
    }
}

struct PlayActions: View {
    let store: DetailStore
    @Binding var sheet: DetailSheet?
    var isInline = false
    @Environment(\.sendItemMenu) private var send
    @Environment(\.openURL) private var openURL
    @Environment(\.navigate) private var navigate
    @State private var trailerVideo: TrailerVideo?

    private var state: DetailState { store.state }

    var body: some View {
        if isInline {
            HStack(spacing: Space.s) {
                playButton.fixedSize()
                actions.environment(\.showsActionTitles, false)
            }
        } else {
            VStack(spacing: Space.l) {
                playButton
                HStack(alignment: .top, spacing: 0) { actions }
                    .frame(maxWidth: .infinity)
            }
        }
    }

    @ViewBuilder
    private var playButton: some View {
        if let target = state.playTarget, let label = state.playLabel {
            Button { navigate(Route(playing: target, start: state.start(fromBeginning: false))) } label: {
                GoldPlayLabel(label: label, progress: Double(target.resumeFraction))
            }
            .buttonStyle(.plain)
        }
    }

    @ViewBuilder
    private var actions: some View {
                if state.canRestart, let target = state.playTarget {
                    NavigationLink(value: Route(playing: target, start: state.start(fromBeginning: true))) {
                        ActionLabel(icon: .restart, title: "Restart")
                    }
                    .buttonStyle(.plain)
                }
                trailer
                if let item = state.item {
                    Button { send.select(isWatched ? .markUnwatched : .markWatched, for: item) } label: {
                        ActionLabel(icon: .checkCircle, title: isWatched ? "Watched" : "Mark watched", isOn: isWatched, isRing: true)
                    }
                    .buttonStyle(.plain)
                }
                if state.item?.isPlayable == true {
                    Button { sheet = .mediaInfo } label: { ActionLabel(icon: .info, title: "Media info") }
                        .buttonStyle(.plain)
                }
                if isInline, let item = state.item, item.canBeFavorite {
                    FavoriteButton(item: item, size: inlineActionSize)
                }
                if !state.moreEntries.isEmpty {
                    Button { sheet = .more } label: { ActionLabel(icon: .more, title: "More") }
                        .buttonStyle(.plain)
                }
    }

    @ViewBuilder
    private var trailer: some View {
        if let trailer = state.trailer {
            NavigationLink(value: Route(playing: trailer, start: state.extraStart)) {
                ActionLabel(icon: .film, title: "Trailer")
            }
            .buttonStyle(.plain)
        } else if let link = state.remoteTrailerUrl.flatMap(URL.init(string:)) {
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.playsTrailersInApp) }) { settings in
                Button { openRemoteTrailer(link, inApp: settings.state.boolValue) } label: { ActionLabel(icon: .film, title: "Trailer") }
                    .buttonStyle(.plain)
            }
            .fullScreenCover(item: $trailerVideo) { TrailerView(video: $0) }
        }
    }

    private func openRemoteTrailer(_ link: URL, inApp: Bool) {
        if inApp, let videoId = state.remoteTrailerVideoId {
            trailerVideo = TrailerVideo(id: videoId)
        } else {
            openURL(link)
        }
    }

    private var isWatched: Bool { state.item?.isWatched ?? false }
}

struct ActionLabel: View {
    let icon: ArclightIcon
    let title: String
    var isOn = false
    var isRing = false
    @Environment(\.theme) private var theme
    @Environment(\.showsActionTitles) private var showsTitle

    var body: some View {
        if showsTitle {
            VStack(spacing: 7) {
                circle(size: 52)
                Text(title)
                    .textStyle(.secondary)
                    .foregroundStyle(theme.colors.muted)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: actionMaxWidth)
        } else {
            circle(size: inlineActionSize).accessibilityLabel(title)
        }
    }

    @ViewBuilder
    private func circle(size: CGFloat) -> some View {
        if isRing {
            RingPlay(size: size, progress: isOn ? 1 : 0, mark: isOn ? .check : .faintCheck)
        } else {
            plainCircle(size: size)
        }
    }

    private func plainCircle(size: CGFloat) -> some View {
        IconImage(icon, size: 22)
            .foregroundStyle(isOn ? theme.colors.onAccent : theme.colors.text)
            .frame(width: size, height: size)
            .background(isOn ? theme.colors.accent : theme.colors.glass, in: Circle())
            .overlay(Circle().stroke(theme.colors.line))
    }
}

let inlineActionSize: CGFloat = 50

extension EnvironmentValues {
    @Entry var showsActionTitles = true
}

struct TrackRows: View {
    let store: DetailStore
    let tracks: TrackChoices
    @Binding var sheet: DetailSheet?

    var body: some View {
        ListCard {
            if tracks.versions.count > 1 {
                TrackRow(title: "Version", value: tracks.selectedVersion?.label ?? "") { sheet = .version }
                ListDivider()
            }
            TrackRow(title: "Audio", value: store.state.audioLabel) { sheet = .audio }
            ListDivider()
            TrackRow(title: "Subtitles", value: store.state.subtitleLabel) { sheet = .subtitles }
        }
    }
}

private struct TrackRow: View {
    let title: String
    let value: String
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: Space.s) {
                Text(title).textStyle(.body).foregroundStyle(theme.colors.muted).frame(width: 80, alignment: .leading)
                Text(value).textStyle(.bodyStrong).foregroundStyle(theme.colors.text).lineLimit(2).multilineTextAlignment(.leading)
                Spacer(minLength: Space.xs)
                IconImage(.chev, size: 18).foregroundStyle(theme.colors.muted)
            }
            .padding(.horizontal, Space.l)
            .padding(.vertical, 14)
            .contentShape(.rect)
        }
        .buttonStyle(.plain)
    }
}

private struct VersionSheet: View {
    let tracks: TrackChoices
    let note: String
    let remembersLabel: String
    let send: (DetailAction) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.l) {
            VStack(alignment: .leading, spacing: Space.s) {
                Text("Choose a version").textStyle(.title)
                Text(note)
                    .textStyle(.body)
                    .foregroundStyle(theme.colors.muted)
            }
            VStack(spacing: 0) {
                ForEach(Array(tracks.versions.enumerated()), id: \.offset) { _, option in
                    PanelOptionRow(
                        title: option.label,
                        subtitle: option.detail.isEmpty ? nil : option.detail,
                        tag: option.isBest ? "Best here" : nil,
                        isSelected: option == tracks.selectedVersion,
                        inset: 0
                    ) { send(DetailActionSelectVersion(version: option)) }
                }
            }
            ListCard {
                ToggleRow(title: remembersLabel, icon: .checkCircle, isOn: Binding(
                    get: { tracks.isRemembered },
                    set: { send(DetailActionSetRemembersVersion(remembers: $0)) }
                ))
            }
        }
        .fittedSheet()
    }
}

private struct TrackSheet: View {
    let kind: DetailSheet
    let tracks: TrackChoices
    let state: DetailState
    let send: (DetailAction) -> Void

    var body: some View {
        switch kind {
        case .audio:
            PickerSheet(
                title: "Audio",
                options: tracks.audioTracks.map {
                    PickerOption(title: $0.label, subtitle: $0.isPlayable ? nil : "Can't play on this device", isSelected: $0.streamIndex == selectedAudio, isEnabled: $0.isPlayable)
                }
            ) { send(DetailActionSelectAudio(streamIndex: tracks.audioTracks[$0].streamIndex)) }
        default:
            PickerSheet(
                title: "Subtitles",
                options: [PickerOption(title: "Off", isSelected: tracks.selection.subtitleStreamIndex == nil)]
                    + tracks.subtitles.map { PickerOption(title: $0.label, isSelected: $0.streamIndex == selectedSubtitle) }
            ) { index in
                send(DetailActionSelectSubtitle(streamIndex: index == 0 ? nil : KotlinInt(value: tracks.subtitles[index - 1].streamIndex)))
            }
        }
    }

    private var selectedAudio: Int32 { tracks.selection.audioStreamIndex?.int32Value ?? -1 }
    private var selectedSubtitle: Int32 { tracks.selection.subtitleStreamIndex?.int32Value ?? -1 }
}

private struct MoreSheet: View {
    let state: DetailState
    let onChoose: (@escaping () -> Void) -> Void
    @Environment(\.sendItemMenu) private var send
    @Environment(\.navigate) private var navigate

    var body: some View {
        PickerSheet(title: state.item?.title ?? "", options: state.moreEntries.map(option)) { index in
            let entry = state.moreEntries[index]
            onChoose { perform(entry) }
        }
    }

    private func option(_ entry: DetailMoreEntry) -> PickerOption {
        switch onEnum(of: entry) {
        case .addToCollection: PickerOption(title: entry.label, icon: .plus, isSelected: false)
        case .changeArtwork: PickerOption(title: entry.label, icon: .pencil, isSelected: false)
        case .open: PickerOption(title: entry.label, icon: .lib, isSelected: false)
        }
    }

    private func perform(_ entry: DetailMoreEntry) {
        switch onEnum(of: entry) {
        case .addToCollection:
            if let item = state.item { send.select(.addToCollection, for: item) }
        case .changeArtwork:
            if let item = state.item { send.select(.changeArtwork, for: item) }
        case .open(let open):
            navigate(Route(opening: open.item))
        }
    }
}

struct SeasonEpisodes: View {
    let store: DetailStore
    @State private var direction: Edge = .trailing

    private var state: DetailState { store.state }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            if state.seasons.count > 1 {
                ScrollView(.horizontal, showsIndicators: false) {
                    FilterChips(options: state.seasons.map { (value: $0.idValue, label: $0.title) }, selection: seasonBinding)
                }
                .scrollClipDisabled()
            }
            if let error = state.episodesError {
                ErrorCard(message: error.userMessage) { store.viewModel.onAction(action: DetailActionRefresh.shared) }
            }
            VStack(spacing: Space.s) {
                ForEach(state.episodes, id: \.listId) { episode in
                    ItemButton(item: episode, route: Route(opening: episode)) {
                        EpisodeRow(item: episode, isCurrent: episode.idValue == state.playTarget?.idValue)
                    }
                }
            }
            .id(state.seasonIdValue)
            .transition(.push(from: direction))
        }
        .animation(.snappy, value: state.seasonIdValue)
    }

    private var seasonBinding: Binding<String> {
        Binding(
            get: { state.seasonIdValue ?? "" },
            set: { id in
                guard let season = state.seasons.first(where: { $0.idValue == id }) else { return }
                direction = index(of: id) > index(of: state.seasonIdValue) ? .trailing : .leading
                store.viewModel.onAction(action: DetailActionSelectSeason(seasonId: season.id))
            }
        )
    }

    private func index(of id: String?) -> Int {
        state.seasons.firstIndex { $0.idValue == id } ?? 0
    }
}

struct CastRow: View {
    let sourceId: String
    let cast: [Person]
    @Environment(\.theme) private var theme

    private var showsRoles: Bool { cast.contains { $0.role != nil } }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: "Cast")
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: Space.m) {
                    ForEach(Array(cast.enumerated()), id: \.offset) { _, person in
                        NavigationLink(value: Route.person(sourceId: sourceId, personId: person.idValue)) {
                            CastMember(person: person, showsRole: showsRoles)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .scrollClipDisabled()
        }
    }
}

struct CastMember: View {
    let person: Person
    let showsRole: Bool
    @Environment(\.theme) private var theme

    private var caption: Text {
        guard let role = person.role else { return Text(person.name) }
        return Text("\(Text(person.name))\n\(Text(role).foregroundStyle(theme.colors.muted))")
    }

    var body: some View {
        VStack(spacing: 6) {
            Artwork(imageUrl: person.imageUrl, aspectRatio: 1, radius: 36).frame(width: 72, height: 72)
            caption.textStyle(.caption).lineLimit(showsRole ? 4 : 2, reservesSpace: true).fixedSize(horizontal: false, vertical: true)
        }
        .multilineTextAlignment(.center)
        .frame(width: 80)
    }
}

struct ExtrasRow: View {
    var title = "Extras"
    let extras: [MediaItem]
    let start: PlaybackStart
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: title)
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: Space.m) {
                    ForEach(extras, id: \.idValue) { extra in
                        NavigationLink(value: Route(playing: extra, start: start)) {
                            VStack(alignment: .leading, spacing: 6) {
                                Artwork(imageUrl: extra.thumbUrl ?? extra.posterUrl, aspectRatio: wideRatio, radius: 15)
                                Text(extra.title).textStyle(.bodyStrong).lineLimit(1)
                                if let label = extra.extraLabel {
                                    Text(label).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                                }
                            }
                            .frame(width: 220)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
            .scrollClipDisabled()
        }
    }
}
