import AVFoundation
import MediaPlayer
import Shared
import SwiftUI
import UIKit

enum ScreenSide {
    case leading, trailing

    static let volume = leading

    var adjustsBrightness: Bool { self == .trailing }
}

struct PlayerGestureHandlers {
    var onTap: () -> Void
    var onDoubleTap: (ScreenSide) -> Void
    var onHold: (Bool) -> Void
    var onSwipe: (SwipeZone, SwipePhase) -> Void
    var onPinch: (Bool) -> Void
    var onZoom: (Double) -> Void
    var onZoomEnd: () -> Void
}

enum SwipePhase {
    case began, changed(Double), ended
}

struct PlayerGestureOptions: Equatable {
    let isLocked: Bool
    let controls: PlayerControlSettings
}

struct PlayerGestureSurface: View {
    let options: PlayerGestureOptions
    let handlers: PlayerGestureHandlers

    var body: some View {
        GeometryReader { proxy in
            PlayerGestureLayer(options: options, handlers: handlers)
                .contentShape(.rect)
                .gesture(
                    SpatialTapGesture(count: 2).onEnded { handlers.onDoubleTap($0.location.x < proxy.size.width / 2 ? .leading : .trailing) },
                    including: options.isLocked || !options.controls.doubleTapSkips ? .subviews : .all
                )
                .onTapGesture(perform: handlers.onTap)
        }
    }
}

private struct PlayerGestureLayer: UIViewRepresentable {
    let options: PlayerGestureOptions
    let handlers: PlayerGestureHandlers

