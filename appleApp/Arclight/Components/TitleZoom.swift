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

    @ViewBuilder func titleZoomDestination(_ route: Route, in namespace: Namespace.ID?, glitches: Bool) -> some View {
        if route.opensTitle {
            zoomed(from: route, in: namespace)
                .modifier(GlitchOnArrival(isEnabled: glitches))
                .environment(\.glitchesArtwork, glitches)
        } else {
            self
        }
    }

    @ViewBuilder private func zoomed(from route: Route, in namespace: Namespace.ID?) -> some View {
        if let namespace {
            navigationTransition(.zoom(sourceID: route, in: namespace))
        } else {
            self
        }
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
    let isEnabled: Bool
    @State private var hasArrived = false

    func body(content: Content) -> some View {
        content
            .glitchArrival(on: hasArrived, isEnabled: isEnabled)
            .task {
                try? await Task.sleep(for: .milliseconds(400))
                hasArrived = true
            }
    }
}
