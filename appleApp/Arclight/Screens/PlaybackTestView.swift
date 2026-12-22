import Shared
import SwiftUI

struct PlaybackTestView: View {
    private let groups = PlaybackTestKt.playbackTest(capabilities: .current)
    @Environment(\.theme) private var theme

    var body: some View {
        SettingsPage(title: AboutCopy.shared.PLAYBACK_TEST) {
            Text(PlaybackTestCopy.shared.NOTE)
                .textStyle(.secondary)
                .foregroundStyle(theme.colors.muted)
                .padding(.horizontal, Space.xxs)
            ForEach(groups, id: \.title) { group in
                SettingsGroup(header: group.title) {
                    ForEach(Array(group.formats.enumerated()), id: \.offset) { index, format in
                        if index > 0 { ListDivider() }
                        ListRow(title: format.name, subtitle: format.detail, value: format.result, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
                    }
                }
            }
        }
    }
}
