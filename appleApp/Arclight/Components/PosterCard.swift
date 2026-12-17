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
    @Environment(\.theme) private var theme

    var body: some View {
        if imageUrl == nil, !collageUrls.isEmpty {
            Color.clear
                .aspectRatio(PosterFan.aspectRatio, contentMode: .fit)
                .overlay { PosterFan(urls: collageUrls).environment(\.itemMenuSourceID, nil) }
                .itemMenuArtwork(imageUrl: nil, collageUrls: collageUrls, ratio: PosterFan.aspectRatio, radius: radius)
        } else {
            Rectangle()
                .fill(theme.colors.raised)
                .aspectRatio(aspectRatio, contentMode: .fit)
                .overlay { RemoteImage(url: imageUrl) }
                .clipShape(.rect(cornerRadius: radius))
                .shadow(color: theme.colors.shadow, radius: 10, y: 8)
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

private struct RemoteImage: View {
    let url: String?
    @State private var loaded: UIImage?

    var body: some View {
        Color.clear
            .overlay {
                if let image = loaded ?? cached {
                    Image(uiImage: image).resizable().scaledToFill()
                }
            }
            .task(id: url) { await load() }
    }

    private var cached: UIImage? { url.flatMap(ImageMemoryCache.shared.image(for:)) }

    private func load() async {
        guard cached == nil, let url, let address = URL(string: url),
              let (data, _) = try? await URLSession.shared.data(from: address),
              let image = UIImage(data: data) else { return }
        let prepared = await image.byPreparingForDisplay() ?? image
        ImageMemoryCache.shared.store(prepared, for: url)
        loaded = prepared
    }
}

private final class ImageMemoryCache {
    static let shared = ImageMemoryCache()

    private let cache: NSCache<NSString, UIImage> = {
        let cache = NSCache<NSString, UIImage>()
        cache.countLimit = 400
        return cache
    }()

    func image(for url: String) -> UIImage? { cache.object(forKey: url as NSString) }

    func store(_ image: UIImage, for url: String) { cache.setObject(image, forKey: url as NSString) }
}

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
