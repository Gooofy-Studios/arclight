import Shared
import SwiftUI

struct ManageProfilesView: View {
    let profiles: ProfilesStore
    let open: (ProfileRoute) -> Void
    @Environment(\.dismiss) private var dismiss

    private var state: ProfilesState { profiles.state }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: Space.xl) {
                LargeTitle(text: "Profiles").padding(.horizontal, Space.xl - Space.l)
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
            .frame(maxWidth: settingsMaxWidth, alignment: .leading)
            .padding(.horizontal, Space.l)
            .padding(.top, Space.xs)
        }
        .backBar { dismiss() }
        .denScreen()
    }

    private func route(for tile: ProfileTile) -> ProfileRoute {
        tile.hasPin && tile.id != state.active?.id ? .unlockToEdit(profileId: tile.id) : .edit(profileId: tile.id)
    }
}
