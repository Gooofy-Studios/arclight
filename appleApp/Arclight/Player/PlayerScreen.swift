import ArclightPlayer
import Shared
import SwiftUI

struct PlayerScreen<Engine: PlaybackEngine, Video: View>: View {
    private static var controlsTimeout: Duration { .seconds(3) }
    private static var subtitleInsetWithControls: CGFloat { 120 }
    private static var promptInsetWithControls: CGFloat { 104 }
    private static var diagnosticsTopInset: CGFloat { 56 }
    private static var subtitleInset: CGFloat { 24 }
    private static var subtitleTopInsetWithControls: CGFloat { 72 }
    private static var seekJumpSeconds: Double { 2 }
    private static var pictureInPictureStartGrace: Duration { .milliseconds(500) }
    private static var audioOffsetSettle: Duration { .milliseconds(400) }

    @ObservedObject var engine: Engine
    let context: PlayerContext
    @ViewBuilder let video: () -> Video

    @State private var showsDiagnostics = false
    @State private var showsControls = true
    @State private var lastInteraction = Date.now
    @State private var isMenuOpen = false
    @State private var showsChapters = false
    @State private var nowPlaying: NowPlaying<Engine>?
    @State private var pictureInPicture: PictureInPicture?
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack(alignment: .topLeading) {
            video().ignoresSafeArea().allowsHitTesting(false)
            Color.clear
                .contentShape(.rect)
                .ignoresSafeArea()
                .onTapGesture { toggleControls() }
            PlayerControls(
                engine: engine,
                title: context.plan.item.title,
                subtitle: context.plan.item.year.map { "\($0)" },
                showsInfo: showsDiagnostics,
                chapters: context.chapters,
                trickplay: context.trickplay,
                onClose: { dismiss() },
                onToggleInfo: { showsDiagnostics.toggle(); lastInteraction = .now },
                onInteract: { lastInteraction = .now },
                showsChapters: $showsChapters,
                menus: { menus }
            )
            .opacity(showsControls ? 1 : 0)
            .allowsHitTesting(showsControls)
            if let prompt = context.prompt {
                PromptOverlay(prompt: prompt, actions: context.actions, onStop: { dismiss() })
                    .padding(.horizontal, Space.xl)
                    .padding(.bottom, showsControls ? Self.promptInsetWithControls : Self.subtitleInset)
            }
            SubtitleOverlay(
                subtitles: context.subtitles,
                style: context.subtitleStyle,
                sync: context.sync,
                engine: engine,
                topInset: showsControls ? Self.subtitleTopInsetWithControls : Self.subtitleInset,
                bottomInset: showsControls ? Self.subtitleInsetWithControls : Self.subtitleInset
            )
            if showsDiagnostics || engine.errorMessage != nil {
                DiagnosticsPanel(rows: diagnosticRows, error: engine.errorMessage).padding().padding(.top, Self.diagnosticsTopInset)
            }
        }
        .background(.black)
        .toolbar(.hidden, for: .navigationBar)
        .statusBarHidden(!showsControls)
        .task(id: lastInteraction) { await hideControlsWhenIdle() }
        .task { await followCommands() }
        .onChange(of: lastInteraction) { context.actions.interacted() }
        .onChange(of: showsChapters) { _, isShown in menuOpenChanged(isShown) }
        .onChange(of: engine.currentTime) { old, new in
            reportProgress()
            if abs(new - old) > Self.seekJumpSeconds { nowPlaying?.update() }
        }
        .onChange(of: engine.isPlaying) {
            reportProgress()
            playbackStateChanged()
        }
        .onChange(of: engine.duration) { playbackStateChanged() }
        .task(id: context.sync.audioSeconds) { await applyAudioOffset() }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)) { _ in
            Task { await pauseUnlessInPictureInPicture() }
        }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.protectedDataWillBecomeUnavailableNotification)) { _ in
            engine.pause()
        }
        .onAppear(perform: startSystemPlayback)
        .onDisappear(perform: stopPlayback)
    }

    private var diagnosticRows: [PlaybackDiagnostics.Row] {
        var rows = engine.diagnosticRows
        let why = PlaybackDiagnostics.Row(label: "Why", value: playbackExplanation(plan: context.plan, stream: context.stream).text)
        rows.insert(why, at: min(1, rows.count))
        return rows
    }

    private func startSystemPlayback() {
        let session = NowPlaying(engine: engine, item: context.plan.item)
        session.start()
        nowPlaying = session
        pictureInPicture = PictureInPicture(source: engine.pictureInPictureSource)
    }

    private func pauseUnlessInPictureInPicture() async {
        try? await Task.sleep(for: Self.pictureInPictureStartGrace)
        if pictureInPicture?.isActive != true { engine.pause() }
    }

    private func applyAudioOffset() async {
        try? await Task.sleep(for: Self.audioOffsetSettle)
        guard !Task.isCancelled else { return }
        engine.setAudioOffset(context.sync.audioSeconds)
    }

    private func playbackStateChanged() {
        nowPlaying?.update()
        pictureInPicture?.playbackChanged()
    }

    private func stopPlayback() {
        nowPlaying?.stop()
        pictureInPicture?.stop()
        engine.close()
    }

    @ViewBuilder private var menus: some View {
        let plan = context.plan
        let stream = context.stream
        if !plan.subtitleTracks.isEmpty {
            PickerMenu.subtitles(
                tracks: plan.subtitleTracks,
                selected: context.subtitles.streamIndex?.intValue,
                sync: context.syncControl(.subtitles, title: "Subtitle sync"),
                onSelect: context.actions.selectSubtitle,
                onOpenChange: menuOpenChanged
            )
            .equatable()
        }
        if plan.audioTracks.count > 1 || engine.supportsAudioOffset {
            PickerMenu.audio(
                tracks: plan.audioTracks,
                selected: stream.audioStreamIndex?.intValue,
                convertsAudio: stream.isTranscoded,
                sync: engine.supportsAudioOffset ? context.syncControl(.audio, title: "Audio sync") : nil,
                onSelect: context.actions.selectAudio,
                onOpenChange: menuOpenChanged
            )
            .equatable()
        }
        if plan.versions.count > 1 {
            PickerMenu.version(
                options: plan.versions,
                selected: plan.selectedVersion,
                onSelect: context.actions.selectVersion,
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
    }

    private func toggleControls() {
        if showsChapters {
            showsChapters = false
        } else {
            showsControls.toggle()
        }
        lastInteraction = .now
    }

    private func followCommands() async {
        for await command in context.commands {
            switch onEnum(of: command) {
            case .seek(let seek): engine.seek(to: seek.seconds)
            case .pause: engine.pause()
            }
        }
    }

    private func menuOpenChanged(_ isOpen: Bool) {
        isMenuOpen = isOpen
        lastInteraction = .now
    }

    private func hideControlsWhenIdle() async {
        try? await Task.sleep(for: Self.controlsTimeout)
        guard !Task.isCancelled, engine.isPlaying, !isMenuOpen else { return }
        showsControls = false
    }

    private func reportProgress() {
        context.actions.progress(engine.currentTime, engine.isPlaying)
    }
}
