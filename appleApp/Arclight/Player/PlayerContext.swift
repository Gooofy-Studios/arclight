import Shared

struct PlayerContext {
    let plan: PlaybackPlan
    let stream: PlaybackStream
    let subtitles: SubtitleState
    let subtitleStyle: SubtitleStyle
    let sync: SyncOffsets
    let imageSubtitleStreamIndex: Int?
    let prompt: PlayerPrompt?
    let chapters: [Chapter]
    let trickplay: Trickplay?
    let commands: SkieSwiftSharedFlow<PlayerCommand>
    let actions: PlayerActions
}

extension PlayerContext {
    func syncControl(_ target: SyncTarget, title: String) -> SyncControl {
        SyncControl(
            title: title,
            seconds: sync.get(target: target),
            onAdjust: { actions.adjustSync(target, $0) },
            onReset: { actions.resetSync(target) }
        )
    }
}

struct PlayerActions {
    let selectSubtitle: (Int?) -> Void
    let selectAudio: (Int) -> Void
    let selectQuality: (QualityOption) -> Void
    let selectVersion: (VersionOption) -> Void
    let progress: (Double, Bool) -> Void
    let skip: () -> Void
    let playNext: () -> Void
    let dismissUpNext: () -> Void
    let interacted: () -> Void
    let adjustSync: (SyncTarget, Int) -> Void
    let resetSync: (SyncTarget) -> Void
}

extension PlayerActions {
    init(viewModel: PlayerViewModel) {
        self.init(
            selectSubtitle: { index in
                viewModel.onAction(action: PlayerActionSelectSubtitle(streamIndex: index.map { KotlinInt(value: Int32($0)) }))
            },
            selectAudio: { viewModel.onAction(action: PlayerActionSelectAudio(streamIndex: Int32($0))) },
            selectQuality: { viewModel.onAction(action: PlayerActionSelectQuality(quality: $0)) },
            selectVersion: { viewModel.onAction(action: PlayerActionSelectVersion(versionId: $0.id)) },
            progress: { viewModel.onAction(action: PlayerActionProgressed(positionSeconds: $0, isPlaying: $1)) },
            skip: { viewModel.onAction(action: PlayerActionSkip.shared) },
            playNext: { viewModel.onAction(action: PlayerActionPlayNext.shared) },
            dismissUpNext: { viewModel.onAction(action: PlayerActionDismissUpNext.shared) },
            interacted: { viewModel.onAction(action: PlayerActionInteracted.shared) },
            adjustSync: { viewModel.onAction(action: PlayerActionAdjustSync(target: $0, steps: Int32($1))) },
            resetSync: { viewModel.onAction(action: PlayerActionResetSync(target: $0)) }
        )
    }
}
