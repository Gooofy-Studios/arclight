import SwiftUI

struct SettingsSelection {
    let page: Route
    let select: (Route) -> Void
}

extension EnvironmentValues {
    @Entry var settingsSelection: SettingsSelection?
    @Entry var isInSettingsPane = false
    @Entry var isRowSelected = false
}

struct SettingsSplitView<Sidebar: View, Pane: View>: View {
    @Binding var page: Route
    @Binding var path: [Route]
    @ViewBuilder let sidebar: () -> Sidebar
    @ViewBuilder let pane: (Route) -> Pane
    @Environment(\.windowLayout) private var layout
    @Environment(\.theme) private var theme

    var body: some View {
        HStack(alignment: .top, spacing: splitGap - sidebarInset) {
            sidebar()
                .frame(width: sidebarWidth + sidebarInset * 2)
                .environment(\.settingsSelection, SettingsSelection(page: page, select: select))
                .environment(\.drawsScreenBackground, false)
            NavigationStack(path: $path) {
                pane(page)
                    .environment(\.showsBackButton, false)
                    .navigationDestination(for: Route.self, destination: pane)
            }
            .environment(\.isInSettingsPane, true)
            .background(theme.colors.surface)
            .clipShape(.rect(cornerRadius: paneRadius))
            .overlay(RoundedRectangle(cornerRadius: paneRadius).stroke(theme.colors.line))
            .padding(.top, Space.xs)
            .padding(.bottom, Space.l)
        }
        .padding(.leading, tabletInset - sidebarInset)
        .padding(.trailing, tabletInset)
        .denScreen(showsAmbient: true)
    }

    private var sidebarWidth: CGFloat {
        switch layout.tier {
        case .phone, .small, .medium: 320
        case .large: 360
        }
    }

    private func select(_ route: Route) {
        path = []
        page = route
    }
}

private let paneRadius: CGFloat = 32

private let splitGap: CGFloat = 28
private let sidebarInset = Space.l
