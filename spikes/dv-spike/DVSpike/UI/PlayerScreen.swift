import SwiftUI

struct PlayerScreen: View {
    let selection: PlaybackSelection

    @StateObject private var engine = PlayerEngine()
    @State private var showsDiagnostics = true
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack {
            Color.black.ignoresSafeArea()
            VideoLayerView(layer: engine.displayLayer).ignoresSafeArea()
            if showsDiagnostics {
                DiagnosticsOverlay(diagnostics: engine.diagnostics, error: engine.errorMessage)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                    .padding()
            }
            controls.frame(maxHeight: .infinity, alignment: .bottom).padding()
        }
        .onAppear(perform: start)
        .onDisappear(perform: stop)
        .persistentSystemOverlays(.hidden)
    }

    private var controls: some View {
        VStack {
            Slider(value: Binding(get: { engine.currentTime }, set: { engine.seek(to: $0) }), in: 0...max(engine.duration, 1))
            HStack(spacing: 20) {
                iconButton("xmark") { dismiss() }
                Spacer()
                iconButton("gobackward.10") { engine.seek(to: engine.currentTime - 10) }
                iconButton(engine.isPlaying ? "pause.fill" : "play.fill") { engine.togglePlayback() }
                iconButton("goforward.10") { engine.seek(to: engine.currentTime + 10) }
                Spacer()
                Text(timeLabel).monospacedDigit().font(.caption).fixedSize()
                iconButton("info.circle") { showsDiagnostics.toggle() }
            }
        }
        .padding(12)
        .background(.ultraThinMaterial, in: RoundedRectangle(cornerRadius: 12))
    }

    private func iconButton(_ symbol: String, action: @escaping () -> Void) -> some View {
        Button(action: action) { Image(systemName: symbol).font(.title3) }
    }

    private var timeLabel: String {
        String(format: "%.1f / %.1f", engine.currentTime, engine.duration)
    }

    private func start() {
        UIApplication.shared.isIdleTimerDisabled = true
        if selection.isSecurityScoped { _ = selection.url.startAccessingSecurityScopedResource() }
        engine.open(selection.url, forceBaseLayer: selection.forceBaseLayer)
        if selection.runsSeekTest { scheduleSeekTest() }
    }

    private func scheduleSeekTest() {
        let seeks: [(after: Double, to: Double)] = [(6, 20), (10, 3), (14, 27.5), (17, 12)]
        for seek in seeks {
            DispatchQueue.main.asyncAfter(deadline: .now() + seek.after) { engine.seek(to: seek.to) }
        }
    }

    private func stop() {
        engine.close()
        UIApplication.shared.isIdleTimerDisabled = false
        if selection.isSecurityScoped { selection.url.stopAccessingSecurityScopedResource() }
    }
}
