import Shared
import SwiftUI

struct ControlsView: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.controls) }) { store in
            SettingsPage(title: AboutCopy.shared.CONTROLS) {
                GestureHints(store: store)
                HintGroup(header: AboutCopy.shared.CONTROLS_PLAYER_KEYS, hints: PlayerGuide.shared.keys) {
                    HintRow(title: $0.title, value: $0.control)
                }
                HintGroup(header: AboutCopy.shared.CONTROLS_APP_KEYS, hints: AppShortcut.allCases) {
                    HintRow(title: $0.title, value: $0.label(modifier: "⌘"))
                }
            }
        }
    }
}

private struct GestureHints: View {
    let store: ViewModelStore<PlaybackSettingsViewModel, PlayerControlSettings>

    var body: some View {
        HintGroup(
            header: AboutCopy.shared.CONTROLS_GESTURES,
            hints: PlayerGuide.shared.gestures(controls: store.state),
            footer: AboutCopy.shared.CONTROLS_GESTURES_NOTE
        ) {
            HintRow(title: $0.title, subtitle: $0.control)
        }
    }
}

private struct HintGroup<Hint, Row: View>: View {
    let header: String
    let hints: [Hint]
    var footer: String?
    @ViewBuilder let row: (Hint) -> Row

    var body: some View {
        SettingsGroup(header: header, footer: footer) {
            ForEach(Array(hints.enumerated()), id: \.offset) { index, hint in
                if index > 0 { ListDivider() }
                row(hint)
            }
        }
    }
}

private struct HintRow: View {
    let title: String
    var subtitle: String?
    var value: String?

    var body: some View {
        ListRow(title: title, subtitle: subtitle, value: value, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
    }
}
