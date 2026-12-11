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
            case .ready(let ready): PlanView(plan: ready.plan)
            }
        }
        .toolbar(.hidden, for: .tabBar)
    }
}

private struct PlanView: View {
    let plan: PlaybackPlan

    var body: some View {
        if plan.method == .directPlay, let endpoint = plan.endpoint, let url = URL(string: endpoint.url) {
            EngineView(input: .http(url, headers: endpoint.headers), startAt: plan.startSeconds)
        } else {
            Text("Can't play this file yet: \(plan.reasons.map { "\($0)" }.joined(separator: ", "))")
        }
    }
}

private struct EngineView: View {
    let input: MediaInput
    let startAt: Double
    @StateObject private var engine = PlayerEngine()
    @State private var showsDiagnostics = false

    var body: some View {
        ZStack(alignment: .topLeading) {
            PlayerVideoView(engine: engine).ignoresSafeArea()
            if showsDiagnostics || engine.errorMessage != nil {
                DiagnosticsOverlay(diagnostics: engine.diagnostics, error: engine.errorMessage).padding()
            }
        }
        .background(.black)
        .onTapGesture { engine.togglePlayback() }
        .toolbar {
            Button { showsDiagnostics.toggle() } label: { Image(systemName: "info.circle") }
        }
        .onAppear { engine.open(input, startAt: startAt) }
        .onDisappear { engine.close() }
    }
}
