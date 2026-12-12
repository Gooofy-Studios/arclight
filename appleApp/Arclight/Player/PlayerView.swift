import ArclightPlayer
import Shared
import SwiftUI

struct PlayerView: View {
    let sourceId: String
    let itemId: String

    var body: some View {
        WithViewModel(make: {
            ViewModelStore(ArclightShared.shared.playerViewModel(sourceId: sourceId, itemId: itemId, capabilities: .current), state: \.state)
        }) { store in
            switch onEnum(of: store.state) {
            case .preparing: ProgressView()
            case .failed(let failed): Text(failed.error.userMessage)
            case .ready(let ready):
                PlanView(plan: ready.plan) { position, isPlaying in
                    store.viewModel.onAction(action: PlayerActionProgressed(positionSeconds: position, isPlaying: isPlaying))
                }
            }
        }
        .toolbar(.hidden, for: .tabBar)
    }
}

private struct PlanView: View {
    let plan: PlaybackPlan
    let onProgress: (Double, Bool) -> Void

    var body: some View {
        if plan.method == .directPlay, let endpoint = plan.endpoint, let url = URL(string: endpoint.url) {
            EngineView(
                input: .http(url, headers: endpoint.headers),
                startAt: plan.startSeconds,
                audioTracks: plan.audioTracks,
                audioStreamIndex: plan.audioStreamIndex?.intValue,
                onProgress: onProgress
            )
        } else {
            Text("Can't play this file yet: \(plan.reasons.map { "\($0)" }.joined(separator: ", "))")
        }
    }
}

private struct EngineView: View {
    let input: MediaInput
    let startAt: Double
    let audioTracks: [AudioTrack]
    let audioStreamIndex: Int?
    let onProgress: (Double, Bool) -> Void
    private static let controlsTimeout = Duration.seconds(3)

    @StateObject private var engine = PlayerEngine()
    @State private var showsDiagnostics = false
    @State private var showsControls = true
    @State private var lastInteraction = Date.now

    var body: some View {
        ZStack(alignment: .topLeading) {
            PlayerVideoView(engine: engine).ignoresSafeArea()
            if showsControls {
                PlayerControls(engine: engine, onInteract: { lastInteraction = .now })
                    .transition(.opacity)
            }
            if showsDiagnostics || engine.errorMessage != nil {
                DiagnosticsOverlay(diagnostics: engine.diagnostics, error: engine.errorMessage).padding()
            }
        }
        .background(.black)
        .contentShape(.rect)
        .onTapGesture { toggleControls() }
        .toolbar(showsControls ? .visible : .hidden, for: .navigationBar)
        .statusBarHidden(!showsControls)
        .toolbar {
            if audioTracks.count > 1 {
                AudioTrackMenu(tracks: audioTracks, selectedIndex: engine.audioStreamIndex, onSelect: engine.selectAudioTrack)
            }
            Button { showsDiagnostics.toggle() } label: { Image(systemName: "info.circle") }
        }
        .task(id: lastInteraction) { await hideControlsWhenIdle() }
        .onChange(of: engine.currentTime) { reportProgress() }
        .onChange(of: engine.isPlaying) { reportProgress() }
        .onAppear { engine.open(input, startAt: startAt, audioStreamIndex: audioStreamIndex) }
        .onDisappear { engine.close() }
    }

    private func toggleControls() {
        withAnimation { showsControls.toggle() }
        lastInteraction = .now
    }

    private func hideControlsWhenIdle() async {
        try? await Task.sleep(for: Self.controlsTimeout)
        guard !Task.isCancelled, engine.isPlaying else { return }
        withAnimation { showsControls = false }
    }

    private func reportProgress() {
        onProgress(engine.currentTime, engine.isPlaying)
    }
}
