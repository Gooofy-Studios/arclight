import Shared
import SwiftUI

struct PlayerSettingsView: View {
    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.playbackSettingsViewModel(), state: \.controls) }) { store in
            SettingsPage(title: "Video player") {
                ForEach(PlayerControlSection.allCases, id: \.self) { section in
                    PlayerSettingsGroup(section: section, store: store)
                }
            }
        }
    }
}

private struct PlayerSettingsGroup: View {
    let section: PlayerControlSection
    let store: ViewModelStore<PlaybackSettingsViewModel, PlayerControlSettings>

    var body: some View {
        SettingsGroup(header: section.title) {
            PlayerControlRows(controls: store.state, section: section, canBoostVolume: true, showsDividers: true, onUpdate: update, row: settingRow)
        }
    }

    @ViewBuilder private func settingRow(_ row: PlayerControlRowContent) -> some View {
        switch row {
        case .toggle(let title, let subtitle, let isOn):
            ToggleRow(title: title, subtitle: subtitle, isOn: isOn)
        case .choice(let title, let options, let selection):
            ListRow(title: title, showsChevron: false, leading: { EmptyView() }) {
                SegmentedControl(options: options, selection: selection, fillsWidth: false, style: .compact)
            }
        }
    }

    private func update(_ controls: PlayerControlSettings) {
        store.viewModel.onAction(action: PlaybackSettingsActionUpdateControls(controls: controls))
    }
}
