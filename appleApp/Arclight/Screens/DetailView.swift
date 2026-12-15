import Shared
import SwiftUI

private typealias DetailStore = ViewModelStore<DetailViewModel, DetailState>

struct DetailView: View {
    let sourceId: String
    let itemId: String

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.detailViewModel(sourceId: sourceId, itemId: itemId, capabilities: .current), state: \.state) }) { store in
            DetailContent(store: store)
        }
        .denScreen()
    }
}

private struct DetailContent: View {
    let store: DetailStore
    @State private var hasAppeared = false
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    private var state: DetailState { store.state }

    var body: some View {
        ScrollView {
            if let item = state.item {
                VStack(alignment: .leading, spacing: Space.xl) {
                    DetailHeader(item: item, badges: state.badges)
                    PlayActions(store: store)
                    if let collection = state.collections.first, let label = state.collectionLabel {
                        NavigationLink(value: Route(opening: collection)) {
                            ListCard { ListRow(label, icon: .lib) }
                        }
                        .buttonStyle(.plain)
                    }
                    if let overview = item.overview, !overview.isEmpty {
                        Text(overview).textStyle(.body).lineLimit(5)
                    }
                    if let tracks = state.tracks {
                        TrackRows(store: store, tracks: tracks)
                    }
                    if item.type == .series {
                        SeasonEpisodes(store: store)
                    }
                    if !state.seasonExtras.isEmpty {
                        ExtrasRow(title: state.seasonExtrasTitle, extras: state.seasonExtras, start: state.extraStart)
                    }
                    if !item.details.cast.isEmpty {
                        CastRow(cast: item.details.cast)
                    }
                    if !state.extrasRow.isEmpty {
                        ExtrasRow(extras: state.extrasRow, start: state.extraStart)
                    }
                }
                .frame(maxWidth: detailMaxWidth)
                .padding(.horizontal, Space.l)
                .padding(.top, 64)
                .padding(.bottom, Space.xxl)
                .frame(maxWidth: .infinity)
            } else if let error = state.error {
                Text(error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted).padding(.top, 120)
            }
        }
        .background(alignment: .top) { BlurredBackdrop(imageUrl: state.item?.backdropUrl ?? state.item?.thumbUrl) }
        .overlay(alignment: .topLeading) {
            CircleButton(icon: .back, label: "Back") { dismiss() }.padding(.horizontal, Space.l)
        }
        .onAppear {
            if hasAppeared { store.viewModel.onAction(action: DetailActionRefresh.shared) }
            hasAppeared = true
        }
    }
}

private let detailMaxWidth: CGFloat = 640

private struct DetailHeader: View {
    let item: MediaItem
    let badges: [String]
    @Environment(\.theme) private var theme

    private var isWide: Bool { item.type == .series || item.type == .episode }

    var body: some View {
        VStack(alignment: isWide ? .leading : .center, spacing: Space.s) {
            if isWide {
                Artwork(imageUrl: item.thumbUrl ?? item.backdropUrl, aspectRatio: 16 / 9, radius: Radius.xl)
                    .overlay(alignment: .bottomLeading) { if item.type == .series { artTitle } }
            } else {
                Artwork(imageUrl: item.posterUrl, radius: Radius.l).frame(width: 176)
            }
            if let heading = item.episodeHeading {
                Text(heading).textStyle(.bodyStrong).foregroundStyle(theme.colors.accent)
            }
            if item.type != .series {
                Text(item.title)
                    .textStyle(.largeTitle)
                    .multilineTextAlignment(isWide ? .leading : .center)
            }
            Facts(facts: item.detailFacts)
            if !badges.isEmpty { Pills(labels: badges) }
        }
        .frame(maxWidth: .infinity, alignment: isWide ? .leading : .center)
    }

    private var artTitle: some View {
        Text(item.title)
            .textStyle(.title)
            .foregroundStyle(.white)
            .shadow(color: .black.opacity(0.6), radius: 8)
            .padding(Space.l)
    }
}

