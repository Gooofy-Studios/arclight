import Shared
import SwiftUI

struct AboutView: View {
    @State private var sendsCrashReports = CrashReports.areOn

    @State private var hasCopiedDiagnostics = false

    var body: some View {
        SettingsPage(title: AboutCopy.shared.TITLE) {
            SettingsGroup {
                ListRow(title: AboutCopy.shared.VERSION, value: DeviceFacts.current.appVersion, showsChevron: false, leading: { IconTile(icon: .info) }, trailing: { EmptyView() })
                ListDivider()
                NavigationRow(route: .whatsNew, title: AboutCopy.shared.WHATS_NEW, icon: .list)
                ListDivider()
                LinkRow(title: AboutCopy.shared.HELP, icon: .globe, url: ArclightLinks.shared.HELP)
                ListDivider()
                LinkRow(title: AboutCopy.shared.FEEDBACK, icon: .share, url: ArclightLinks.shared.FEEDBACK)
            }
            SettingsGroup(header: AboutCopy.shared.TROUBLESHOOTING) {
                NavigationRow(route: .playbackTest, title: AboutCopy.shared.PLAYBACK_TEST, subtitle: AboutCopy.shared.PLAYBACK_TEST_DETAIL) {
                    IconTile(icon: .film)
                }
                ListDivider()
                Button(action: copyDiagnostics) {
                    ListRow(
                        title: AboutCopy.shared.DIAGNOSTICS,
                        subtitle: AboutCopy.shared.DIAGNOSTICS_DETAIL,
                        value: hasCopiedDiagnostics ? AboutCopy.shared.COPIED : nil,
                        showsChevron: false,
                        leading: { IconTile(icon: .copy) },
                        trailing: { EmptyView() }
                    )
                }
                .buttonStyle(.plain)
                ListDivider()
                ToggleRow(
                    title: AboutCopy.shared.CRASH_REPORTS,
                    subtitle: AboutCopy.shared.CRASH_REPORTS_DETAIL,
                    icon: .info,
                    isOn: $sendsCrashReports
                )
                .onChange(of: sendsCrashReports) { CrashReports.turn(on: sendsCrashReports) }
            }
            SettingsGroup {
                LinkRow(title: AboutCopy.shared.PRIVACY, url: ArclightLinks.shared.PRIVACY)
                ListDivider()
                LinkRow(title: AboutCopy.shared.TERMS, url: ArclightLinks.shared.APPLE_TERMS)
                ListDivider()
                NavigationRow(route: .licenses, title: AboutCopy.shared.LICENSES)
            }
        }
    }

    private func copyDiagnostics() {
        UIPasteboard.general.string = ArclightShared.shared.diagnostics().report(device: .current, capabilities: .current)
        hasCopiedDiagnostics = true
    }
}

private struct LinkRow: View {
    let title: String
    var icon: ArclightIcon?
    let url: String
    @Environment(\.openURL) private var openURL

    var body: some View {
        Button { openURL(URL(string: url)!) } label: {
            ListRow(title: title) {
                if let icon { IconTile(icon: icon) }
            } trailing: {
                EmptyView()
            }
        }
        .buttonStyle(.plain)
    }
}

struct TraktView: View {
    var body: some View {
        SettingsPage(title: TraktCopy.shared.TITLE) {
            SettingsGroup(footer: TraktCopy.shared.SUMMARY) {
                SoonRow(title: TraktCopy.shared.TITLE, icon: .trakt)
            }
        }
    }
}

private struct SoonRow: View {
    let title: String
    var subtitle: String?
    var icon: ArclightIcon?

    var body: some View {
        ListRow(title: title, subtitle: subtitle, value: SettingsCopy.shared.COMING_SOON, showsChevron: false) {
            if let icon { IconTile(icon: icon) }
        } trailing: {
            EmptyView()
        }
    }
}
