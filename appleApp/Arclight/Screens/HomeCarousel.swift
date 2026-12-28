import Shared
import SwiftUI

struct HomeCarousel<Header: View>: View {
    let picks: [HomePick]
    let topInset: CGFloat
    let tint: HomeTint
    let header: Header
    private let loop: PickLoop
    @State private var current: Int?
    @State private var position: CGFloat
    @State private var isTouched = false
    @State private var isVisible = true
    @State private var tints: [String: Color] = [:]
    @Environment(\.windowLayout) private var layout
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    private static var advanceDelay: Duration { .seconds(6) }

    private var size: CarouselSize { layout.isTablet ? .tablet : .phone }
    private var page: Int { current ?? Int(loop.startPage) }
    private var lowerPage: Int { Int(position.rounded(.down)) }

    init(picks: [HomePick], topInset: CGFloat, tint: HomeTint, @ViewBuilder header: () -> Header) {
        self.picks = picks
        self.topInset = topInset
        self.tint = tint
        self.header = header()
        loop = PickLoop(count: Int32(picks.count))
        _current = State(initialValue: Int(loop.startPage))
        _position = State(initialValue: CGFloat(loop.startPage))
    }

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            backdrops
            pages
            header
                .padding(.top, topInset)
                .frame(maxHeight: .infinity, alignment: .top)
            PickDial(position: loop.dialAt(position: position), count: picks.count, size: size)
                .padding(.trailing, size.inset)
                .padding(.bottom, size.bottom)
        }
        .frame(height: size.height + topInset)
        .task(id: AdvanceTimer(page: page, isPaused: isTouched || !isVisible)) { await advanceLater() }
        .onScrollVisibilityChange { isVisible = $0 }
        .task(id: picks.map(\.item.idValue)) { await loadTints() }
        .onChange(of: position) { blendTint() }
        .onChange(of: tints) { blendTint() }
    }

    private var backdrops: some View {
        ZStack {
            ForEach(lowerPage - 1...lowerPage + 2, id: \.self) { page in
                RemoteImage(url: pick(at: page).item.titlelessArtUrl, showsPlaceholder: true, labelsMissing: true)
                    .clipShape(TrailingReveal(fraction: position - CGFloat(page - 1)))
            }
        }
        .modifier(BackdropShading())
    }

    private var pages: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(spacing: 0) {
                ForEach(0..<Int(loop.pageCount), id: \.self) { _ in
                    Color.clear.containerRelativeFrame([.horizontal, .vertical])
                }
            }
            .scrollTargetLayout()
            .overlay(alignment: .leading) { details }
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $current)
        .onScrollGeometryChange(for: PageOffset.self) { PageOffset(offset: $0.contentOffset.x, width: $0.containerSize.width) } action: { old, new in
            if new.width == old.width, new.width > 0 { position = new.offset / new.width }
        }
        .onScrollPhaseChange { _, phase in isTouched = phase.isTouched }
    }

    private var details: some View {
        ZStack {
            ForEach(lowerPage...lowerPage + 1, id: \.self) { page in
                PickPage(pick: pick(at: page), size: size).shiftedByPages(CGFloat(page) - position)
            }
        }
        .containerRelativeFrame([.horizontal, .vertical], alignment: .bottomLeading)
        .pinnedToScrollView()
    }

    private func advanceLater() async {
        guard !isTouched, isVisible, picks.count > 1 else { return }
        try? await Task.sleep(for: Self.advanceDelay)
        guard !Task.isCancelled else { return }
        let next = Int(loop.nextPage(page: Int32(page)))
        let isNeighbour = next == page + 1
        withAnimation(reducesMotion || !isNeighbour ? nil : .smooth(duration: 0.7)) { current = next }
    }

    private func loadTints() async {
        for pick in picks {
            guard let url = pick.item.titlelessArtUrl, tints[url] == nil else { continue }
            if let color = await ArtworkTintStore.tint(for: url) { tints[url] = color }
        }
    }

    private func blendTint() {
        guard let from = tintOf(lowerPage) ?? tintOf(lowerPage + 1) else { return }
        let to = tintOf(lowerPage + 1) ?? from
        tint.color = from.mix(with: to, by: position - CGFloat(lowerPage))
    }

    private func tintOf(_ page: Int) -> Color? {
        pick(at: page).item.titlelessArtUrl.flatMap { tints[$0] }
    }

    private func pick(at page: Int) -> HomePick {
        picks[Int(loop.pickAt(page: Int32(page)))]
    }
}

private struct AdvanceTimer: Hashable {
    let page: Int
    let isPaused: Bool
}

nonisolated private struct TrailingReveal: Shape {
    let fraction: CGFloat

    func path(in rect: CGRect) -> Path {
        let width = rect.width * min(max(fraction, 0), 1)
        return Path(CGRect(x: rect.maxX - width, y: rect.minY, width: width, height: rect.height))
    }
}

private struct PageOffset: Equatable {
    let offset: CGFloat
    let width: CGFloat
}

private extension ScrollPhase {
    var isTouched: Bool { self == .tracking || self == .interacting }
}

private extension View {
    func pinnedToScrollView() -> some View {
        visualEffect { content, proxy in content.offset(x: -proxy.frame(in: .scrollView(axis: .horizontal)).minX) }
    }

