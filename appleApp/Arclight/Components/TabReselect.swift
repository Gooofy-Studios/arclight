import SwiftUI

extension EnvironmentValues {
    @Entry var tabReselects = 0
}

extension View {
    func scrollsToTopOnTabReselect() -> some View {
        modifier(ScrollToTopOnTabReselect())
    }
}

private struct ScrollToTopOnTabReselect: ViewModifier {
    @State private var position = ScrollPosition(edge: .top)
    @Environment(\.tabReselects) private var tabReselects

    func body(content: Content) -> some View {
        content
            .scrollPosition($position)
            .onChange(of: tabReselects) { withAnimation(.snappy) { position.scrollTo(edge: .top) } }
    }
}
