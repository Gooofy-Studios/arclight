import SwiftUI

struct Rating<Mark: View>: View {
    let name: String
    let score: String
    var spacing: CGFloat = 4
    @ViewBuilder let mark: Mark

    var body: some View {
        HStack(spacing: spacing) {
            mark
            Text(score)
        }
        .accessibilityElement(children: .combine)
        .accessibilityLabel("\(name) \(score)")
    }
}

struct ServerRating: View {
    let score: String
    @Environment(\.theme) private var theme

    var body: some View {
        Rating(name: "Rating", score: score) {
            IconImage(.star, size: starSize).foregroundStyle(theme.colors.accent)
        }
    }
}

struct ImdbMark: View {
    var body: some View {
        Image("imdbLogo")
            .resizable()
            .scaledToFit()
            .frame(height: imdbHeight)
            .accessibilityHidden(true)
    }
}

struct TomatoMark: View {
    let isFresh: Bool

    var body: some View {
        Image(isFresh ? "tomatoFresh" : "tomatoRotten")
            .resizable()
            .scaledToFit()
            .frame(width: markSize, height: markSize)
            .accessibilityHidden(true)
    }
}

struct PopcornMark: View {
    let isFresh: Bool

    var body: some View {
        Image(isFresh ? "popcornFresh" : "popcornSpilled")
            .resizable()
            .scaledToFit()
            .frame(width: markSize, height: markSize)
            .accessibilityHidden(true)
    }
}

nonisolated private let markSize: CGFloat = 18
nonisolated private let starSize: CGFloat = 16
nonisolated private let imdbHeight: CGFloat = 16