    func shiftedByPages(_ shift: CGFloat) -> some View {
        visualEffect { content, proxy in content.offset(x: shift * proxy.size.width) }
    }
}

private struct PickPage: View {
    let pick: HomePick
    let size: CarouselSize

    var body: some View {
        HStack(alignment: .bottom) {
            PickDetails(pick: pick, size: size)
            Spacer(minLength: Space.l)
            Color.clear.frame(width: size.dialWidth, height: 1)
        }
        .padding(.horizontal, size.inset)
        .padding(.bottom, size.bottom)
    }
}

private struct CarouselSize {
    let height: CGFloat
    let inset: CGFloat
    let bottom: CGFloat
    let logoHeight: CGFloat
    let logoWidth: CGFloat
    let play: CGFloat
    let dialWidth: CGFloat
    let showsBlurb: Bool

    static let tablet = CarouselSize(height: 600, inset: 40, bottom: 70, logoHeight: 70, logoWidth: 420, play: 60, dialWidth: 220, showsBlurb: true)
    static let phone = CarouselSize(height: 430, inset: 20, bottom: 40, logoHeight: 44, logoWidth: 230, play: 48, dialWidth: 96, showsBlurb: false)
}

private struct BackdropShading: ViewModifier {
    @Environment(\.theme) private var theme

    func body(content: Content) -> some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .clipped()
            .overlay { shades }
            .mask(bottomFade)
            .accessibilityHidden(true)
    }

    private var bottomFade: some View {
        LinearGradient(
            stops: [.init(color: .black, location: 0.45), .init(color: .black.opacity(0.55), location: 0.7), .init(color: .black.opacity(0.15), location: 0.88), .init(color: .clear, location: 1)],
            startPoint: .top,
            endPoint: .bottom
        )
    }

    private var shades: some View {
        let bg = theme.colors.bg
        return ZStack {
            LinearGradient(stops: [.init(color: bg.opacity(0.88), location: 0), .init(color: bg.opacity(0.65), location: 0.4), .init(color: .clear, location: 0.75)], startPoint: .leading, endPoint: .trailing)
            LinearGradient(stops: [.init(color: bg.opacity(0.8), location: 0), .init(color: .clear, location: 0.26)], startPoint: .top, endPoint: .bottom)
        }
    }
}

private struct PickDetails: View {
    let pick: HomePick
    let size: CarouselSize
    @Environment(\.theme) private var theme

    private static let maxWidth: CGFloat = 520
    private static let blurbWidth: CGFloat = 460

    var body: some View {
        VStack(alignment: .leading, spacing: size.showsBlurb ? 12 : 9) {
            Text(pick.tag.uppercased())
                .textStyle(.caption)
                .fontWeight(.semibold)
                .tracking(1.7)
                .foregroundStyle(theme.colors.accent)
                .lineLimit(2)
                .frame(maxWidth: size.logoWidth, alignment: .leading)
            if let logo = pick.item.logoUrl {
                LogoImage(url: logo, title: pick.item.headline, maxHeight: size.logoHeight, alignment: .leading, maxWidth: size.logoWidth)
            } else {
                Text(pick.item.headline).textStyle(.largeTitle).lineLimit(2)
            }
            Text(pick.facts).textStyle(.secondary).foregroundStyle(theme.colors.text.opacity(0.8)).lineLimit(1)
            if size.showsBlurb, let overview = pick.item.overview {
                Text(overview)
                    .textStyle(.body)
                    .foregroundStyle(theme.colors.text.opacity(0.85))
                    .lineLimit(3)
                    .frame(maxWidth: Self.blurbWidth, alignment: .leading)
            }
            PickActions(pick: pick, size: size).padding(.top, Space.xxs)
        }
        .frame(maxWidth: Self.maxWidth, alignment: .leading)
    }
}

private struct PickActions: View {
    let pick: HomePick
    let size: CarouselSize
    @Environment(\.navigate) private var navigate

    var body: some View {
        HStack(spacing: 14) {
            Button { if let target = pick.playTarget { navigate(Route(playing: target)) } } label: {
                HStack(spacing: 10) {
                    RingPlay(size: size.play, progress: Double(pick.playTarget?.resumeFraction ?? 0))
                    Text("Play").textStyle(.bodyStrong)
                }
            }
            .buttonStyle(.plain)
            if size.showsBlurb {
                Button { navigate(Route(opening: pick.item)) } label: {
                    Label { Text("Details") } icon: { IconImage(.info, size: 19) }
                }
                .buttonStyle(ArclightButtonStyle(kind: .secondary, isCompact: true))
                .fixedSize()
            } else {
                CircleButton(icon: .info, label: "Details") { navigate(Route(opening: pick.item)) }
            }
        }
    }
}

private struct PickDial: View {
    let position: Double
    let count: Int
    let size: CarouselSize
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .trailing, spacing: 8) {
            Text(HomePicksKt.pickPosition(index: Int32(Int(position.rounded()) % count), count: Int32(count)))
                .textStyle(.caption)
                .tracking(1.1)
                .monospacedDigit()
                .foregroundStyle(theme.colors.muted)
            TuningDial(count: count, needle: position).frame(width: size.dialWidth)
        }
        .padding(.bottom, 4)
    }
}
