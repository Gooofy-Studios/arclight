import Shared
import SwiftUI

private typealias MediaInfoStore = ViewModelStore<MediaInfoViewModel, MediaInfoState>

struct MediaInfoSheet: View {
    let sourceId: String
    let itemId: String
    let versionId: String?
    let onClose: () -> Void

    var body: some View {
        WithViewModel(make: {
            ViewModelStore(
                ArclightShared.shared.mediaInfoViewModel(sourceId: sourceId, itemId: itemId, versionId: versionId, capabilities: .current),
                state: \.state
            )
        }) { store in
            ScrollView {
                VStack(alignment: .leading, spacing: Space.xl) {
                    CircleButton(icon: .x, label: "Close", action: onClose)
                    Text("Media info").textStyle(.largeTitle)
                    switch onEnum(of: store.state) {
                    case .loading: ProgressView().frame(maxWidth: .infinity)
                    case .failed(let failed): Text(failed.error.userMessage).textStyle(.body)
                    case .ready(let ready): MediaInfoContent(store: store, info: ready.info)
                    }
                }
                .padding(Space.l)
            }
        }
        .denScreen()
    }
}

private struct MediaInfoContent: View {
    private static var choiceWidth: CGFloat { 260 }

    let store: MediaInfoStore
    let info: MediaInfo
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            FieldLabel(text: "On this device")
            ListCard {
                VStack(alignment: .leading, spacing: Space.xs) {
                    Text(info.headline).textStyle(.bodyStrong)
                    ForEach(info.reasons, id: \.self) { reason in
                        Text(reason).textStyle(.secondary).foregroundStyle(theme.colors.muted)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(.horizontal, Space.l)
                .padding(.vertical, 14)
                if let choice = info.dolbyVisionChoice {
                    ListDivider()
                    ListRow(title: "Play as", showsChevron: false, leading: { EmptyView() }) {
                        SegmentedControl(
                            options: store.viewModel.dolbyVisionChoices.map { (value: $0, label: $0.label) },
                            selection: Binding(get: { choice }, set: { store.viewModel.onAction(action: MediaInfoActionSelectDolbyVision(choice: $0)) })
                        )
                        .frame(width: Self.choiceWidth)
                    }
                }
            }
        }
        InfoCard(section: info.file)
        if !info.tabs.isEmpty {
            TrackTabs(tabs: info.tabs)
        }
    }
}

private struct TrackTabs: View {
    let tabs: [InfoTab]
    @State private var selection = 0

    private var tracks: [InfoSection] { tabs[min(selection, tabs.count - 1)].tracks }

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xl) {
            SegmentedControl(options: tabs.indices.map { (value: $0, label: tabs[$0].title) }, selection: $selection)
            VStack(alignment: .leading, spacing: Space.xl) {
                ForEach(Array(tracks.enumerated()), id: \.offset) { _, track in
                    InfoCard(section: track)
                }
            }
            .id(selection)
            .transition(.opacity)
        }
        .animation(.snappy, value: selection)
    }
}

private struct InfoCard: View {
    let section: InfoSection

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xs) {
            FieldLabel(text: section.title)
            ListCard {
                ForEach(Array(section.rows.enumerated()), id: \.offset) { index, row in
                    if index > 0 { ListDivider() }
                    ListRow(title: row.label, value: row.value, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
                }
            }
        }
    }
}
