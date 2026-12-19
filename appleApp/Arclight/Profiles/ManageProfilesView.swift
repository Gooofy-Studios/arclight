import Shared
import SwiftUI

struct ManageProfilesView: View {
    let profiles: ProfilesStore
    let open: (ProfileRoute) -> Void
    @Environment(\.windowLayout) private var layout

    private var state: ProfilesState { profiles.state }

    var body: some View {
        SettingsPage(title: "Profiles") {
            if layout.isTablet {
                tileGrid
            } else {
                profileList
            }
        }
    }

    private var profileList: some View {
        ListCard {
            ForEach(state.tiles, id: \.id) { tile in
                Button { open(route(for: tile)) } label: {
                    ListRow(title: tile.name, subtitle: tile.detail, leading: {
                        ProfileFace(initial: tile.initial, avatar: tile.avatar, size: 40)
                    }, trailing: {
                        if tile.hasPin { IconImage(.lock, size: 18).foregroundStyle(.secondary) }
                    })
                }
                .buttonStyle(.plain)
                ListDivider()
            }
            Button { open(.edit(profileId: nil)) } label: { ListRow("Add profile", icon: .plus) }.buttonStyle(.plain)
        }
    }

    private var tileGrid: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: profileTileMinWidth), spacing: Space.l)], spacing: Space.l) {
            ForEach(state.tiles, id: \.id) { tile in
                Button { open(route(for: tile)) } label: {
                    ProfileTileCard(title: tile.name, detail: tile.detail, hasPin: tile.hasPin) {
                        ProfileFace(initial: tile.initial, avatar: tile.avatar, size: profileFaceSize)
                    }
                }
                .buttonStyle(.plain)
            }
            Button { open(.edit(profileId: nil)) } label: {
                ProfileTileCard(title: "Add profile", detail: nil, hasPin: false) { AddProfileFace() }
            }
            .buttonStyle(.plain)
        }
    }

    private func route(for tile: ProfileTile) -> ProfileRoute {
        tile.hasPin && tile.id != state.active?.id ? .unlockToEdit(profileId: tile.id) : .edit(profileId: tile.id)
    }
}

private struct ProfileTileCard<Face: View>: View {
    let title: String
    let detail: String?
    let hasPin: Bool
    @ViewBuilder let face: () -> Face
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(spacing: Space.s) {
            face()
                .overlay(alignment: .bottomTrailing) {
                    if hasPin {
                        IconImage(.lock, size: 14)
                            .foregroundStyle(theme.colors.onAccent)
                            .frame(width: 28, height: 28)
                            .background(theme.colors.accent, in: Circle())
                    }
                }
                .padding(.bottom, Space.xxs)
            Text(title).textStyle(.bodyStrong).lineLimit(1)
            if let detail {
                Text(detail).textStyle(.secondary).foregroundStyle(theme.colors.muted).lineLimit(2).multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: .infinity, minHeight: profileTileHeight, alignment: .top)
        .padding(.vertical, Space.l)
        .padding(.horizontal, Space.s)
        .background(theme.colors.surface, in: .rect(cornerRadius: Radius.xl))
        .overlay(RoundedRectangle(cornerRadius: Radius.xl).stroke(theme.colors.line))
        .contentShape(.rect)
    }
}

private struct AddProfileFace: View {
    @Environment(\.theme) private var theme

    var body: some View {
        IconImage(.plus, size: 30)
            .foregroundStyle(theme.colors.accent)
            .frame(width: profileFaceSize, height: profileFaceSize)
            .overlay(Circle().stroke(theme.colors.line, style: StrokeStyle(lineWidth: 2, dash: [6, 5])))
    }
}

private let profileFaceSize: CGFloat = 96
private let profileTileMinWidth: CGFloat = 150
private let profileTileHeight: CGFloat = 170
