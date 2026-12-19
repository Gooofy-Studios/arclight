import SwiftUI

struct PagedRow<Page: View>: View {
    let pageCount: Int
    var spacing: CGFloat = Space.m
    var initialPage = 0
    @ViewBuilder let page: (Int) -> Page
    @State private var current: Int?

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
                }
                .scrollTargetBehavior(.viewAligned)
                .scrollPosition(id: $current)
                .scrollClipDisabled()
                .fixedSize(horizontal: false, vertical: true)
                .onAppear { proxy.scrollTo(min(initialPage, max(pageCount - 1, 0)), anchor: .leading) }
            }
            if pageCount > 1 {
                PageDots(count: pageCount, current: current ?? initialPage)
            }
        }
    }
}
