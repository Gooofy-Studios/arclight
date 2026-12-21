import Shared
import SwiftUI

struct PersonView: View {
    let sourceId: String
    let personId: String
    let showsMediaBadges: Bool

    var body: some View {
        WithViewModel(make: { ViewModelStore(ArclightShared.shared.personViewModel(sourceId: sourceId, personId: personId), state: \.state) }) { store in
            PersonContent(state: store.state, showsMediaBadges: showsMediaBadges)
        }
        .denScreen()
    }
}

private struct PersonContent: View {
    let state: PersonState
    let showsMediaBadges: Bool
    @Environment(\.dismiss) private var dismiss
    @Environment(\.theme) private var theme

    var body: some View {
        ScrollView {
            switch onEnum(of: state) {
            case .loading:
                ProgressView().padding(.top, 160).frame(maxWidth: .infinity)
            case .failed(let failed):
                Text(failed.error.userMessage).textStyle(.body).foregroundStyle(theme.colors.muted).padding(.top, 160).frame(maxWidth: .infinity)
            case .ready(let ready):
                PersonDetails(ready: ready, showsMediaBadges: showsMediaBadges).locksTopBounce()
            }
        }
        .fadesUnderBackBar()
        .background(alignment: .top) { Backdrop(imageUrl: readyState?.person.imageUrl, alwaysBlurs: true) }
        .overlay(alignment: .topLeading) {
            CircleButton(icon: .back, label: "Back") { dismiss() }.padding(.horizontal, Space.l)
        }
    }

    private var readyState: PersonStateReady? {
        if case .ready(let ready) = onEnum(of: state) { ready } else { nil }
    }
}

private struct PersonDetails: View {
    let ready: PersonStateReady
    let showsMediaBadges: Bool
    @Environment(\.theme) private var theme

    var body: some View {
        VStack(alignment: .leading, spacing: Space.xl) {
            VStack(spacing: Space.s) {
                Artwork(imageUrl: ready.person.imageUrl, aspectRatio: 1, radius: portraitSize / 2).frame(width: portraitSize)
                Text(ready.person.name).textStyle(.largeTitle).multilineTextAlignment(.center)
                ForEach(ready.facts, id: \.self) { fact in
                    Text(fact).textStyle(.body).foregroundStyle(theme.colors.text.opacity(0.8)).multilineTextAlignment(.center)
                }
            }
            .frame(maxWidth: .infinity)
            if let overview = ready.person.overview {
                Overview(text: overview)
            }
            FilmographyRow(title: "Movies", items: ready.movies, showsMediaBadges: showsMediaBadges)
            FilmographyRow(title: "Shows", items: ready.shows, showsMediaBadges: showsMediaBadges)
        }
        .frame(maxWidth: personMaxWidth)
        .padding(.horizontal, Space.l)
        .padding(.top, 64)
        .padding(.bottom, Space.xxl)
        .frame(maxWidth: .infinity)
    }
}

private struct FilmographyRow: View {
    let title: String
    let items: [MediaItem]
    let showsMediaBadges: Bool

    var body: some View {
        if !items.isEmpty {
            VStack(alignment: .leading, spacing: Space.s) {
                SectionHeader(text: title)
                PosterStrip(items: items, inset: 0, showsMediaBadges: showsMediaBadges).scrollClipDisabled()
            }
        }
    }
}

nonisolated private let portraitSize: CGFloat = 132
nonisolated private let personMaxWidth: CGFloat = 640
