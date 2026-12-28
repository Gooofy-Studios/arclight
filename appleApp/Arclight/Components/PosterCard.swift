import SwiftUI

let posterRatio: CGFloat = 2 / 3

struct PosterCard: View {
    let title: String
    var isCollection = false
    let imageUrl: String?
    var collageUrls: [String] = []
    var subtitle: String?
    var aspectRatio = posterRatio
    var badge: String?
    var isWatched = false
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Artwork(imageUrl: imageUrl, collageUrls: collageUrls, aspectRatio: aspectRatio)
                .overlay(alignment: .topLeading) { if let badge { Badge(text: badge).padding(Space.xs) } }
                .overlay(alignment: .topTrailing) { if isWatched { WatchedTick().padding(7) } }
            Text(title)
                .textStyle(.bodyStrong)
                .lineLimit(isCollection ? 2 : 1)
                .multilineTextAlignment(isCollection ? .center : .leading)
                .frame(maxWidth: .infinity, alignment: isCollection ? .center : .leading)
                .padding(.top, 9)
            if let subtitle {
                Text(subtitle).textStyle(.secondary).foregroundStyle(theme.colors.muted).lineLimit(1)
            }
        }
    }
}

struct Artwork: View {
    let imageUrl: String?
    var collageUrls: [String] = []
    var aspectRatio: CGFloat = posterRatio
    var radius: CGFloat = Radius.m
    var labelsMissing = true
    @Environment(\.theme) private var theme

    var body: some View {
        if imageUrl == nil, !collageUrls.isEmpty {
            Color.clear
                .aspectRatio(PosterFan.aspectRatio, contentMode: .fit)
                .overlay { PosterFan(urls: collageUrls).environment(\.itemMenuSource, nil) }
                .itemMenuArtwork(imageUrl: nil, collageUrls: collageUrls, ratio: PosterFan.aspectRatio, radius: radius)
        } else {
            Color.clear
                .aspectRatio(aspectRatio, contentMode: .fit)
                .overlay { RemoteImage(url: imageUrl, showsPlaceholder: true, labelsMissing: labelsMissing) }
                .clipShape(.rect(cornerRadius: radius))
                .background(theme.colors.raised.shadow(.drop(color: theme.colors.shadow, radius: 10, y: 8)), in: .rect(cornerRadius: radius))
                .itemMenuArtwork(imageUrl: imageUrl, collageUrls: [], ratio: aspectRatio, radius: radius)
        }
    }
}

struct PosterFan: View {
    static let aspectRatio = FanShape.widthPerHeight

    let urls: [String]

    var body: some View {
        GeometryReader { geometry in
            let unit = min(geometry.size.height, geometry.size.width / FanShape.widthPerHeight)
            ZStack {
                switch urls.count {
                case 1:
                    poster(urls[0], height: unit * FanShape.center)
                case 2:
                    poster(urls[0], height: unit * FanShape.pair).rotationEffect(.degrees(-FanShape.tilt)).offset(x: -unit * FanShape.pairSpread)
                    poster(urls[1], height: unit * FanShape.pair).rotationEffect(.degrees(FanShape.tilt)).offset(x: unit * FanShape.pairSpread)
                default:
                    poster(urls[0], height: unit * FanShape.side).rotationEffect(.degrees(-FanShape.tilt)).offset(x: -unit * FanShape.spread, y: unit * FanShape.drop)
                    poster(urls[1], height: unit * FanShape.side).rotationEffect(.degrees(FanShape.tilt)).offset(x: unit * FanShape.spread, y: unit * FanShape.drop)
                    poster(urls[2], height: unit * FanShape.center)
                }
            }
            .frame(width: geometry.size.width, height: geometry.size.height)
        }
    }

    private func poster(_ url: String, height: CGFloat) -> some View {
        Artwork(imageUrl: url, radius: height * FanShape.radius).frame(height: height)
    }
}

enum FanShape {
    static let center: CGFloat = 0.75
    static let side: CGFloat = 0.65
    static let pair: CGFloat = 0.7
    static let pairSpread: CGFloat = 0.17
    static let spread: CGFloat = 0.273
    static let drop: CGFloat = 0.05
    static let tilt: Double = 8
    static let radius: CGFloat = 0.098
    static let widthPerHeight: CGFloat = 1.12
}

struct RemoteImage: View {
    let url: String?
    var contentMode: ContentMode = .fill
    var alignment: Alignment = .center
    var showsPlaceholder = false
    var labelsMissing = false
    @State private var loaded: LoadedImage?
    @Environment(\.displayScale) private var displayScale
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    var body: some View {
        GeometryReader { proxy in
            let maxPixelSize = pixelSize(for: proxy.size)
            Color.clear
                .overlay(alignment: alignment) {
                    if let image = cached(maxPixelSize) ?? loadedForURL {
                        Image(uiImage: image).resizable().aspectRatio(contentMode: contentMode).transition(.opacity)
                    } else if showsPlaceholder {
                        ArtworkPlaceholder(isMissing: labelsMissing && url == nil).transition(.opacity)
                    }
                }
                .task(id: "\(url ?? "")#\(maxPixelSize)") { await load(maxPixelSize) }
        }
    }

    private var loadedForURL: UIImage? {
        loaded?.url == url ? loaded?.image : nil
    }

    private func cached(_ maxPixelSize: Int) -> UIImage? {
        url.flatMap { ImageStore.shared.cached($0, maxPixelSize: maxPixelSize) }
    }

    private func load(_ maxPixelSize: Int) async {
        guard let url, maxPixelSize > 0 else { return }
        if let image = cached(maxPixelSize) {
            loaded = LoadedImage(url: url, image: image)
            return
        }
        let image = await ImageStore.shared.image(url, maxPixelSize: maxPixelSize)
        guard !Task.isCancelled else { return }
        withAnimation(showsPlaceholder && !reducesMotion ? .easeOut(duration: 0.25) : nil) {
            loaded = image.map { LoadedImage(url: url, image: $0) }
        }
    }

    private func pixelSize(for size: CGSize) -> Int {
        let longest = max(size.width, size.height) * displayScale
        return Int((longest / pixelStep).rounded(.up) * pixelStep)
    }
}

private struct LoadedImage {
    let url: String
    let image: UIImage
}

private let pixelStep: CGFloat = 200

struct WatchedTick: View {
    @Environment(\.theme) private var theme

    var body: some View {
        IconImage(.check, size: 13)
            .foregroundStyle(theme.colors.onAccent)
            .frame(width: 22, height: 22)
            .background(theme.colors.accent, in: Circle())
            .accessibilityLabel("Watched")
    }
}

private struct Badge: View {
    let text: String

    var body: some View {
        Text(text)
            .textStyle(.caption)
            .foregroundStyle(Color(red: 0.965, green: 0.863, blue: 0.682))
            .padding(.horizontal, Space.xs)
            .padding(.vertical, 3)
            .background(.black.opacity(0.6), in: Capsule())
    }
}
