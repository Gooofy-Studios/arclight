import ArclightPlayer
import SwiftUI

struct PlayerControls<Engine: PlaybackEngine>: View {
    private static var skipSeconds: Double { 10 }

    @ObservedObject var engine: Engine
    let onInteract: () -> Void
    @State private var scrubTime: Double?

    var body: some View {
        ZStack {
            Color.black.opacity(0.4).ignoresSafeArea()
            center
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .ignoresSafeArea()
            timeline
                .frame(maxHeight: .infinity, alignment: .bottom)
                .padding()
        }
        .foregroundStyle(.white)
        .environment(\.colorScheme, .dark)
    }

    @ViewBuilder private var center: some View {
        if engine.isLoading {
            ProgressView().controlSize(.large)
        } else {
            transport
        }
    }

    private var transport: some View {
        HStack(spacing: 56) {
            controlButton("gobackward.10", size: 32) { engine.seek(to: engine.currentTime - Self.skipSeconds) }
            controlButton(engine.isPlaying ? "pause.fill" : "play.fill", size: 48) { engine.togglePlayback() }
            controlButton("goforward.10", size: 32) { engine.seek(to: engine.currentTime + Self.skipSeconds) }
        }
    }

    private var timeline: some View {
        VStack(spacing: 4) {
            Slider(value: scrubBinding, in: 0...max(engine.duration, 1), onEditingChanged: finishScrub)
                .tint(.white)
                .disabled(engine.isLoading)
            HStack {
                Text(Self.timestamp(displayedTime))
                Spacer()
                Text("-" + Self.timestamp(max(engine.duration - displayedTime, 0)))
            }
            .font(.caption.monospacedDigit())
        }
    }

    private var displayedTime: Double {
        scrubTime ?? engine.currentTime
    }

    private var scrubBinding: Binding<Double> {
        Binding(get: { displayedTime }, set: { scrubTime = $0; onInteract() })
    }

    private func finishScrub(_ isEditing: Bool) {
        onInteract()
        guard !isEditing, let scrubTime else { return }
        engine.seek(to: scrubTime)
        self.scrubTime = nil
    }

    private func controlButton(_ symbol: String, size: CGFloat, action: @escaping () -> Void) -> some View {
        Button {
            action()
            onInteract()
        } label: {
            Image(systemName: symbol).font(.system(size: size))
        }
    }

    private static func timestamp(_ seconds: Double) -> String {
        let pattern: Duration.TimeFormatStyle.Pattern = seconds >= 3600 ? .hourMinuteSecond : .minuteSecond
        return Duration.seconds(seconds).formatted(.time(pattern: pattern))
    }
}
