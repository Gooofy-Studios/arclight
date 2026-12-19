import AVFoundation
import Shared
import SwiftUI

private let fadeStart = CMTime(value: 50, timescale: 10)
private let fadeDuration = 0.6
private let stuckVideoTimeout = 7.5
private let tallestTabletShape: CGFloat = 0.6

struct SplashOverlay: View {
    @State private var isFading = false
    @State private var isDone = !ArclightShared.shared.showsSplash()

    var body: some View {
        if !isDone {
            content
                .ignoresSafeArea()
                .opacity(isFading ? 0 : 1)
                .allowsHitTesting(!isFading)
        }
    }

    @ViewBuilder private var content: some View {
        if UIAccessibility.isReduceMotionEnabled {
            Color("SplashBackground").onAppear(perform: fadeOut)
        } else {
            GeometryReader { proxy in
                SplashVideo(asset: SplashAsset(fitting: proxy.size), onFinishing: fadeOut)
            }
        }
    }

    private func fadeOut() {
        guard !isFading else { return }
        withAnimation(.easeOut(duration: fadeDuration)) { isFading = true } completion: { isDone = true }
    }
}

private enum SplashAsset: String {
    case phone = "SplashPhone"
    case tablet = "SplashTablet"

    init(fitting size: CGSize) {
        let shape = min(size.width, size.height) / max(size.width, size.height, 1)
        self = shape > tallestTabletShape ? .tablet : .phone
    }
}

private struct SplashVideo: UIViewRepresentable {
    let asset: SplashAsset
    let onFinishing: @MainActor () -> Void

    func makeUIView(context: Context) -> SplashPlayerView {
        let view = SplashPlayerView()
        view.play(asset, onFinishing: onFinishing)
        return view
    }

    func updateUIView(_ view: SplashPlayerView, context: Context) {}
}

private final class SplashPlayerView: UIView {
    override class var layerClass: AnyClass { AVPlayerLayer.self }
    private var playerLayer: AVPlayerLayer { layer as! AVPlayerLayer }
    private var fadeObserver: Any?

    func play(_ asset: SplashAsset, onFinishing: @escaping @MainActor () -> Void) {
        backgroundColor = UIColor(named: "SplashBackground")
        guard let url = SplashVideoFile.url(for: asset) else { return onFinishing() }
        let player = AVPlayer(url: url)
        player.isMuted = !ArclightShared.shared.playsSplashSound()
        try? AVAudioSession.sharedInstance().setCategory(.ambient)
        playerLayer.videoGravity = .resizeAspectFill
        playerLayer.player = player
        fadeObserver = player.addBoundaryTimeObserver(forTimes: [NSValue(time: fadeStart)], queue: .main) {
            MainActor.assumeIsolated { onFinishing() }
        }
        DispatchQueue.main.asyncAfter(deadline: .now() + stuckVideoTimeout) { onFinishing() }
        player.play()
    }
}

private enum SplashVideoFile {
    static func url(for asset: SplashAsset) -> URL? {
        guard let data = NSDataAsset(name: asset.rawValue)?.data else { return nil }
        let file = URL.cachesDirectory.appending(path: "\(asset.rawValue)-\(data.count).mp4")
        if FileManager.default.fileExists(atPath: file.path()) { return file }
        return (try? data.write(to: file)) != nil ? file : nil
    }
}
