import SwiftUI

private struct HeroShape {
    let screenShare: CGFloat
    let contentStart: CGFloat
    let fadeStart: CGFloat
    let fadeEnd: CGFloat

    static let poster = HeroShape(screenShare: 0.66, contentStart: 0.8, fadeStart: 0.46, fadeEnd: 0.74)
    static let still = HeroShape(screenShare: 0.6, contentStart: 0.92, fadeStart: 0.55, fadeEnd: 1)

    func contentTop(in height: CGFloat) -> CGFloat { height * screenShare * contentStart }
}

private struct DetailHero: View {
    let imageUrl: String?
    let largeImageUrl: String?
    let shape: HeroShape
    let showsWholeImage: Bool
    let topShade: CGFloat
    let labelsMissing: Bool
    @Environment(\.theme) private var theme

    private static var topShadeOpacity: Double { 0.75 }

    var body: some View {
        Color.clear
            .containerRelativeFrame(.vertical) { height, _ in shape.contentTop(in: height) }
            .overlay(alignment: .top) {
                artwork
                    .containerRelativeFrame(.vertical) { height, _ in height * shape.screenShare }
                    .clipped()
                    .overlay(alignment: .top) { shade }
                    .mask(fade)
            }
            .accessibilityHidden(true)
            .allowsHitTesting(false)
    }

    @ViewBuilder private var artwork: some View {
        if showsWholeImage {
            RemoteImage(url: imageUrl)
                .blur(radius: backdropBlurRadius, opaque: true)
                .overlay { RemoteImage(url: imageUrl, contentMode: .fit) }
        } else {
            RemoteImage(url: imageUrl, alignment: .top, showsPlaceholder: true, labelsMissing: labelsMissing)
                .overlay { if let largeImageUrl { RemoteImage(url: largeImageUrl, alignment: .top) } }
        }
    }

    private var shade: some View {
        LinearGradient(colors: [theme.colors.bg.opacity(Self.topShadeOpacity), theme.colors.bg.opacity(0)], startPoint: .top, endPoint: .bottom).frame(height: topShade)
    }

    private var fade: some View {
        LinearGradient(stops: [.init(color: .black, location: shape.fadeStart), .init(color: .clear, location: shape.fadeEnd)], startPoint: .top, endPoint: .bottom)
    }
}

struct DetailHeroScroll<Content: View, Buttons: View>: View {
    let title: String
    let imageUrl: String?
    var largeImageUrl: String?
    var showsWholeImage = false
    @ViewBuilder let content: Content
    @ViewBuilder let buttons: Buttons
    @State private var isCollapsed = false
    @Environment(\.windowLayout) private var layout

    private static var topShadeDepth: CGFloat { 40 }

    private var shape: HeroShape { showsWholeImage ? .still : .poster }

    var body: some View {
        let shape = shape
        let barHeight = layout.safeArea.top + Control.iconButton
        ZStack(alignment: .top) {
            ScrollView {
                VStack(spacing: 0) {
                    DetailHero(imageUrl: imageUrl, largeImageUrl: largeImageUrl, shape: shape, showsWholeImage: showsWholeImage, topShade: layout.safeArea.top + Self.topShadeDepth, labelsMissing: !title.isEmpty)
                    content
                }
                .locksTopBounce()
            }
            .onScrollGeometryChange(for: Bool.self, of: { $0.contentOffset.y > shape.contentTop(in: $0.containerSize.height) - barHeight }) { isCollapsed = $1 }
            .ignoresSafeArea(edges: .top)
            HeroBar(title: title, isCollapsed: isCollapsed) { buttons }
        }
    }
}

struct HeroBar<Buttons: View>: View {
    let title: String
    let isCollapsed: Bool
    var inset = Space.l
    @ViewBuilder let buttons: Buttons
    @Environment(\.goHome) private var goHome

    var body: some View {
        HStack { buttons }
            .overlay { if isCollapsed { barTitle } }
            .padding(.horizontal, inset)
            .background { CollapsedBarBackground().opacity(isCollapsed ? 1 : 0) }
            .animation(.easeOut(duration: 0.2), value: isCollapsed)
    }

    private var barTitle: some View {
        Text(title)
            .textStyle(.bodyStrong)
            .lineLimit(1)
            .padding(.leading, BackButtons.width(showsHome: goHome != nil) + Space.s)
            .padding(.trailing, Control.iconButton + Space.s)
            .transition(.opacity)
    }
}

private struct CollapsedBarBackground: View {
    @Environment(\.theme) private var theme

    var body: some View {
        LinearGradient(stops: [.init(color: theme.colors.bg, location: 0.75), .init(color: theme.colors.bg.opacity(0), location: 1)], startPoint: .top, endPoint: .bottom)
            .padding(.bottom, -Space.xl)
            .ignoresSafeArea(edges: .top)
            .allowsHitTesting(false)
    }
}
