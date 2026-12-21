import AVFoundation
import Shared
import SwiftUI

private let drainDuration = 0.45
private let drainedLift: CGFloat = 0.42
private let stuckVideoTimeout = 7.5
private let longestHomeWait = 10.0
private let tallestTabletShape: CGFloat = 0.6

struct SplashOverlay: View {
    @State private var isFading = false
    @State private var isDone = false
    @State private var hasFinishedPlaying = false
    @State private var isHomeReady = false

    private let animates = ArclightShared.shared.showsSplash() && !UIAccessibility.isReduceMotionEnabled

    var body: some View {
        if !isDone {
            GeometryReader { proxy in
                content(SplashAsset(fitting: proxy.size))
                    .offset(y: isFading ? -proxy.size.height * drainedLift : 0)
                    .mask(alignment: .top) { drainMask(height: proxy.size.height) }
            }
            .ignoresSafeArea()
            .overlay(alignment: .bottomTrailing) {
                if animates, isHomeReady { SplashSkipButton(action: fadeOut).transition(.opacity) }
            }
            .animation(.easeOut, value: isHomeReady)
            .allowsHitTesting(!isFading)
            .task { await waitForHome() }
        }
    }

    private func waitForHome() async {
        let gaveUp = Task {
            guard (try? await Task.sleep(for: .seconds(longestHomeWait))) != nil else { return }
            homeIsReady()
        }
        for await ready in ArclightShared.shared.homeReadiness().isReady where ready.boolValue {
            gaveUp.cancel()
            return homeIsReady()
        }
    }

    private func homeIsReady() {
        isHomeReady = true
        if hasFinishedPlaying { fadeOut() }
    }

    private func finishPlaying() {
        hasFinishedPlaying = true
        if isHomeReady { fadeOut() }
    }

    @ViewBuilder private func content(_ asset: SplashAsset) -> some View {
        if animates {
            SplashVideo(asset: asset, onFinishing: finishPlaying)
        } else {
            SplashStill(asset: asset, onFinishing: finishPlaying)
        }
    }

    private func drainMask(height: CGFloat) -> some View {
        LinearGradient(stops: [.init(color: .black, location: 0), .init(color: .black, location: 0.75), .init(color: .clear, location: 1)], startPoint: .top, endPoint: .bottom)
            .frame(height: isFading ? 0 : height * 1.4)
    }

    private func fadeOut() {
        guard !isFading else { return }
        withAnimation(.easeIn(duration: drainDuration)) { isFading = true } completion: { isDone = true }
    }
}

private struct SplashSkipButton: View {
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Text("Skip")
                .textStyle(.button)
                .foregroundStyle(.white)
                .padding(.horizontal, Space.l)
                .frame(height: 40)
                .background(.white.opacity(0.12), in: Capsule())
                .overlay(Capsule().strokeBorder(.white.opacity(0.2)))
        }
        .buttonStyle(.plain)
        .padding(Space.l)
    }
}

private enum SplashAsset: String {
    case phone = "SplashPhone"
    case tablet = "SplashTablet"

    init(fitting size: CGSize) {
        let shape = min(size.width, size.height) / max(size.width, size.height, 1)
        self = shape > tallestTabletShape ? .tablet : .phone
    }

    var stillName: String { rawValue + "Still" }
}

private struct SplashStill: View {
    let asset: SplashAsset
    let onFinishing: () -> Void

    var body: some View {
        Color("SplashBackground")
            .overlay { Image(asset.stillName).resizable().scaledToFill() }
            .clipped()
            .onAppear(perform: onFinishing)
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
        DispatchQueue.main.asyncAfter(deadline: .now() + stuckVideoTimeout) { onFinishing() }
        player.play()
        Task { await fadeBeforeEnd(of: player, onFinishing: onFinishing) }
    }

    private func fadeBeforeEnd(of player: AVPlayer, onFinishing: @escaping @MainActor () -> Void) async {
        guard let duration = try? await player.currentItem?.asset.load(.duration) else { return }
        let fadeStart = duration - CMTime(seconds: drainDuration, preferredTimescale: duration.timescale)
        fadeObserver = player.addBoundaryTimeObserver(forTimes: [NSValue(time: fadeStart)], queue: .main) {
            MainActor.assumeIsolated { onFinishing() }
        }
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
