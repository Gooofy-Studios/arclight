import SwiftUI

extension EnvironmentValues {
    @Entry var blursBackdrops = false
    @Entry var blursEpisodeBackdrops = false
    @Entry var episodesUseShowArt = true
}

struct Backdrop: View {
    let imageUrl: String?
    var height: CGFloat? = 470
    var opacity: Double = 0.7
    var fadesLeading = false
    var bottomOpacity: Double = 0
    var blurs: Bool?
    @Environment(\.blursBackdrops) private var blursByDefault

    var body: some View {
        RemoteImage(url: imageUrl)
            .frame(height: height)
            .blur(radius: blurs ?? blursByDefault ? backdropBlurRadius : 0, opaque: true)
            .clipped()
            .opacity(opacity)
            .mask { fade }
            .ignoresSafeArea()
            .allowsHitTesting(false)
    }

    private var fade: some View {
        LinearGradient(stops: [.init(color: .black, location: 0.45), .init(color: .black.opacity(bottomOpacity), location: 1)], startPoint: .top, endPoint: .bottom)
            .mask {
                if fadesLeading {
                    LinearGradient(
                        stops: [
                            .init(color: .black.opacity(0.12), location: 0),
                            .init(color: .black.opacity(0.28), location: 0.4),
                            .init(color: .black.opacity(0.5), location: 0.65),
                            .init(color: .black.opacity(0.95), location: 0.9),
                            .init(color: .black, location: 1),
                        ],
                        startPoint: .leading,
                        endPoint: .trailing
                    )
                } else {
                    Color.black
                }
            }
    }
}

let backdropBlurRadius: CGFloat = 28
