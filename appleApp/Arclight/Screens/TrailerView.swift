import SwiftUI
import WebKit

private let rotationDuration = Duration.milliseconds(400)

struct TrailerVideo: Identifiable {
    let id: String
}

struct TrailerView: View {
    let video: TrailerVideo
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack(alignment: .topLeading) {
            Color.black.ignoresSafeArea()
            YouTubePlayer(videoId: video.id)
                .aspectRatio(16 / 9, contentMode: .fit)
                .frame(maxWidth: .infinity, maxHeight: .infinity)
            CircleButton(icon: .x, label: "Close", action: close).padding(Space.l)
        }
        .onAppear { if isPhone { PlayerOrientation.lock(.landscape) } }
        .onDisappear { if isPhone { PlayerOrientation.unlock() } }
    }

    private var isPhone: Bool { UIDevice.current.userInterfaceIdiom == .phone }

    private func close() {
        guard isPhone else { return dismiss() }
        PlayerOrientation.unlock()
        Task {
            try? await Task.sleep(for: rotationDuration)
            dismiss()
        }
    }
}

private struct YouTubePlayer: UIViewRepresentable {
    let videoId: String

    func makeUIView(context: Context) -> WKWebView {
        let configuration = WKWebViewConfiguration()
        configuration.allowsInlineMediaPlayback = true
        configuration.mediaTypesRequiringUserActionForPlayback = []
        configuration.preferences.isElementFullscreenEnabled = true
        let webView = WKWebView(frame: .zero, configuration: configuration)
        webView.isOpaque = false
        webView.backgroundColor = .black
        webView.scrollView.isScrollEnabled = false
        webView.loadHTMLString(embedPage, baseURL: appOrigin)
        return webView
    }

    func updateUIView(_ webView: WKWebView, context: Context) {}

    private var appOrigin: URL? {
        URL(string: "https://\(Bundle.main.bundleIdentifier ?? "arclight")")
    }

    private var embedPage: String {
        """
        <!DOCTYPE html>
        <html><head><meta name="viewport" content="width=device-width, initial-scale=1">
        <style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>
        </head><body>
        <iframe src="https://www.youtube-nocookie.com/embed/\(videoId)?playsinline=1&autoplay=1&rel=0"
          allow="autoplay; encrypted-media; picture-in-picture; fullscreen" allowfullscreen
          referrerpolicy="strict-origin-when-cross-origin"></iframe>
        </body></html>
        """
    }
}
