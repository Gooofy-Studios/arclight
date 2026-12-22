import Shared
import SwiftUI

struct WhatsNewView: View {
    var body: some View {
        SettingsPage(title: AboutCopy.shared.WHATS_NEW) {
            ForEach(ReleaseNotes.shared.releases, id: \.version) { release in
                SettingsGroup(header: AboutCopy.shared.versionTitle(version: release.version)) {
                    ForEach(Array(release.changes.enumerated()), id: \.offset) { index, change in
                        if index > 0 { ListDivider() }
                        ListRow(title: change.title, subtitle: change.detail, showsChevron: false, leading: { EmptyView() }, trailing: { EmptyView() })
                    }
                }
            }
        }
    }
}
