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
}

extension View {
    @ViewBuilder func titleZoomSource(_ route: Route) -> some View {
        modifier(TitleZoomSource(route: route))
    }

    @ViewBuilder func titleZoomDestination(_ route: Route, in namespace: Namespace.ID?) -> some View {
        if let namespace, route.opensTitle {
            navigationTransition(.zoom(sourceID: route, in: namespace)).glitchOnArrival()
        } else {
            self
        }
    }

    func glitchOnArrival() -> some View {
        modifier(GlitchOnArrival())
    }
}

private struct TitleZoomSource: ViewModifier {
    let route: Route
    @Environment(\.titleZoom) private var namespace

    func body(content: Content) -> some View {
        if let namespace, route.opensTitle {
            content.matchedTransitionSource(id: route, in: namespace)
        } else {
            content
        }
    }
}

private struct GlitchOnArrival: ViewModifier {
    @State private var hasArrived = false

    func body(content: Content) -> some View {
        content
            .glitchArrival(on: hasArrived)
            .task {
                try? await Task.sleep(for: .milliseconds(100))
                hasArrived = true
            }
    }
}
