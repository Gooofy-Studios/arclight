import Shared
import SwiftUI

struct HomeCarousel<Header: View>: View {
    let picks: [HomePick]
    let topInset: CGFloat
    @ViewBuilder let header: Header
    @State private var current: Int? = 0
    @Environment(\.windowLayout) private var layout

    private var size: CarouselSize { layout.isTablet ? .tablet : .phone }
    private var index: Int { min(current ?? 0, picks.count - 1) }

    var body: some View {
        ZStack(alignment: .bottom) {
            backdrops
            header
                .padding(.top, topInset)
                .frame(maxHeight: .infinity, alignment: .top)
            HStack(alignment: .bottom) {
                PickDetails(pick: picks[index], size: size)
                Spacer(minLength: Space.l)
                PickDial(index: index, count: picks.count, size: size)
            }
            .padding(.horizontal, size.inset)
            .padding(.bottom, size.bottom)
        }
        .frame(height: size.height + topInset)
    }

    private var backdrops: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            LazyHStack(spacing: 0) {
                ForEach(Array(picks.enumerated()), id: \.offset) { offset, pick in
                    PickBackdrop(item: pick.item)
                        .containerRelativeFrame(.horizontal)
                        .id(offset)
                }
            }
            .scrollTargetLayout()
        }
        .scrollTargetBehavior(.paging)
        .scrollPosition(id: $current)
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
        RemoteImage(url: item.backdropUrl ?? item.wideArtUrl)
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
            LinearGradient(stops: [.init(color: bg.opacity(0.88), location: 0), .init(color: bg.opacity(0.5), location: 0.4), .init(color: .clear, location: 0.7)], startPoint: .leading, endPoint: .trailing)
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
                LogoImage(url: logo, maxHeight: size.logoHeight, alignment: .leading, maxWidth: size.logoWidth)
            } else {
                Text(pick.item.title).textStyle(.largeTitle).lineLimit(2)
            }
            Text(pick.facts).textStyle(.secondary).foregroundStyle(theme.colors.text.opacity(0.8)).lineLimit(1)
            if size.showsBlurb, let overview = pick.item.overview {
                Text(overview)
                    .textStyle(.body)
                    .foregroundStyle(theme.colors.text.opacity(0.7))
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
    let index: Int
    let count: Int
    let size: CarouselSize
    @Environment(\.theme) private var theme

    private static let tickWidth: CGFloat = 2
    private static let currentTick: CGFloat = 22
    private static let majorTick: CGFloat = 12
    private static let minorTick: CGFloat = 7
    private static let majorEvery = 3

    var body: some View {
        VStack(alignment: .trailing, spacing: 8) {
            Text(HomePicksKt.pickPosition(index: Int32(index), count: Int32(count)))
                .textStyle(.caption)
                .tracking(1.1)
                .monospacedDigit()
                .foregroundStyle(theme.colors.muted)
            HStack(alignment: .bottom, spacing: 0) {
                ForEach(0..<count, id: \.self) { tick in
                    if tick > 0 { Spacer(minLength: 0) }
                    Capsule()
                        .fill(tick == index ? theme.colors.accentBright : theme.colors.text.opacity(0.35))
                        .frame(width: Self.tickWidth, height: height(tick))
                        .shadow(color: tick == index ? theme.colors.accentBright : .clear, radius: 5)
                }
            }
            .frame(width: size.dialWidth, height: Self.currentTick)
        }
        .padding(.bottom, 4)
    }

    private func height(_ tick: Int) -> CGFloat {
        if tick == index { return Self.currentTick }
        return tick % Self.majorEvery == 0 ? Self.majorTick : Self.minorTick
    }
}