    func makeCoordinator() -> Coordinator {
        Coordinator(options: options, handlers: handlers)
    }

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.backgroundColor = .clear
        context.coordinator.install(on: view)
        return view
    }

    func updateUIView(_ view: UIView, context: Context) {
        context.coordinator.handlers = handlers
        context.coordinator.options = options
    }

    @MainActor
    final class Coordinator: NSObject, UIGestureRecognizerDelegate {
        private static var holdDuration: TimeInterval { 0.4 }
        private static var swipeTravel: CGFloat { 0.35 }

        var handlers: PlayerGestureHandlers
        var options: PlayerGestureOptions {
            didSet { applyOptions() }
        }
        private let hold = UILongPressGestureRecognizer()
        private let pan = UIPanGestureRecognizer()
        private let pinch = UIPinchGestureRecognizer()
        private var swipeZone: SwipeZone?
        private var pinchStart = Date.distantPast
        private var isZooming = false

        init(options: PlayerGestureOptions, handlers: PlayerGestureHandlers) {
            self.options = options
            self.handlers = handlers
        }

        func install(on view: UIView) {
            hold.minimumPressDuration = Self.holdDuration
            pan.maximumNumberOfTouches = 1
            hold.addTarget(self, action: #selector(held))
            pan.addTarget(self, action: #selector(panned))
            pinch.addTarget(self, action: #selector(pinched))
            [hold, pan, pinch].forEach {
                $0.delegate = self
                view.addGestureRecognizer($0)
            }
            applyOptions()
        }

        private func applyOptions() {
            hold.isEnabled = !options.isLocked && options.controls.holdSpeed.rate != nil
            pan.isEnabled = !options.isLocked
            pinch.isEnabled = !options.isLocked
        }

        func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
            guard let view = recognizer.view else { return true }
            if recognizer === pan {
                swipeZone = zone(of: pan, in: view)
                return swipeZone != nil
            }
            if recognizer === hold {
                return side(of: recognizer, in: view) == .trailing
            }
            return true
        }

        @objc private func held(_ recognizer: UILongPressGestureRecognizer) {
            switch recognizer.state {
            case .began: handlers.onHold(true)
            case .ended, .cancelled, .failed: handlers.onHold(false)
            default: break
            }
        }

        @objc private func panned(_ recognizer: UIPanGestureRecognizer) {
            guard let view = recognizer.view, let swipeZone else { return }
            switch recognizer.state {
            case .began:
                handlers.onSwipe(swipeZone, .began)
            case .changed:
                handlers.onSwipe(swipeZone, .changed(travel(of: recognizer, along: swipeZone, in: view)))
            default:
                handlers.onSwipe(swipeZone, .ended)
            }
        }

        @objc private func pinched(_ recognizer: UIPinchGestureRecognizer) {
            switch recognizer.state {
            case .began:
                pinchStart = .now
                isZooming = false
            case .changed:
                zoomIfHeld(recognizer)
            case .ended where !isZooming:
                if abs(recognizer.scale - 1) > VideoZoom.companion.PINCH_THRESHOLD { handlers.onPinch(recognizer.scale > 1) }
            default:
                if isZooming { handlers.onZoomEnd() }
            }
        }

        private func zoomIfHeld(_ recognizer: UIPinchGestureRecognizer) {
            let quickPinch = Double(VideoZoom.companion.QUICK_PINCH_MILLIS) / 1000
            guard isZooming || Date.now.timeIntervalSince(pinchStart) > quickPinch else { return }
            isZooming = true
            handlers.onZoom(recognizer.scale)
            recognizer.scale = 1
        }

        private func zone(of recognizer: UIPanGestureRecognizer, in view: UIView) -> SwipeZone? {
            let translation = recognizer.translation(in: view)
            let movement = translation == .zero ? recognizer.velocity(in: view) : translation
            let start = recognizer.location(in: view).x - translation.x
            return SwipeZone.companion.of(startFraction: start / view.bounds.width, dx: movement.x, dy: movement.y, controls: options.controls)
        }

        private func travel(of recognizer: UIPanGestureRecognizer, along zone: SwipeZone, in view: UIView) -> Double {
            let translation = recognizer.translation(in: view)
            switch zone {
            case .seek: return translation.x / view.bounds.width
            case .volume, .brightness: return -translation.y / (view.bounds.height * Self.swipeTravel)
            }
        }

        private func side(of recognizer: UIGestureRecognizer, in view: UIView) -> ScreenSide {
            recognizer.location(in: view).x < view.bounds.midX ? .leading : .trailing
        }
    }
}

@MainActor
final class SystemLevels {
    private static var hapticStep: Double { 0.1 }

    private static var fullVolume: Double { 1 }
    private static var boostedVolume: Double { 2 }
    private static var unmutedVolume: Double { 0.5 }
    private static var systemVolumeDelay: TimeInterval { 1 }
    private static var echoTolerance: Double { 0.04 }

    private let volumeView = MPVolumeView(frame: CGRect(x: -100, y: -100, width: 1, height: 1))
    private let haptics = SteppedHaptics(step: hapticStep)
    private var startValue = 0.0
    private var originalBrightness: CGFloat?
    private var mutedVolume: Double?
    private var recentVolume: (level: Double, setAt: Date)?
    private var allowsBoost = false
    private var onBoost: (Double) -> Void = { _ in }
    private(set) var boost = fullVolume
    private(set) var followedVolume: Double?
    private var ownVolume: Double?

    var volumeHost: UIView { volumeView }

    init() {
        volumeView.alpha = 0.0001
    }

    func begin(_ side: ScreenSide) -> Double {
        startValue = value(side)
        haptics.begin(at: startValue)
        return startValue
    }

    func adjust(_ side: ScreenSide, by delta: Double) -> Double {
        setLevel(side, to: startValue + delta)
    }

    func setLevel(_ side: ScreenSide, to value: Double) -> Double {
        let level = min(max(value, 0), limit(side))
        set(side, level)
        haptics.play(at: level, isAtEdge: level <= 0 || level >= Self.fullVolume)
        return level
    }

    func step(_ side: ScreenSide, by delta: Double) -> Double {
        _ = begin(side)
        return adjust(side, by: delta)
    }

    func toggleMute() -> Double {
        let current = begin(.volume)
        if current > 0 {
            mutedVolume = current
            return setLevel(.volume, to: 0)
        }
        return setLevel(.volume, to: mutedVolume ?? Self.unmutedVolume)
    }

    func limit(_ side: ScreenSide) -> Double {
        allowsBoost && !side.adjustsBrightness ? Self.boostedVolume : Self.fullVolume
    }

    func allowBoost(_ allows: Bool, onBoost: @escaping (Double) -> Void) {
        allowsBoost = allows
        self.onBoost = onBoost
        setBoost(Self.fullVolume)
    }

    func restoreBrightness() {
        guard let originalBrightness, let screen else { return }
        screen.brightness = originalBrightness
    }

    func hardwareVolumes() -> AsyncStream<Double> {
        AsyncStream(bufferingPolicy: .bufferingNewest(1)) { continuation in
            let observation = AVAudioSession.sharedInstance().observe(\.outputVolume, options: .new) { _, change in
                if let volume = change.newValue { continuation.yield(Double(volume)) }
            }
            continuation.onTermination = { _ in observation.invalidate() }
        }
    }

    func follow(_ volume: Double) {
        if ownVolume == nil { ownVolume = systemVolume }
        followedVolume = volume
        if !isEcho(systemVolume) { volumeSlider?.value = Float(volume) }
    }

    func stopFollowing() {
        followedVolume = nil
        if let ownVolume { _ = setLevel(.volume, to: ownVolume) }
        ownVolume = nil
    }

    func isEcho(_ volume: Double) -> Bool {
        followedVolume.map { abs(volume - $0) <= Self.echoTolerance } ?? false
    }

    var isChangingVolume: Bool { currentRecentVolume != nil }

    private func value(_ side: ScreenSide) -> Double {
        side.adjustsBrightness ? Double(screen?.brightness ?? 0.5) : volume
    }

    var volume: Double {
        if let currentRecentVolume { return currentRecentVolume }
        let system = systemVolume
        if system < Self.fullVolume { setBoost(Self.fullVolume) }
        return system < Self.fullVolume ? system : boost
    }

    private var systemVolume: Double { Double(AVAudioSession.sharedInstance().outputVolume) }

    private var currentRecentVolume: Double? {
        guard let recentVolume, Date.now.timeIntervalSince(recentVolume.setAt) < Self.systemVolumeDelay else { return nil }
        return recentVolume.level
    }

    private func setBoost(_ gain: Double) {
        guard gain != boost else { return }
        boost = gain
        onBoost(gain)
    }

    private func set(_ side: ScreenSide, _ level: Double) {
        if side.adjustsBrightness {
            if originalBrightness == nil { originalBrightness = screen?.brightness }
            screen?.brightness = CGFloat(level)
        } else {
            volumeSlider?.value = Float(min(level, Self.fullVolume))
            setBoost(max(level, Self.fullVolume))
            recentVolume = (level, .now)
        }
    }

    private var volumeSlider: UISlider? {
        volumeView.subviews.lazy.compactMap { $0 as? UISlider }.first
    }

    private var screen: UIScreen? {
        UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.screen }.first
    }
}

@MainActor
final class SteppedHaptics {
    private let step: Double
    private let tick = UIImpactFeedbackGenerator(style: .light)
    private let edge = UIImpactFeedbackGenerator(style: .medium)
    private var lastIndex = 0

    init(step: Double) {
        self.step = step
    }

    func begin(at value: Double) {
        lastIndex = index(of: value)
        tick.prepare()
    }

    func play(at value: Double, isAtEdge: Bool) {
        let index = index(of: value)
        guard index != lastIndex else { return }
        lastIndex = index
        (isAtEdge ? edge : tick).impactOccurred()
    }

    private func index(of value: Double) -> Int {
        Int((value / step).rounded())
    }
}

struct VolumeHost: UIViewRepresentable {
    let levels: SystemLevels

    func makeUIView(context: Context) -> UIView {
        let view = UIView()
        view.addSubview(levels.volumeHost)
        view.isUserInteractionEnabled = false
        return view
    }

    func updateUIView(_ view: UIView, context: Context) {}
}
