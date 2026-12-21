import AVFoundation
import Shared
import SwiftUI

private let fizzleDuration = 0.7
private let wordmarkFadeIn = 0.12
private let stuckVideoTimeout = 7.5
private let longestHomeWait = 10.0
private let homeSettleTime = 0.3
private let tallestTabletShape: CGFloat = 0.6

struct WordmarkLanding: Equatable {
    let frame: CGRect
    let theme: Theme
}

@MainActor @Observable
final class SplashHandoff {
    static let shared = SplashHandoff()

    var landing: WordmarkLanding?
    private(set) var isShowing = true

    var carriesWordmark: Bool { isShowing && !UIAccessibility.isReduceMotionEnabled }

    fileprivate func finish() { isShowing = false }
}

struct SplashOverlay: View {
    @State private var isFading = false
    @State private var fizzleStart: Date?
    @State private var isDone = false
    @State private var hasFinishedPlaying = false
    @State private var isHomeReady = false

    private let animates = ArclightShared.shared.showsSplash() && !UIAccessibility.isReduceMotionEnabled

    var body: some View {
        if !isDone {
            GeometryReader { proxy in
                let asset = SplashAsset(fitting: proxy.size)
                let landing = handoff.carriesWordmark ? handoff.landing : nil
                let logo = landing.map { asset.logoFrame(in: proxy.size, landingAspect: $0.frame.width / $0.frame.height) }
                content(asset)
                    .overlay { if let logo { logoCover(logo) } }
                    .modifier(SplashFizzle(start: fizzleStart))
                if let landing, let logo {
                    flyingWordmark(to: landing, from: logo)
                }
            }
            .ignoresSafeArea()
            .overlay(alignment: .bottomTrailing) {
                if animates, isHomeReady, !isFading { SplashSkipButton(action: fadeOut).transition(.opacity) }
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
            try? await Task.sleep(for: .seconds(homeSettleTime))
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

    private var handoff: SplashHandoff { .shared }

    private func flyingWordmark(to landing: WordmarkLanding, from start: CGRect) -> some View {
        let rect = isFading ? landing.frame : start
        return ZStack {
            Wordmark(height: rect.height)
                .environment(\.theme, Theme(name: landing.theme.name, isDark: true))
                .keyframeAnimator(initialValue: 0.0, trigger: isFading) { content, opacity in
                    content.opacity(opacity)
                } keyframes: { _ in
                    LinearKeyframe(1, duration: wordmarkFadeIn)
                    LinearKeyframe(1, duration: fizzleDuration * 0.3)
                    LinearKeyframe(landing.theme.isDark ? 1 : 0, duration: fizzleDuration * 0.7)
                }
            if !landing.theme.isDark {
                Wordmark(height: rect.height)
                    .environment(\.theme, landing.theme)
                    .opacity(isFading ? 1 : 0)
            }
        }
        .position(x: rect.midX, y: rect.midY)
    }

    private func logoCover(_ logo: CGRect) -> some View {
        StaticTexture(density: 0.45, alpha: 0.5, seed: 3)
            .background(Color("SplashBackground"))
            .frame(width: logo.width * 1.3, height: logo.height * 3)
            .mask { Ellipse().blur(radius: 18) }
            .position(x: logo.midX, y: logo.midY)
            .animation(.easeOut(duration: wordmarkFadeIn)) { $0.opacity(isFading ? 1 : 0) }
            .allowsHitTesting(false)
    }

    private func fadeOut() {
        guard !isFading else { return }
        fizzleStart = .now
        withAnimation(.easeInOut(duration: fizzleDuration)) {
            isFading = true
        } completion: {
            isDone = true
            handoff.finish()
        }
    }
}

private struct SplashFizzle: ViewModifier {
    private static var solidShare: Double { 0.3 }
    private static var grainStart: Double { 0.15 }
    private static var grainSteps: Double { 8 }

    let start: Date?
    @Environment(\.accessibilityReduceMotion) private var reducesMotion

    func body(content: Content) -> some View {
        TimelineView(.animation(paused: start == nil)) { timeline in
            let progress = progress(at: timeline.date)
            if reducesMotion {
                content.opacity(1 - progress)
            } else {
                content.mask { grainMask(progress) }
            }
        }
    }

    private func grainMask(_ progress: Double) -> some View {
        ZStack {
            Color.black.opacity(Self.solidLeft(progress))
            StaticTexture(density: Self.grainLeft(progress), alpha: 1, seed: 11)
        }
    }

    private func progress(at date: Date) -> Double {
        guard let start else { return 0 }
        return min(1, date.timeIntervalSince(start) / fizzleDuration)
    }

    private static func solidLeft(_ progress: Double) -> Double {
        max(0, 1 - progress / solidShare)
    }

    private static func grainLeft(_ progress: Double) -> Double {
        let thinned = min(max((progress - grainStart) / (1 - grainStart), 0), 1)
        return ((1 - thinned) * grainSteps).rounded(.up) / grainSteps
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

    func logoFrame(in screen: CGSize, landingAspect: CGFloat) -> CGRect {
        let scale = max(screen.width / videoSize.width, screen.height / videoSize.height)
        let drawn = CGSize(width: videoSize.width * scale, height: videoSize.height * scale)
        let origin = CGPoint(x: (screen.width - drawn.width) / 2, y: (screen.height - drawn.height) / 2)
        let width = drawn.width * logoWidthShare
        let height = width / landingAspect
        let center = CGPoint(x: origin.x + drawn.width * logoCenter.x, y: origin.y + drawn.height * logoCenter.y)
        return CGRect(x: center.x - width / 2, y: center.y - height / 2, width: width, height: height)
    }

    private var videoSize: CGSize {
        switch self {
        case .phone: CGSize(width: 1290, height: 2796)
        case .tablet: CGSize(width: 2752, height: 2752)
        }
    }

    private var logoCenter: CGPoint {
        switch self {
        case .phone: CGPoint(x: 0.508, y: 0.5)
        case .tablet: CGPoint(x: 0.505, y: 0.5)
        }
    }

    private var logoWidthShare: CGFloat {
        switch self {
        case .phone: 0.787
        case .tablet: 0.49
        }
    }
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
        let fadeStart = duration - CMTime(seconds: fizzleDuration, preferredTimescale: duration.timescale)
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
