import Shared
import SwiftUI

struct HomeCarousel<Header: View>: View {
    let picks: [HomePick]
    let topInset: CGFloat
    let tint: HomeTint
    @ViewBuilder let header: Header
    @State private var current: Int? = 0
    @State private var position: CGFloat = 0
    @State private var isTouched = false
    @State private var tints: [String: Color] = [:]
    @Environment(\.windowLayout) private var layout
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    private static var advanceDelay: Duration { .seconds(6) }

    private var size: CarouselSize { layout.isTablet ? .tablet : .phone }
    private var index: Int { min(current ?? 0, picks.count - 1) }

    var body: some View {
        ZStack(alignment: .bottomTrailing) {
            pages
            header
                .padding(.top, topInset)
                .frame(maxHeight: .infinity, alignment: .top)
            PickDial(position: position, count: picks.count, size: size)
                .padding(.trailing, size.inset)
                .padding(.bottom, size.bottom)
        }
        .frame(height: size.height + topInset)
        .task(id: AdvanceTimer(page: index, isTouched: isTouched)) { await advanceLater() }
        .task(id: picks.map(\.item.idValue)) { await loadTints() }
        .onChange(of: position) { blendTint() }
        .onChange(of: tints) { blendTint() }
    }

    private var pages: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(spacing: 0) {
                ForEach(Array(picks.enumerated()), id: \.offset) { offset, pick in
                    PickPage(pick: pick, size: size)
                        .containerRelativeFrame(.horizontal)
                        .id(offset)
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $current)
        .onScrollGeometryChange(for: CGFloat.self) { $0.contentOffset.x / max($0.containerSize.width, 1) } action: { position = $1 }
        .onScrollPhaseChange { _, phase in isTouched = phase.isTouched }
    }

    private func advanceLater() async {
        guard !isTouched, picks.count > 1 else { return }
        try? await Task.sleep(for: Self.advanceDelay)
        guard !Task.isCancelled else { return }
        withAnimation(reducesMotion ? nil : .smooth(duration: 0.7)) { current = (index + 1) % picks.count }
    }

    private func loadTints() async {
        for pick in picks {
            guard let url = pick.item.backdropArtUrl, tints[url] == nil else { continue }
            if let color = await ArtworkTintStore.tint(for: url) { tints[url] = color }
        }
    }

    private func blendTint() {
        let lower = max(0, min(Int(position.rounded(.down)), picks.count - 1))
        let upper = min(lower + 1, picks.count - 1)
        guard let from = tintOf(lower) ?? tintOf(upper) else { return }
        let to = tintOf(upper) ?? from
        tint.color = from.mix(with: to, by: Double(position) - Double(lower))
    }

    private func tintOf(_ page: Int) -> Color? {
        picks[page].item.backdropArtUrl.flatMap { tints[$0] }
    }
}

private struct AdvanceTimer: Hashable {
    let page: Int
    let isTouched: Bool
}

private extension ScrollPhase {
    var isTouched: Bool { self == .tracking || self == .interacting }
}

private extension MediaItem {
    var backdropArtUrl: String? { backdropUrl ?? wideArtUrl }
}

private struct PickPage: View {
    let pick: HomePick
    let size: CarouselSize

    var body: some View {
        PickBackdrop(item: pick.item)
            .overlay(alignment: .bottomLeading) {
                HStack(alignment: .bottom) {
                    PickDetails(pick: pick, size: size)
                    Spacer(minLength: Space.l)
                    Color.clear.frame(width: size.dialWidth, height: 1)
                }
                .padding(.horizontal, size.inset)
                .padding(.bottom, size.bottom)
            }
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

private struct PickBackdrop: View {
    let item: MediaItem
    @Environment(\.theme) private var theme

    var body: some View {
        RemoteImage(url: item.backdropArtUrl, showsPlaceholder: true)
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
            if let logo = pick.item.logoUrl {
                LogoImage(url: logo, title: pick.item.title, maxHeight: size.logoHeight, alignment: .leading, maxWidth: size.logoWidth)
            } else {
                Text(pick.item.title).textStyle(.largeTitle).lineLimit(2)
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
                    RingPlay(size: size.play)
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
    let position: CGFloat
    let count: Int
    let size: CarouselSize
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .trailing, spacing: 8) {
            Text(HomePicksKt.pickPosition(index: Int32(min(max(Int(position.rounded()), 0), count - 1)), count: Int32(count)))
                .textStyle(.caption)
                .tracking(1.1)
                .monospacedDigit()
                .foregroundStyle(theme.colors.muted)
            TuningDial(count: count, needle: Double(position)).frame(width: size.dialWidth)
        }
        .padding(.bottom, 4)
    }
}