private struct Facts: View {
    let facts: [String]
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 14) {
            ForEach(facts, id: \.self) { Text($0) }
        }
        .textStyle(.body)
        .foregroundStyle(theme.colors.muted)
        .lineLimit(1)
        .minimumScaleFactor(0.8)
    }
}

private struct Pills: View {
    let labels: [String]
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 6) {
            ForEach(Array(labels.enumerated()), id: \.offset) { index, label in
                Text(label)
                    .textStyle(.caption)
                    .foregroundStyle(index == 0 ? theme.colors.onAccent : theme.colors.accent)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(index == 0 ? theme.colors.accent : .clear, in: Capsule())
                    .overlay(Capsule().stroke(theme.colors.accent, lineWidth: 1.5))
            }
        }
    }
}

private struct PlayActions: View {
    let store: DetailStore
    @State private var showsMediaInfo = false
    @Environment(\.theme) private var theme

    private var state: DetailState { store.state }

    var body: some View {
        VStack(spacing: Space.l) {
            if let target = state.playTarget, let label = state.playLabel {
                NavigationLink(value: Route(playing: target, start: state.start(fromBeginning: false))) {
                    HStack(spacing: 10) {
                        IconImage(.play, size: 18)
                        Text(label.title)
                        if let detail = label.detail {
                            Text(detail).fontWeight(.regular).opacity(0.72)
                        }
                    }
                }
                .buttonStyle(ArclightButtonStyle())
            }
            HStack(spacing: Space.xxl) {
                if let trailer = state.trailer {
                    NavigationLink(value: Route(playing: trailer, start: state.extraStart)) {
                        ActionLabel(icon: .film, title: "Trailer")
                    }
                    .buttonStyle(.plain)
                }
                if state.canRestart, let target = state.playTarget {
                    NavigationLink(value: Route(playing: target, start: state.start(fromBeginning: true))) {
                        ActionLabel(icon: .restart, title: "Restart")
                    }
                    .buttonStyle(.plain)
                }
                Button { store.viewModel.onAction(action: DetailActionToggleWatched.shared) } label: {
                    ActionLabel(icon: isWatched ? .checkCircle : .check, title: isWatched ? "Watched" : "Mark watched", isOn: isWatched)
                }
                .buttonStyle(.plain)
                if state.item?.isPlayable == true {
                    Button { showsMediaInfo = true } label: { ActionLabel(icon: .info, title: "Media info") }
                        .buttonStyle(.plain)
                }
            }
        }
        .sheet(isPresented: $showsMediaInfo) {
            if let item = state.item {
                MediaInfoSheet(sourceId: item.sourceIdValue, itemId: item.idValue, versionId: state.tracks?.selection.versionIdValue) {
                    showsMediaInfo = false
                }
            }
        }
    }

    private var isWatched: Bool { state.item?.userData.played ?? false }
}

private struct ActionLabel: View {
    let icon: ArclightIcon
    let title: String
    var isOn = false
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: 7) {
            IconImage(icon, size: 22)
                .foregroundStyle(isOn ? theme.colors.onAccent : theme.colors.text)
                .frame(width: 52, height: 52)
                .background(isOn ? theme.colors.accent : theme.colors.surface, in: Circle())
                .overlay(Circle().stroke(theme.colors.line))
            Text(title).textStyle(.secondary).foregroundStyle(theme.colors.muted)
        }
        .frame(minWidth: 72)
    }
}

private struct TrackRows: View {
    let store: DetailStore
    let tracks: TrackChoices

