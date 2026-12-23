import ArclightPlayer
import Shared
import SwiftUI

struct PlayerScreen<Engine: PlaybackEngine, Video: View>: View {
    private static var controlsTimeout: Duration { .seconds(5) }
    private static var feedbackTimeout: Duration { .milliseconds(800) }
    private static var promptInsetWithControls: CGFloat { 112 }
    private static var seekJumpSeconds: Double { 2 }
    private static var pictureInPictureStartGrace: Duration { .milliseconds(500) }
    private static var audioOffsetSettle: Duration { .milliseconds(400) }
    private static var panelAnimation: Animation { .snappy(duration: 0.3) }
    private static var controlsFade: Double { 0.3 }

    @ObservedObject var engine: Engine
    let context: PlayerContext
    @ObservedObject var viewState: PlayerViewState
    @ViewBuilder let video: () -> Video

    @State private var showsControls = true
    @State private var lastInteraction = Date.now
    @State private var panel: PlayerPanelKind?
    @State private var showsChapters = false
    @State private var isLocked = false
    @State private var feedback: PlayerFeedback?
    @State private var feedbackShown = Date.now
    @State private var seekStart: Double?
    @State private var hasPlayed = false
    @State private var showsPauseScreen = false
    @State private var controlsOpacity = 1.0
    @State private var nowPlaying: NowPlaying<Engine>?
    @State private var pictureInPicture: PictureInPicture?
    @Environment(\.closePlayer) private var closePlayer

