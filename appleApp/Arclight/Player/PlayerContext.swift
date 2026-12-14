import Shared

struct PlayerContext {
    let plan: PlaybackPlan
    let stream: PlaybackStream
    let subtitles: SubtitleState
    let actions: PlayerActions
}

struct PlayerActions {
    let selectSubtitle: (Int?) -> Void
    let selectAudio: (Int) -> Void
    let selectQuality: (QualityOption) -> Void
    let selectVersion: (VersionOption) -> Void
    let progress: (Double, Bool) -> Void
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
            progress: { viewModel.onAction(action: PlayerActionProgressed(positionSeconds: $0, isPlaying: $1)) }
        )
    }
}
