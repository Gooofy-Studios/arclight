import Shared
import SwiftUI

private typealias PlaylistStore = ViewModelStore<PlaylistViewModel, PlaylistState>

struct PlaylistView: View {
    let sourceId: String
    let itemId: String
    let title: String

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playlistViewModel(sourceId: sourceId, itemId: itemId), state: \.state) }) { store in
            PlaylistContent(store: store, title: title)
        }
        .denScreen()
    }
}

private struct PlaylistContent: View {
    let store: PlaylistStore
    let title: String
    @State private var hasAppeared = false
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    private var ready: PlaylistStateReady? { store.state as? PlaylistStateReady }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.s) {
                LargeTitle(text: title, detail: ready?.summary)
                    .padding(.horizontal, Space.xl - Space.l)
                    .padding(.bottom, Space.xs)
                switch onEnum(of: store.state) {
                case .loading: EmptyView()
                case .failed(let failed): Text(failed.error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted)
                case .ready(let ready): PlaylistItems(state: ready)
                }
            }
            .frame(maxWidth: playlistMaxWidth)
            .padding(.horizontal, Space.l)
            .frame(maxWidth: .infinity)
        }
        .backBar { dismiss() }
        .onAppear {
            if hasAppeared { store.viewModel.onAction(action: PlaylistActionRefresh.shared) }
            hasAppeared = true
        }
    }
}

private let playlistMaxWidth: CGFloat = 640

private struct PlaylistItems: View {
    let state: PlaylistStateReady
    @Environment(\.navigate) private var navigate

    var body: some View {
        if let start = state.startItem, let label = state.playLabel {
            Button { navigate(Route(playing: start, start: state.start)) } label: {
                GoldPlayLabel(label: label, progress: Double(start.resumeFraction))
            }
            .buttonStyle(PressGlitchStyle())
            .padding(.bottom, Space.m)
        }
        ForEach(Array(state.items.enumerated()), id: \.offset) { index, item in
            NavigationLink(value: Route(playing: item, start: state.start)) {
                EpisodeRow(item: item, isCurrent: item == state.startItem, title: item.playlistTitle(index: Int32(index)), detail: item.playlistDetail)
            }
            .buttonStyle(.plain)
        }
    }
}
