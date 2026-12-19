import MediaPlayer
import Shared
import SwiftUI
import UIKit

enum ScreenSide {
    case leading, trailing

    var adjustsBrightness: Bool { self == .trailing }
}

struct PlayerGestureHandlers {
    var onTap: () -> Void
    var onDoubleTap: (ScreenSide) -> Void
    var onHold: (Bool) -> Void
    var onSwipe: (SwipeAxis, SwipePhase) -> Void
    var onPinch: (Bool) -> Void
    var onZoom: (PinchChange, CGSize) -> Void
    var onZoomEnd: () -> Void
}

enum SwipeAxis: Equatable {
    case vertical(ScreenSide), horizontal
}

enum SwipePhase {
    case began, changed(Double), ended
}

struct PlayerGestureOptions: Equatable {
    var isLocked = false
    var doubleTapSkips = true
    var holdSpeeds = true
    var swipeAdjusts = true
    var swipeSeeks = true
    var freeZoom = false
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
                    including: options.isLocked || !options.doubleTapSkips ? .subviews : .all
                )
                .onTapGesture(perform: handlers.onTap)
        }
    }
}

private struct PlayerGestureLayer: UIViewRepresentable {
    let options: PlayerGestureOptions
    let handlers: PlayerGestureHandlers

    func makeCoordinator() -> Coordinator {
        Coordinator(handlers: handlers)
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
        var options = PlayerGestureOptions() {
            didSet { applyOptions() }
        }
        private let hold = UILongPressGestureRecognizer()
        private let pan = UIPanGestureRecognizer()
        private let pinch = UIPinchGestureRecognizer()
        private var swipeAxis = SwipeAxis.horizontal
        private var pinchLocation = CGPoint.zero

        init(handlers: PlayerGestureHandlers) {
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
            hold.isEnabled = !options.isLocked && options.holdSpeeds
            pan.isEnabled = !options.isLocked && (options.swipeAdjusts || options.swipeSeeks)
            pinch.isEnabled = !options.isLocked
        }

        func gestureRecognizerShouldBegin(_ recognizer: UIGestureRecognizer) -> Bool {
            guard let view = recognizer.view else { return true }
            if recognizer === pan {
                return isSideways(pan, in: view) ? options.swipeSeeks : options.swipeAdjusts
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
            guard let view = recognizer.view else { return }
            switch recognizer.state {
            case .began:
                swipeAxis = axis(of: recognizer, in: view)
                handlers.onSwipe(swipeAxis, .began)
            case .changed:
                handlers.onSwipe(swipeAxis, .changed(travel(of: recognizer, in: view)))
            default:
                handlers.onSwipe(swipeAxis, .ended)
            }
        }

        @objc private func pinched(_ recognizer: UIPinchGestureRecognizer) {
            if options.freeZoom {
                zoomed(recognizer)
            } else if recognizer.state == .ended, abs(recognizer.scale - 1) > 0.1 {
                handlers.onPinch(recognizer.scale > 1)
            }
        }

        private func zoomed(_ recognizer: UIPinchGestureRecognizer) {
            guard let view = recognizer.view else { return }
            let location = recognizer.location(in: view)
            switch recognizer.state {
            case .began:
                pinchLocation = location
            case .changed where recognizer.numberOfTouches == 2:
                handlers.onZoom(pinchChange(recognizer, at: location, in: view), view.bounds.size)
                recognizer.scale = 1
                pinchLocation = location
            case .changed:
                pinchLocation = location
            default:
                handlers.onZoomEnd()
            }
        }

        private func pinchChange(_ recognizer: UIPinchGestureRecognizer, at location: CGPoint, in view: UIView) -> PinchChange {
            PinchChange(
                factor: recognizer.scale,
                focusX: location.x - view.bounds.midX,
                focusY: location.y - view.bounds.midY,
                panX: location.x - pinchLocation.x,
                panY: location.y - pinchLocation.y
            )
        }

        private func axis(of recognizer: UIPanGestureRecognizer, in view: UIView) -> SwipeAxis {
            isSideways(recognizer, in: view) ? .horizontal : .vertical(side(of: recognizer, in: view))
        }

        private func isSideways(_ recognizer: UIPanGestureRecognizer, in view: UIView) -> Bool {
            let translation = recognizer.translation(in: view)
            let movement = translation == .zero ? recognizer.velocity(in: view) : translation
            return SwipeSeek.shared.isSideways(dx: movement.x, dy: movement.y)
        }

        private func travel(of recognizer: UIPanGestureRecognizer, in view: UIView) -> Double {
            let translation = recognizer.translation(in: view)
            switch swipeAxis {
            case .vertical: return -translation.y / (view.bounds.height * Self.swipeTravel)
            case .horizontal: return translation.x / view.bounds.width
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

    private let volumeView = MPVolumeView(frame: CGRect(x: -100, y: -100, width: 1, height: 1))
    private let haptics = SteppedHaptics(step: hapticStep)
    private var startValue = 0.0
    private var originalBrightness: CGFloat?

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
        let level = min(max(value, 0), 1)
        set(side, level)
        haptics.play(at: level, isAtEdge: level <= 0 || level >= 1)
        return level
    }

    func restoreBrightness() {
        guard let originalBrightness, let screen else { return }
        screen.brightness = originalBrightness
    }

    private func value(_ side: ScreenSide) -> Double {
        side.adjustsBrightness ? Double(screen?.brightness ?? 0.5) : Double(AVAudioSession.sharedInstance().outputVolume)
    }

    private func set(_ side: ScreenSide, _ level: Double) {
        if side.adjustsBrightness {
            if originalBrightness == nil { originalBrightness = screen?.brightness }
            screen?.brightness = CGFloat(level)
        } else {
            volumeSlider?.value = Float(level)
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
