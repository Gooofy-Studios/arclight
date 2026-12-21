import SwiftUI

struct ScrollToTopScrollView<Content: View>: View {
    @ViewBuilder let content: () -> Content
    @State private var isScrolledDown = false
    @Environment(\.tabReselects) private var tabReselects

    var body: some View {
        ScrollViewReader { proxy in
            ScrollView {
                VStack(spacing: 0) {
                    Color.clear.frame(height: 0).id(topID)
                    content()
                }
                .onGeometryChange(for: Bool.self, of: { $0.frame(in: .named(scrollSpace)).minY < -scrolledDownOffset }) { isScrolledDown = $0 }
            }
            .coordinateSpace(.named(scrollSpace))
            .overlay(alignment: .bottomLeading) {
                if isScrolledDown {
                    ScrollToTopButton { scrollToTop(proxy) }
                        .padding(.leading, Space.l)
                        .padding(.bottom, Space.s)
                        .transition(.scale.combined(with: .opacity))
                }
            }
            .animation(.snappy, value: isScrolledDown)
            .onChange(of: tabReselects) { scrollToTop(proxy) }
        }
    }

    private func scrollToTop(_ proxy: ScrollViewProxy) {
        withAnimation(.snappy) { proxy.scrollTo(topID, anchor: .top) }
    }
}

private struct ScrollToTopButton: View {
    let action: () -> Void

    var body: some View {
        CircleButton(icon: .arrowBack, label: "Back to top", size: 40, action: action)
            .rotationEffect(.degrees(90))
            .background(.ultraThinMaterial, in: Circle())
    }
}

nonisolated private let topID = "top"
nonisolated private let scrollSpace = "scrollToTop"
nonisolated private let scrolledDownOffset: CGFloat = 800
