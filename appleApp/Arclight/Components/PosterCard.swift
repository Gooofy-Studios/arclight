import SwiftUI

let posterRatio: CGFloat = 2 / 3

struct PosterCard: View {
    let title: String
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
            Text(title).textStyle(.bodyStrong).lineLimit(1).padding(.top, 9)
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
        Rectangle()
            .fill(theme.colors.raised)
            .aspectRatio(aspectRatio, contentMode: .fit)
            .overlay {
                if imageUrl == nil, !collageUrls.isEmpty {
                    PosterCollage(urls: collageUrls)
                } else {
                    RemoteImage(url: imageUrl)
                }
            }
            .clipShape(.rect(cornerRadius: radius))
            .shadow(color: theme.colors.shadow, radius: 10, y: 8)
    }
}

private struct PosterCollage: View {
    let urls: [String]

    var body: some View {
        VStack(spacing: 1) {
            ForEach(Array(collageRows(urls).enumerated()), id: \.offset) { _, row in
                HStack(spacing: 1) {
                    ForEach(row, id: \.self) { url in
                        Color.clear.overlay { RemoteImage(url: url) }.clipped()
                    }
                }
            }
        }
    }
}

private struct RemoteImage: View {
    let url: String?

    var body: some View {
        AsyncImage(url: url.flatMap(URL.init(string:))) { image in
            image.resizable().scaledToFill()
        } placeholder: {
            Color.clear
        }
    }
}

private func collageRows(_ urls: [String]) -> [[String]] {
    urls.count == 4 ? [Array(urls.prefix(2)), Array(urls.suffix(2))] : [urls]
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