    var body: some View {
        ListCard {
            if tracks.versions.count > 1 {
                TrackMenu(
                    title: "Version",
                    value: tracks.selectedVersion?.label ?? "",
                    options: tracks.versions.enumerated().map { MenuOption(value: $0.offset, label: $0.element.label) },
                    selection: tracks.versions.firstIndex { $0.idValue == tracks.selection.versionIdValue } ?? 0
                ) { index in
                    store.viewModel.onAction(action: DetailActionSelectVersion(versionId: tracks.versions[index].id))
                }
                ListDivider()
            }
            TrackMenu(
                title: "Audio",
                value: store.state.audioLabel,
                options: tracks.audioTracks.map { MenuOption(value: Int($0.streamIndex), label: $0.label, isEnabled: $0.isPlayable) },
                selection: tracks.selection.audioStreamIndex.map { Int($0.int32Value) } ?? -1
            ) { index in
                store.viewModel.onAction(action: DetailActionSelectAudio(streamIndex: Int32(index)))
            }
            ListDivider()
            TrackMenu(
                title: "Subtitles",
                value: store.state.subtitleLabel,
                options: [MenuOption(value: -1, label: "Off")] + tracks.subtitles.map { MenuOption(value: Int($0.streamIndex), label: $0.label) },
                selection: tracks.selection.subtitleStreamIndex.map { Int($0.int32Value) } ?? -1
            ) { index in
                store.viewModel.onAction(action: DetailActionSelectSubtitle(streamIndex: index < 0 ? nil : KotlinInt(value: Int32(index))))
            }
        }
    }
}

private struct TrackMenu<Value: Hashable>: View {
    let title: String
    let value: String
    let options: [MenuOption<Value>]
    let selection: Value
    let onSelect: (Value) -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Menu {
            Picker(title, selection: Binding(get: { selection }, set: onSelect)) {
                ForEach(options, id: \.value) { option in
                    Text(option.label).tag(option.value).selectionDisabled(!option.isEnabled)
                }
            }
        } label: {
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

private struct SeasonEpisodes: View {
    let store: DetailStore

    private var state: DetailState { store.state }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            if state.seasons.count > 1 {
                ScrollView(.horizontal, showsIndicators: false) {
                    FilterChips(options: state.seasons.map { (value: $0.idValue, label: $0.title) }, selection: seasonBinding)
                }
                .scrollClipDisabled()
            }
            ForEach(state.episodes, id: \.listId) { episode in
                NavigationLink(value: Route(opening: episode)) {
                    EpisodeRow(item: episode, isCurrent: episode.idValue == state.playTarget?.idValue)
                }
                .buttonStyle(.plain)
            }
        }
    }

    private var seasonBinding: Binding<String> {
        Binding(
            get: { state.seasonIdValue ?? "" },
            set: { id in
                if let season = state.seasons.first(where: { $0.idValue == id }) {
                    store.viewModel.onAction(action: DetailActionSelectSeason(seasonId: season.id))
                }
            }
        )
    }
}

private struct CastRow: View {
    let cast: [Person]
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.s) {
            SectionHeader(text: "Cast")
            ScrollView(.horizontal, showsIndicators: false) {
                LazyHStack(alignment: .top, spacing: Space.m) {
                    ForEach(Array(cast.enumerated()), id: \.offset) { _, person in
                        VStack(spacing: 6) {
                            Artwork(imageUrl: person.imageUrl, aspectRatio: 1, radius: 36).frame(width: 72)
                            Text(person.name).textStyle(.caption).lineLimit(2)
                            if let role = person.role {
                                Text(role).textStyle(.caption).foregroundStyle(theme.colors.muted).lineLimit(2)
                            }
                        }
                        .multilineTextAlignment(.center)
                        .frame(width: 80)
                    }
                }
            }
            .scrollClipDisabled()
        }
    }
}

private struct ExtrasRow: View {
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

private struct BlurredBackdrop: View {
    let imageUrl: String?
    @Environment(\.theme) private var theme

    var body: some View {
        AsyncImage(url: imageUrl.flatMap(URL.init(string:))) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            Color.clear
        }
        .frame(height: 470)
        .blur(radius: 28)
        .opacity(0.7)
        .overlay(LinearGradient(colors: [theme.colors.bg.opacity(0.2), theme.colors.bg], startPoint: .top, endPoint: .bottom))
        .clipped()
        .ignoresSafeArea()
    }
}
