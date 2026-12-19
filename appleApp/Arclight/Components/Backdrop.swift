import SwiftUI

extension EnvironmentValues {
    @Entry var blursBackdrops = true
}

struct Backdrop: View {
    let imageUrl: String?
    var height: CGFloat? = 470
    var opacity: Double = 0.7
    var fadesLeading = false
    var fadesBottom = true
    var alwaysBlurs = false
    @Environment(\.blursBackdrops) private var blurs

    var body: some View {
        RemoteImage(url: imageUrl)
            .frame(height: height)
            .blur(radius: blurs || alwaysBlurs ? backdropBlurRadius : 0, opaque: true)
            .clipped()
            .opacity(opacity)
            .mask { fade }
            .ignoresSafeArea()
            .allowsHitTesting(false)
    }

    private var fade: some View {
        LinearGradient(stops: [.init(color: .black, location: 0.45), .init(color: fadesBottom ? .clear : .black, location: 1)], startPoint: .top, endPoint: .bottom)
            .mask {
                if fadesLeading {
                    LinearGradient(
                        stops: [
                            .init(color: .black.opacity(0.15), location: 0),
                            .init(color: .black.opacity(0.35), location: 0.36),
                            .init(color: .black.opacity(0.9), location: 0.7),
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
