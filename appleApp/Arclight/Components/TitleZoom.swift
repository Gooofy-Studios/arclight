import SwiftUI

extension EnvironmentValues {
    @Entry var titleZoom: Namespace.ID?
}

extension Route {
    var opensTitle: Bool {
        switch self {
        case .detail, .playlist, .collection: true
        default: false
        }
    }

    var isDetails: Bool {
        if case .person = self { true } else { opensTitle }
    }
}

extension View {
    @ViewBuilder func titleZoomSource(_ route: Route?) -> some View {
        modifier(TitleZoomSource(route: route))
    }

    @ViewBuilder func titleZoomDestination(_ route: Route, in namespace: Namespace.ID?) -> some View {
        if let namespace, route.opensTitle {
            navigationTransition(.zoom(sourceID: route, in: namespace)).withoutGlitches()
        } else if route.isDetails {
            withoutGlitches()
        } else {
            self
        }
    }
}

private struct TitleZoomSource: ViewModifier {
    let route: Route?
    @Environment(\.titleZoom) private var namespace

    func body(content: Content) -> some View {
        if let namespace, let route, route.opensTitle {
            content.matchedTransitionSource(id: route, in: namespace)
        } else {
            content
        }
    }
}
