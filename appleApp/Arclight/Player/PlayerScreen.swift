import ArclightPlayer
import Shared
import SwiftUI

struct PlayerScreen<Engine: PlaybackEngine, Video: View>: View {
    private static var controlsTimeout: Duration { .seconds(3) }
    private static var subtitleInsetWithControls: CGFloat { 96 }
    private static var subtitleInset: CGFloat { 24 }

    @ObservedObject var engine: Engine
    let context: PlayerContext
    @ViewBuilder let video: () -> Video

    @State private var showsDiagnostics = false
    @State private var showsControls = true
    @State private var lastInteraction = Date.now
    @State private var isMenuOpen = false

    var body: some View {
        ZStack(alignment: .topLeading) {
            video().ignoresSafeArea()
            if showsControls {
                PlayerControls(engine: engine, onInteract: { lastInteraction = .now })
                    .transition(.opacity)
            }
            SubtitleOverlay(
                subtitles: context.subtitles,
                engine: engine,
                bottomInset: showsControls ? Self.subtitleInsetWithControls : Self.subtitleInset
            )
            if showsDiagnostics || engine.errorMessage != nil {
                DiagnosticsOverlay(rows: engine.diagnosticRows, error: engine.errorMessage).padding()
            }
        }
        .background(.black)
        .contentShape(.rect)
        .onTapGesture { toggleControls() }
        .toolbar(showsControls ? .visible : .hidden, for: .navigationBar)
        .statusBarHidden(!showsControls)
        .toolbar { menus }
        .task(id: lastInteraction) { await hideControlsWhenIdle() }
        .onChange(of: engine.currentTime) { reportProgress() }
        .onChange(of: engine.isPlaying) { reportProgress() }
        .onDisappear { engine.close() }
    }

    @ViewBuilder private var menus: some View {
        let plan = context.plan
        let stream = context.stream
        if !plan.subtitleTracks.isEmpty {
            PickerMenu.subtitles(
                tracks: plan.subtitleTracks,
                selected: context.subtitles.streamIndex?.intValue,
                onSelect: context.actions.selectSubtitle,
                onOpenChange: menuOpenChanged
            )
            .equatable()
        }
        if plan.audioTracks.count > 1 {
            PickerMenu.audio(
                tracks: plan.audioTracks,
                selected: stream.audioStreamIndex?.intValue,
                convertsAudio: stream.isTranscoded,
                onSelect: context.actions.selectAudio,
                onOpenChange: menuOpenChanged
            )
            .equatable()
        }
        if plan.qualities.count > 1 {
            PickerMenu.quality(
                options: plan.qualities,
                selected: stream.quality,
                onSelect: context.actions.selectQuality,
                onOpenChange: menuOpenChanged
            )
            .equatable()
        }
        Button { showsDiagnostics.toggle() } label: { Image(systemName: "info.circle") }
    }

    private func toggleControls() {
        withAnimation { showsControls.toggle() }
        lastInteraction = .now
    }

    private func menuOpenChanged(_ isOpen: Bool) {
        isMenuOpen = isOpen
        lastInteraction = .now
    }

    private func hideControlsWhenIdle() async {
        try? await Task.sleep(for: Self.controlsTimeout)
        guard !Task.isCancelled, engine.isPlaying, !isMenuOpen else { return }
        withAnimation { showsControls = false }
    }

    private func reportProgress() {
        context.actions.progress(engine.currentTime, engine.isPlaying)
    }
}
