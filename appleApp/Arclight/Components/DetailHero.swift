import SwiftUI

struct DetailHero: View {
    private static var screenShare: CGFloat { 0.6 }

    let imageUrl: String?
    let showsWholeImage: Bool

    var body: some View {
        artwork
            .containerRelativeFrame(.vertical) { height, _ in height * Self.screenShare }
            .frame(maxWidth: .infinity)
            .clipped()
            .mask(fade)
            .accessibilityHidden(true)
            .allowsHitTesting(false)
    }

    @ViewBuilder private var artwork: some View {
        if showsWholeImage {
            RemoteImage(url: imageUrl)
                .blur(radius: backdropBlurRadius, opaque: true)
                .overlay { RemoteImage(url: imageUrl, contentMode: .fit) }
        } else {
            RemoteImage(url: imageUrl, resolvesFromStatic: true)
        }
    }

    private var fade: some View {
        LinearGradient(stops: [.init(color: .black, location: 0.55), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom)
    }
}

struct DetailHeroScroll<Content: View, Buttons: View>: View {
    private static var overlap: CGFloat { 40 }

    let imageUrl: String?
    var showsWholeImage = false
    @ViewBuilder let content: Content
    @ViewBuilder let buttons: Buttons

    var body: some View {
        ZStack(alignment: .top) {
            ScrollView {
                VStack(spacing: 0) {
                    DetailHero(imageUrl: imageUrl, showsWholeImage: showsWholeImage)
                    content.padding(.top, -Self.overlap)
                }
                .locksTopBounce()
            }
            .ignoresSafeArea(edges: .top)
            buttons.padding(.horizontal, Space.l)
        }
    }
}
