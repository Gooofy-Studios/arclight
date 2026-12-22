import Shared
import SwiftUI

struct SettingsView: View {
    let appearance: AppearanceStore
    let pro: ProStore
    let profiles: ProfilesStore

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.homeViewModel(), state: \.state) }) { home in
            WithViewModel(make: { ViewModelStore(ArclightShared.shared.accountViewModel(), state: \.state) }) { account in
                WithViewModel(make: { ViewModelStore(ArclightShared.shared.traktViewModel(), state: \.state) }) { trakt in
                    SettingsList(serverCount: home.state.servers.count, account: account.state, trakt: trakt.state, appearance: appearance, pro: pro, profiles: profiles)
                }
            }
        }
        .denScreen(showsAmbient: true)
    }
}

private struct SettingsList: View {
    let serverCount: Int
    let account: AccountState
    let trakt: TraktState
    let appearance: AppearanceStore
    let pro: ProStore
    let profiles: ProfilesStore
    @Environment(\.openPaywall) private var openPaywall

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                LargeTitle(text: "Settings").padding(.horizontal, Space.xl - Space.l)
                profileCard
                ListCard {
                    NavigationRow(route: .servers, title: "Servers and shares", icon: .server, value: "\(serverCount)")
                    ListDivider()
                    NavigationRow(route: .playbackSettings, title: "Playback", icon: .play)
                    ListDivider()
                    NavigationRow(route: .subtitleSettings, title: "Subtitles", icon: .cc)
                    ListDivider()
                    NavigationRow(route: .homeLayout, title: "Home screen", icon: .layout)
                    ListDivider()
                    NavigationRow(route: .appearance, title: "Appearance", icon: .palette, value: appearance.state.theme.name)
                    ListDivider()
                    NavigationRow(route: .motionSettings, title: "Motion and effects", icon: .sparkle)
                }
                ListCard {
                    proRow(route: .profile(.manage), title: "Profiles", icon: .users)
                    ListDivider()
                    NavigationRow(route: .account, title: AccountCopy.shared.TITLE, icon: .key, value: account.isAvailable ? account.settingsValue : nil)
                    ListDivider()
                    NavigationRow(route: .trakt, title: TraktCopy.shared.TITLE, icon: .trakt, value: trakt.settingsValue)
                    ListDivider()
                    NavigationRow(route: .about, title: AboutCopy.shared.TITLE, icon: .info)
                }
            }
            .frame(maxWidth: settingsMaxWidth, alignment: .leading)
            .padding(.horizontal, Space.l)
            .padding(.top, Space.xs)
            .frame(maxWidth: .infinity)
        }
        .scrollsToTopOnTabReselect()
        .fadesUnderStatusBar()
    }

    private var profileCard: some View {
        gated(route: .profile(.manage)) {
            ProfileCard(profile: profiles.state.active, summary: pro.state.summary(profileCount: Int32(profiles.state.tiles.count)))
        }
    }

    @ViewBuilder private func proRow(route: Route, title: String, icon: ArclightIcon) -> some View {
        gated(route: route) { ListRow(title, icon: icon) }
    }

    @ViewBuilder private func gated<Label: View>(route: Route, @ViewBuilder label: @escaping () -> Label) -> some View {
        if pro.state.isPro {
            SettingsLink(route: route, label: label)
        } else {
            Button(action: openPaywall.callAsFunction, label: label).buttonStyle(.plain)
        }
    }
}

private struct ProfileCard: View {
    let profile: ProfileTile?
    let summary: String
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(spacing: 14) {
            ProfileFace(initial: profile?.initial ?? "", avatar: Int32(profile?.avatar ?? 0))
            VStack(alignment: .leading, spacing: 1) {
                Text(profile?.name ?? "").textStyle(.bodyStrong)
                Text(summary).textStyle(.secondary).foregroundStyle(theme.colors.muted)
            }
            Spacer()
            IconImage(.chev, size: 18).foregroundStyle(theme.colors.muted)
        }
        .padding(.horizontal, Space.m)
        .padding(.vertical, 14)
        .background(theme.colors.surface, in: .rect(cornerRadius: 24))
        .overlay(RoundedRectangle(cornerRadius: 24).stroke(theme.colors.line))
        .contentShape(.rect)
    }
}