    var body: some View {
        GeometryReader { proxy in
            let isPortrait = proxy.size.height > proxy.size.width
            ZStack {
                video()
                    .environment(\.hidesImageSubtitles, showsPauseScreen)
                    .scaleEffect(viewState.zoom.scale)
                    .ignoresSafeArea()
                    .allowsHitTesting(false)
                if let castingLabel = context.castingLabel {
                    CastingBackdrop(item: context.plan.item).ignoresSafeArea()
                    CastingControls(engine: engine, context: context, label: castingLabel, showsChapters: showsChapters, actions: controlActions)
                    if context.device != nil {
                        volumeHost
                        feedbackView
                    }
                } else {
                    localPlayback(isPortrait: isPortrait, captionInset: captionInset(proxy))
                }
                if let prompt = context.prompt, !showsPauseScreen {
                    PromptOverlay(prompt: prompt, seconds: engine.currentTime, actions: context.actions, onStop: close)
                        .padding(.horizontal, Space.xl)
                        .padding(.bottom, showsControls || isCasting ? Self.promptInsetWithControls : SubtitleInset.resting)
                }
                if let notice = context.castNotice {
                    CastNotice(text: notice)
                }
                panelLayer(isSheet: isPortrait)
                if let choice = context.accountChoice {
                    CastAccountDialog(choice: choice, onChoose: context.actions.chooseCastAccount)
                }
                if let invitation = context.castInvitation {
                    CastInvitationDialog(invitation: invitation, onAnswer: context.actions.answerCast)
                }
                if let message = engine.errorMessage {
                    PlaybackErrorDialog(context: context, message: message, onShowVersions: { openPanel(.version) }, onClose: close)
                }
            }
            .animation(.easeInOut(duration: 0.6), value: showsPauseScreen)
            .animation(.easeInOut(duration: 0.2), value: isLocked)
        }
        .background(.black)
        .toolbar(.hidden, for: .navigationBar)
        .statusBarHidden(!isCasting)
        .persistentSystemOverlays(isCasting || showsControls ? .automatic : .hidden)
        .task(id: lastInteraction) { await hideControlsWhenIdle() }
        .task(id: feedbackShown) { await hideFeedback() }
        .task(id: pauseWatch) { await showPauseScreenWhenIdle() }
        .task(id: screenWatch) { await letScreenTurnOffWhenPaused() }
        .onChange(of: engine.isLoading) { if !engine.isLoading { hasPlayed = true } }
        .task { await followCommands() }
        .task { await showHardwareVolume() }
        .onChange(of: lastInteraction) { context.actions.interacted() }
        .onChange(of: engine.currentTime) { old, new in
            reportProgress()
            if abs(new - old) > Self.seekJumpSeconds { nowPlaying?.update() }
        }
        .onChange(of: engine.isPlaying) {
            reportProgress()
            playbackStateChanged()
        }
        .onChange(of: engine.duration) { playbackStateChanged() }
        .onChange(of: context.controls.boostsVolume, initial: true) { applyVolumeBoost() }
        .onChange(of: ObjectIdentifier(engine)) { applyVolumeBoost() }
        .onChange(of: viewState.speed, initial: true) { engine.setRate(viewState.speed) }
        .onChange(of: viewState.fit, initial: true) { engine.setVideoGravity(viewState.fit.gravity) }
        .task(id: context.sync.audioSeconds) { await applyAudioOffset() }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.didEnterBackgroundNotification)) { _ in
            Task { await pauseUnlessInPictureInPicture() }
        }
        .onReceive(NotificationCenter.default.publisher(for: UIApplication.protectedDataWillBecomeUnavailableNotification)) { _ in
            if !isCasting { engine.pause() }
        }
        .onPlayerShortcut(perform: perform)
        .onAppear(perform: startSystemPlayback)
        .onDisappear(perform: stopPlayback)
    }

    @ViewBuilder private func localPlayback(isPortrait: Bool, captionInset: CGFloat) -> some View {
        volumeHost
        PlayerGestureSurface(options: gestureOptions, handlers: gestureHandlers).ignoresSafeArea()
        if showsPauseScreen {
            PauseScreen(item: context.plan.item, position: engine.currentTime, duration: engine.duration, speed: viewState.speed) {
                engine.play()
                lastInteraction = .now
            }
            .transition(.opacity)
        }
        if showsControls, !isLocked {
            PlayerControls(
                engine: engine,
                context: context,
                isPortrait: isPortrait,
                speed: viewState.speed,
                showsChapters: showsChapters,
                actions: controlActions
            )
            .simultaneousGesture(DragGesture(minimumDistance: 0).onEnded { _ in lastInteraction = .now })
            .opacity(controlsOpacity)
        }
        if engine.isLoading {
            PlayerLoadingView(isConverted: context.stream.isTranscoded, hasStarted: hasPlayed).allowsHitTesting(false)
        }
        if isLocked, showsControls {
            LockedControls(engine: engine, onUnlock: { setLocked(false) }, onInteract: { lastInteraction = .now }).transition(.opacity)
        }
        feedbackView
        if !showsPauseScreen {
            SubtitleOverlay(
                subtitles: context.subtitles,
                style: context.subtitleStyle,
                sync: context.sync,
                engine: engine,
                bottomInset: captionInset,
                showsSample: panel == .subtitleStyle
            )
        }
    }

    private var volumeHost: some View {
        VolumeHost(levels: viewState.levels).frame(width: 0, height: 0)
    }

    @ViewBuilder private var feedbackView: some View {
        if let feedback {
            PlayerFeedbackView(feedback: feedback, onSetLevel: setLevel)
        }
    }

    @ViewBuilder private func panelLayer(isSheet: Bool) -> some View {
        ZStack(alignment: isSheet ? .bottom : .trailing) {
            if panel != nil {
                Color.black.opacity(panel == .subtitleStyle ? 0.15 : 0.5)
                    .ignoresSafeArea()
                    .onTapGesture { openPanel(nil) }
                    .transition(.opacity)
            }
            if let panel {
                PlayerPanelView(kind: panel, engine: engine, context: context, isSheet: isSheet, speed: $viewState.speed, onOpen: openPanel)
                    .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: panel == .info ? .center : (isSheet ? .bottom : .trailing))
                    .transition(panel == .info ? .opacity.combined(with: .scale(scale: 0.96)) : .move(edge: isSheet ? .bottom : .trailing))
                    .id(panel)
            }
        }
    }

    private var isCasting: Bool { context.castingLabel != nil }
    private var controlActions: PlayerControlActions {
        PlayerControlActions(
            close: close,
            interact: { lastInteraction = .now },
            openPanel: { openPanel($0) },
            showChapters: {
                showsChapters.toggle()
                lastInteraction = .now
            },
            lock: { setLocked(true) },
            rotate: {
                viewState.rotate()
                lastInteraction = .now
            },
            cycleFit: { setFit(viewState.fit.next) },
            pictureInPicture: { pictureInPicture?.toggle(onStarting: Self.goToHomeScreen) },
            skip: skip
        )
    }

    private var gestureOptions: PlayerGestureOptions {
        PlayerGestureOptions(
            isLocked: isLocked || panel != nil,
            controls: context.controls
        )
    }

    private var gestureHandlers: PlayerGestureHandlers {
        PlayerGestureHandlers(
            onTap: tapped,
            onDoubleTap: skip(toward:),
            onHold: held,
            onSwipe: swiped,
            onPinch: { setFit(viewState.fit.pinched(zoomsIn: $0)) },
            onZoom: zoom(by:),
            onZoomEnd: { viewState.zoom = viewState.zoom.settled() }
        )
    }

    private func perform(_ shortcut: PlayerShortcut) {
        guard !isLocked, context.castInvitation == nil, context.accountChoice == nil else { return }
        switch onEnum(of: shortcut) {
        case .playPause: playOrPause()
        case .skip(let skip): self.skip(toward: skip.isForward ? .trailing : .leading)
        case .volume(let volume): stepVolume(by: volume.isUp ? PlayerKeys.shared.VOLUME_STEP : -PlayerKeys.shared.VOLUME_STEP)
        case .mute: changeVolume { $0.toggleMute() }
        case .subtitles: toggleSubtitles()
        case .acceptPrompt: context.actions.acceptPrompt()
        case .speed(let speed): changeSpeed(isFaster: speed.isFaster)
        case .cycleFit: if !isCasting { setFit(viewState.fit.next) }
        case .nextItem: context.actions.playFollowing()
        case .previousItem: context.actions.playPrevious()
        case .jump(let jump): self.jump(to: jump.fraction)
        case .back: goBack()
        }
        lastInteraction = .now
    }

    private func playOrPause() {
        if context.prompt is PlayerPromptStillWatching { return context.actions.playNext() }
        engine.togglePlayback()
        showsControls = true
    }

    private func jump(to fraction: Double) {
        engine.seek(to: engine.duration * fraction)
        showsControls = true
    }

    private func stepVolume(by step: Double) {
        if let volume = viewState.levels.followedVolume {
            setDeviceVolume(volume + step)
        } else {
            changeVolume { $0.step(.volume, by: step) }
        }
    }

    private func setDeviceVolume(_ volume: Double) {
        let level = min(max(volume, 0), 1)
        viewState.levels.follow(level)
        context.actions.controlDevice(DeviceControlSetVolume(level: level))
        showFeedback(.volume(level))
    }

    private func changeVolume(_ change: (SystemLevels) -> Double) {
        if !isCasting { showLevel(.volume, change(viewState.levels)) }
    }

    private func changeSpeed(isFaster: Bool) {
        viewState.speed = PlaybackSpeed.shared.stepped(speed: viewState.speed, isFaster: isFaster)
        showFeedback(.fit(label: PlaybackSpeed.shared.shortLabel(speed: viewState.speed)))
    }

    private func toggleSubtitles() {
        guard let toggle = context.subtitleToggle else { return }
        context.actions.selectSubtitle(toggle.streamIndex?.intValue)
        showFeedback(.fit(label: toggle.label))
    }

    private func goBack() {
        if panel != nil {
            openPanel(nil)
        } else if showsChapters {
            showsChapters = false
        } else {
            close()
        }
    }

    private func captionInset(_ proxy: GeometryProxy) -> CGFloat {
        let insets = proxy.safeAreaInsets
        let screen = CGSize(
            width: proxy.size.width + insets.leading + insets.trailing,
            height: proxy.size.height + insets.top + insets.bottom
        )
        return context.subtitleStyle.position.bottomInset(screen: screen, safeBottom: insets.bottom)
    }

    private func tapped() {
        if showsPauseScreen {
            showsControls = true
        } else if panel != nil {
            openPanel(nil)
        } else if showsChapters {
            showsChapters = false
        } else {
            showsControls.toggle()
        }
        lastInteraction = .now
    }

    private func held(_ isHolding: Bool) {
        guard let rate = context.controls.holdSpeed.rate?.doubleValue else { return }
        engine.setRate(isHolding ? rate : viewState.speed)
        feedback = isHolding ? .fast(label: PlaybackSpeed.shared.shortLabel(speed: rate)) : nil
    }

    private func swiped(_ zone: SwipeZone, _ phase: SwipePhase) {
        switch zone {
        case .volume: adjustLevel(.volume, phase)
        case .seek: swipeSeek(phase)
        case .brightness: adjustLevel(.trailing, phase)
        }
    }

    private func adjustLevel(_ side: ScreenSide, _ phase: SwipePhase) {
        switch phase {
        case .began: showLevel(side, viewState.levels.begin(side))
        case .changed(let delta): showLevel(side, viewState.levels.adjust(side, by: delta))
        case .ended:
            feedbackShown = .now
            reportProgress()
        }
    }

    private func setLevel(_ side: ScreenSide, _ value: Double) {
        showLevel(side, viewState.levels.setLevel(side, to: value))
    }

    private func applyVolumeBoost() {
        let boosts = context.controls.boostsVolume && engine.supportsVolumeBoost
        viewState.levels.allowBoost(boosts) { [weak engine] gain in engine?.setVolumeBoost(gain) }
        engine.setVolumeBoost(boosts ? viewState.levels.boost : nil)
    }

    private func showLevel(_ side: ScreenSide, _ value: Double) {
        showFeedback(.level(side: side, value: value, limit: viewState.levels.limit(side)))
    }

    private func showHardwareVolume() async {
        let levels = viewState.levels
        for await volume in levels.hardwareVolumes() where !levels.isChangingVolume && !levels.isEcho(volume) {
            if levels.followedVolume != nil {
                setDeviceVolume(volume)
            } else {
                showFeedback(.volume(levels.volume))
                reportProgress()
            }
        }
    }

    private func swipeSeek(_ phase: SwipePhase) {
        switch phase {
        case .began:
            seekStart = engine.currentTime
            viewState.seekHaptics.begin(at: engine.currentTime)
            showFeedback(.scrub(target: engine.currentTime, delta: 0))
        case .changed(let fraction):
            guard let seekStart else { return }
            let target = SwipeSeek.shared.target(startSeconds: seekStart, widthFraction: fraction, durationSeconds: engine.duration)
            viewState.seekHaptics.play(at: target, isAtEdge: target <= 0 || target >= engine.duration)
            showFeedback(.scrub(target: target, delta: target - seekStart))
        case .ended:
            if case .scrub(let target, _) = feedback { engine.seek(to: target) }
            seekStart = nil
            withAnimation { feedback = nil }
            lastInteraction = .now
        }
    }

    private func accumulatedSkip(_ side: ScreenSide, _ seconds: Double) -> Double {
        guard case .seek(let previousSide, let previous) = feedback, previousSide == side else { return seconds }
        return previous + seconds
    }

    private func skip(toward side: ScreenSide) {
        let seconds = Double(context.controls.skipSeconds)
        skip(side == .leading ? -seconds : seconds)
        showFeedback(.seek(side: side, seconds: accumulatedSkip(side, seconds)))
    }

    private func skip(_ seconds: Double) {
        engine.seek(to: engine.currentTime + seconds)
        lastInteraction = .now
    }

    private func zoom(by factor: Double) {
        viewState.zoom = viewState.zoom.scaled(factor: factor)
        showFeedback(.fit(label: viewState.zoom.label))
    }

    private func setFit(_ fit: VideoFit) {
        viewState.fit = fit
        viewState.zoom = .companion.None
        showFeedback(.fit(label: fit.label))
    }

    private func setLocked(_ locked: Bool) {
        isLocked = locked
        panel = nil
        showsChapters = false
        showsControls = true
        lastInteraction = .now
    }

    private func openPanel(_ kind: PlayerPanelKind?) {
        withAnimation(Self.panelAnimation) { panel = kind }
        lastInteraction = .now
    }

    private func showFeedback(_ value: PlayerFeedback) {
        feedback = value
        feedbackShown = .now
    }

    private func hideFeedback() async {
        try? await Task.sleep(for: Self.feedbackTimeout)
        guard !Task.isCancelled, feedback?.isTransient == true else { return }
        withAnimation { feedback = nil }
    }

    private func startSystemPlayback() {
        let session = NowPlaying(engine: engine, item: context.plan.item)
        session.start()
        nowPlaying = session
        pictureInPicture = PictureInPicture(source: engine.pictureInPictureSource)
    }

    private static func goToHomeScreen() {
        UIControl().sendAction(#selector(URLSessionTask.suspend), to: UIApplication.shared, for: nil)
    }

    private func pauseUnlessInPictureInPicture() async {
        try? await Task.sleep(for: Self.pictureInPictureStartGrace)
        if pictureInPicture?.isActive != true, !isCasting { engine.pause() }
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

    private func close() {
        if !isCasting { engine.pause() }
        closePlayer()
    }

    private func stopPlayback() {
        nowPlaying?.stop()
        pictureInPicture?.stop()
        engine.close()
    }

    private func followCommands() async {
        for await command in context.commands {
            switch onEnum(of: command) {
            case .seek(let seek): engine.seek(to: seek.seconds)
            case .play: engine.play()
            case .pause: engine.pause()
            case .setVolume(let volume):
                setLevel(.volume, volume.level)
                reportProgress()
            case .close: close()
            }
        }
    }

    private func hideControlsWhenIdle() async {
        controlsOpacity = 1
        try? await Task.sleep(for: Self.controlsTimeout)
        guard !Task.isCancelled, engine.isPlaying || isLocked, panel == nil, !showsChapters else { return }
        if !isLocked {
            withAnimation(.easeOut(duration: Self.controlsFade)) { controlsOpacity = 0 }
            try? await Task.sleep(for: .seconds(Self.controlsFade))
            guard !Task.isCancelled else { return }
        }
        showsControls = false
        controlsOpacity = 1
    }

    private var pauseWatch: PauseWatch {
        PauseWatch(delay: context.controls.standbySeconds, isPlaying: engine.isPlaying, isLoading: engine.isLoading, isBusy: panel != nil || isLocked || isCasting, lastInteraction: lastInteraction)
    }

    private func showPauseScreenWhenIdle() async {
        showsPauseScreen = false
        guard context.controls.standbySeconds != PlayerControlSettings.companion.NEVER, !engine.isPlaying, !engine.isLoading, hasPlayed, panel == nil, !isLocked, !isCasting else { return }
        try? await Task.sleep(for: .seconds(Int(context.controls.standbySeconds)))
        guard !Task.isCancelled else { return }
        showsControls = false
        showsPauseScreen = true
    }

    private var screenWatch: PauseWatch {
        PauseWatch(delay: context.controls.screenOffMinutes, isPlaying: engine.isPlaying, isLoading: engine.isLoading, isBusy: !context.canCast, lastInteraction: lastInteraction)
    }

    private func letScreenTurnOffWhenPaused() async {
        UIApplication.shared.isIdleTimerDisabled = true
        guard context.controls.screenOffMinutes != PlayerControlSettings.companion.NEVER, !engine.isPlaying, !engine.isLoading, context.canCast else { return }
        try? await Task.sleep(for: .seconds(Int(context.controls.screenOffMinutes) * 60))
        guard !Task.isCancelled else { return }
        UIApplication.shared.isIdleTimerDisabled = false
    }

    private func reportProgress() {
        context.actions.progress(engine.currentTime, engine.isPlaying, min(viewState.levels.volume, 1))
    }
}

private struct CastNotice: View {
    let text: String

    var body: some View {
        Text(text)
            .textStyle(.bodyStrong)
            .foregroundStyle(.white)
            .padding(.horizontal, Space.m)
            .padding(.vertical, Space.xs)
            .background(.ultraThinMaterial, in: Capsule())
            .frame(maxHeight: .infinity, alignment: .top)
            .padding(.top, Space.xl)
            .transition(.opacity)
            .allowsHitTesting(false)
    }
}

private struct LockedControls<Engine: PlaybackEngine>: View {
    @ObservedObject var engine: Engine
    let onUnlock: () -> Void
    let onInteract: () -> Void

    var body: some View {
        ZStack(alignment: .bottom) {
            UnlockButton(action: onUnlock)
            PlayPauseButton(isPlaying: engine.isPlaying, progress: engine.playedFraction) {
                engine.togglePlayback()
                onInteract()
            }
        }
        .padding(Space.m)
    }
}

private struct UnlockButton: View {
    let action: () -> Void
    @Environment(\.theme) private var theme

    var body: some View {
        Button(action: action) {
            HStack(spacing: Space.xs) {
                IconImage(.unlock, size: 21)
                    .foregroundStyle(theme.colors.onAccent)
                    .frame(width: PlayerButtonSize.round, height: PlayerButtonSize.round)
                    .background(theme.colors.accent, in: Circle())
                Text("Tap to unlock").textStyle(.bodyStrong).foregroundStyle(.white)
            }
        }
        .buttonStyle(.plain)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
    }
}

private struct PauseWatch: Hashable {
    let delay: Int32
    let isPlaying: Bool
    let isLoading: Bool
    let isBusy: Bool
    let lastInteraction: Date
}

