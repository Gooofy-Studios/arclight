import Shared
import SwiftUI

extension EnvironmentValues {
    @Entry var homeRefreshes = 0
    @Entry var searchRequests = 0
}

struct AppShortcutKeys: View {
    let isAvailable: (AppShortcut) -> Bool
    let onShortcut: (AppShortcut) -> Void
    @Environment(\.presentedItemMenuID) private var presentedItemMenuID

    var body: some View {
        ZStack {
            ForEach(AppShortcut.allCases, id: \.self) { shortcut in
                button(shortcut).keyboardShortcut(KeyEquivalent(Character(shortcut.key)), modifiers: .command)
            }
            button(.back).keyboardShortcut(.escape, modifiers: [])
        }
        .frame(width: 0, height: 0)
        .hidden()
    }

    private func button(_ shortcut: AppShortcut) -> some View {
        Button(shortcut.title) { onShortcut(shortcut) }
            .disabled(presentedItemMenuID != nil || !isAvailable(shortcut))
    }
}
