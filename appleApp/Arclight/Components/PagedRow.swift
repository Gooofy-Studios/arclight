import SwiftUI

struct PagedRow<Page: View>: View {
    let pageCount: Int
    var spacing: CGFloat = Space.m
    var initialPage = 0
    @ViewBuilder let page: (Int) -> Page
    @State private var current: Int?
    @State private var settled = SettledPage()
    @State private var extent = ScrollExtent()

    var body: some View {
        VStack(spacing: spacing) {
            ScrollViewReader { proxy in
                ScrollView(.horizontal, showsIndicators: false) {
                    LazyHStack(alignment: .top, spacing: spacing) {
                        ForEach(0..<pageCount, id: \.self) { index in
                            page(index)
                                .containerRelativeFrame(.horizontal)
                                .id(index)
                        }
                    }
                    .scrollTargetLayout()
                    .measuringScrollContent($extent)
                }
                .measuringScrollView($extent)
                .scrollTargetBehavior(PageSnap(settled: settled, pageCount: pageCount, spacing: spacing))
                .scrollPosition(id: $current)
                .scrollClipDisabled()
                .fixedSize(horizontal: false, vertical: true)
                .onAppear {
                    settled.page = min(initialPage, max(pageCount - 1, 0))
                    proxy.scrollTo(settled.page, anchor: .leading)
                }
            }
            ScrollBar(extent: extent)
        }
    }
}

nonisolated private final class SettledPage {
    var page = 0
}

nonisolated private struct PageSnap: ScrollTargetBehavior {
    let settled: SettledPage
    let pageCount: Int
    let spacing: CGFloat

    func updateTarget(_ target: inout ScrollTarget, context: TargetContext) {
        let stride = context.containerSize.width + spacing
        guard stride > 0, pageCount > 0 else { return }
        let drift = target.rect.minX / stride - CGFloat(settled.page)
        let step = drift > pageTurnThreshold ? 1 : drift < -pageTurnThreshold ? -1 : 0
        settled.page = min(max(settled.page + step, 0), pageCount - 1)
        target.rect.origin.x = CGFloat(settled.page) * stride
    }
}

nonisolated private let pageTurnThreshold: CGFloat = 0.02
