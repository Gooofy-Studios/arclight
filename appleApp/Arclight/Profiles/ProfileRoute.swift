import Shared
import SwiftUI

enum ProfileRoute: Hashable {
    case manage
    case edit(profileId: String?)
    case unlock(profileId: String)
    case unlockToEdit(profileId: String)
}

struct ProfileNavigator {
    let push: (ProfileRoute) -> Void
    let pop: () -> Void
    let replaceTop: (ProfileRoute) -> Void
}

extension ProfileNavigator {
    init<Element>(path: Binding<[Element]>, wrap: @escaping (ProfileRoute) -> Element) {
        self.init(
            push: { path.wrappedValue.append(wrap($0)) },
            pop: { path.wrappedValue.removeLast() },
            replaceTop: { path.wrappedValue[path.wrappedValue.count - 1] = wrap($0) }
        )
    }
}

struct ProfileRouteView: View {
    let route: ProfileRoute
    let profiles: ProfilesStore
    let navigator: ProfileNavigator

    var body: some View {
        switch route {
        case .manage:
            ManageProfilesView(profiles: profiles, open: navigator.push)
        case .edit(let profileId):
            EditProfileView(profileId: profileId, onFinished: navigator.pop)
        case .unlock(let profileId):
            PinView(profileId: profileId, onUnlocked: {
                navigator.pop()
                profiles.viewModel.onAction(action: ProfilesActionUnlocked(id: profileId))
            }, onClose: navigator.pop)
        case .unlockToEdit(let profileId):
            PinView(profileId: profileId, onUnlocked: { navigator.replaceTop(.edit(profileId: profileId)) }, onClose: navigator.pop)
        }
    }
}
