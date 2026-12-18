import SwiftUI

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

nonisolated private let markSize: CGFloat = 18
nonisolated private let imdbHeight: CGFloat = 16
