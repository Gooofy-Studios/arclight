import Shared
import SwiftUI

struct AboutView: View {
    @State private var sendsCrashReports = CrashReports.areOn

    private var version: String {
        let info = Bundle.main.infoDictionary
        let short = info?["CFBundleShortVersionString"] as? String ?? ""
        let build = info?["CFBundleVersion"] as? String ?? ""
        return "\(short) (\(build))"
    }

    var body: some View {
        SettingsPage(title: AboutCopy.shared.TITLE) {
            SettingsGroup {
                ListRow(title: AboutCopy.shared.VERSION, value: version, showsChevron: false, leading: { IconTile(icon: .info) }, trailing: { EmptyView() })
                ListDivider()
                SoonRow(title: AboutCopy.shared.WHATS_NEW, icon: .list)
                ListDivider()
                SoonRow(title: AboutCopy.shared.HELP, icon: .globe)
                ListDivider()
                SoonRow(title: AboutCopy.shared.FEEDBACK, icon: .share)
            }
            SettingsGroup(header: AboutCopy.shared.TROUBLESHOOTING) {
                SoonRow(title: AboutCopy.shared.PLAYBACK_TEST, subtitle: AboutCopy.shared.PLAYBACK_TEST_DETAIL, icon: .film)
                ListDivider()
                SoonRow(title: AboutCopy.shared.DIAGNOSTICS, subtitle: AboutCopy.shared.DIAGNOSTICS_DETAIL, icon: .copy)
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
                SoonRow(title: AboutCopy.shared.PRIVACY)
                ListDivider()
                SoonRow(title: AboutCopy.shared.TERMS)
                ListDivider()
                SoonRow(title: AboutCopy.shared.LICENSES)
            }
        }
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
