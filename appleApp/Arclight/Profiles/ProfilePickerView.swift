import Shared
import SwiftUI

private let tileSize: CGFloat = 132

struct ProfilePickerView: View {
    let profiles: ProfilesStore
    @State private var path: [ProfileRoute] = []

    var body: some View {
        NavigationStack(path: $path) {
            ProfileGrid(profiles: profiles, open: { path.append($0) })
                .navigationDestination(for: ProfileRoute.self) { route in
                    ProfileRouteView(route: route, profiles: profiles, navigator: ProfileNavigator(path: $path) { $0 })
                }
        }
        .task {
            for await effect in profiles.viewModel.effects {
                if let ask = effect as? ProfilesEffectAskPin { path.append(.unlock(profileId: ask.id)) }
            }
        }
    }
}

private struct ProfileGrid: View {
    let profiles: ProfilesStore
    let open: (ProfileRoute) -> Void
    @Environment(\.theme) private var theme

    private var state: ProfilesState { profiles.state }

    var body: some View {
        ScrollView {
            VStack(spacing: Space.xxl) {
                Wordmark()
                Text("Who's watching?").textStyle(.largeTitle)
                LazyVGrid(columns: [GridItem(.fixed(tileSize), spacing: Space.xl), GridItem(.fixed(tileSize))], spacing: Space.xl) {
                    ForEach(state.tiles, id: \.id) { tile in
                        Button { profiles.viewModel.onAction(action: ProfilesActionChoose(id: tile.id)) } label: { ProfileTileView(tile: tile) }
                            .buttonStyle(.plain)
                    }
                    if state.canManage {
                        Button { open(.edit(profileId: nil)) } label: { AddProfileTile() }.buttonStyle(.plain)
                    }
                }
                if state.canManage {
                    Button("Manage profiles") { open(.manage) }
                        .buttonStyle(ArclightButtonStyle(kind: .secondary))
                        .fixedSize()
                }
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, Space.xxl)
        }
        .denScreen()
    }
}

private struct ProfileTileView: View {
    let tile: ProfileTile
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.xs) {
            ProfileFace(initial: tile.initial, avatar: tile.avatar, size: tileSize, cornerRadius: 40)
                .overlay(alignment: .bottomTrailing) {
                    if tile.hasPin {
                        IconImage(.lock, size: 16)
                            .foregroundStyle(theme.colors.text)
                            .frame(width: 34, height: 34)
                            .background(theme.colors.raised, in: Circle())
                            .padding(Space.xs)
                    }
                }
            Text(tile.name).textStyle(.bodyStrong).lineLimit(1)
            Text(tile.detail ?? " ").textStyle(.secondary).foregroundStyle(theme.colors.muted)
        }
    }
}

private struct AddProfileTile: View {
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.xs) {
            IconImage(.plus, size: 40)
                .foregroundStyle(theme.colors.muted)
                .frame(width: tileSize, height: tileSize)
                .background(theme.colors.surface, in: RoundedRectangle(cornerRadius: 40))
                .overlay(RoundedRectangle(cornerRadius: 40).stroke(theme.colors.line))
            Text("Add profile").textStyle(.bodyStrong)
            Text(" ").textStyle(.secondary)
        }
    }
}
