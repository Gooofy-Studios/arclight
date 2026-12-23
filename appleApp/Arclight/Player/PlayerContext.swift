import AVFoundation
import Shared
import UIKit

struct PlayerContext {
    let plan: PlaybackPlan
    let stream: PlaybackStream
    let subtitles: SubtitleState
    let subtitleToggle: SubtitleToggle?
    let subtitleStyle: SubtitleStyle
    let sync: SyncOffsets
    let imageSubtitleStreamIndex: Int?
    let prompt: PlayerPrompt?
    let chapters: [Chapter]
    let trickplay: Trickplay?
    let controls: PlayerControlSettings
    let downloadsWholeVideo: Bool
    let networkLabel: String
    let castingLabel: String?
    let castingTo: String?
    let canCast: Bool
    let device: DevicePlayback?
    let allowsSubtitles: Bool
    let castNotice: String?
    let castInvitation: CastInvitation?
    let accountChoice: CastAccountChoice?
    let previousItem: MediaItem?
    let nextItem: MediaItem?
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
    let progress: (Double, Bool, Double) -> Void
    let skip: () -> Void
    let playNext: () -> Void
    let dismissUpNext: () -> Void
    let acceptPrompt: () -> Void
    let interacted: () -> Void
    let adjustSync: (SyncTarget, Int) -> Void
    let resetSync: (SyncTarget) -> Void
    let playPrevious: () -> Void
    let playFollowing: () -> Void
    let updateControls: (PlayerControlSettings) -> Void
    let updateSubtitleStyle: (SubtitleStyle) -> Void
    let castToDevice: (NearbyDevice?) -> Void
    let controlDevice: (DeviceControl) -> Void
    let answerCast: (Bool) -> Void
    let chooseCastAccount: (CastAccount?) -> Void
}

extension PlayerActions {
    init(viewModel: PlayerViewModel) {
        self.init(
            selectSubtitle: { index in
                viewModel.onAction(action: PlayerActionSelectSubtitle(streamIndex: index.map { KotlinInt(value: Int32($0)) }))
            },
            selectAudio: { viewModel.onAction(action: PlayerActionSelectAudio(streamIndex: Int32($0))) },
            selectQuality: { viewModel.onAction(action: PlayerActionSelectQuality(quality: $0)) },
            selectVersion: { viewModel.onAction(action: PlayerActionSelectVersion(version: $0)) },
            progress: { viewModel.onAction(action: PlayerActionProgressed(positionSeconds: $0, isPlaying: $1, volume: KotlinDouble(value: $2))) },
            skip: { viewModel.onAction(action: PlayerActionSkip.shared) },
            playNext: { viewModel.onAction(action: PlayerActionPlayNext.shared) },
            dismissUpNext: { viewModel.onAction(action: PlayerActionDismissUpNext.shared) },
            acceptPrompt: { viewModel.onAction(action: PlayerActionAcceptPrompt.shared) },
            interacted: { viewModel.onAction(action: PlayerActionInteracted.shared) },
            adjustSync: { viewModel.onAction(action: PlayerActionAdjustSync(target: $0, steps: Int32($1))) },
            resetSync: { viewModel.onAction(action: PlayerActionResetSync(target: $0)) },
            playPrevious: { viewModel.onAction(action: PlayerActionPlayPreviousItem.shared) },
            playFollowing: { viewModel.onAction(action: PlayerActionPlayNextItem.shared) },
            updateControls: { viewModel.onAction(action: PlayerActionUpdateControls(controls: $0)) },
            updateSubtitleStyle: { viewModel.onAction(action: PlayerActionUpdateSubtitleStyle(style: $0)) },
            castToDevice: { viewModel.onAction(action: PlayerActionCastToDevice(device: $0)) },
            controlDevice: { viewModel.onAction(action: PlayerActionControlDevice(control: $0)) },
            answerCast: { viewModel.onAction(action: PlayerActionAnswerCast(accepts: $0)) },
            chooseCastAccount: { viewModel.onAction(action: PlayerActionChooseCastAccount(account: $0)) }
        )
    }
}

struct SyncControl: Equatable {
    let title: String
    let seconds: Double
    let onAdjust: (Int) -> Void
    let onReset: () -> Void

    static func == (lhs: Self, rhs: Self) -> Bool {
        lhs.title == rhs.title && lhs.seconds == rhs.seconds
    }
}

@MainActor
final class PlayerViewState: ObservableObject {
    @Published var speed = PlaybackSpeed.shared.NORMAL
    @Published var fit = VideoFit.fit
    @Published var zoom = VideoZoom.companion.None
    let levels = SystemLevels()
    let seekHaptics = SteppedHaptics(step: 10)
    private var orientations: UIInterfaceOrientationMask = .landscape
    private var lastLandscape: UIInterfaceOrientationMask = .landscape
    private let heldOrientation = HeldOrientation()

    func enter() {
        PlayerOrientation.lock(orientations)
        heldOrientation.start()
        UIApplication.shared.isIdleTimerDisabled = true
    }

    func rotate() {
        let current = PlayerOrientation.current
        if current.isLandscape { lastLandscape = current.mask }
        let target = heldElsewhere(than: current) ?? (current.isLandscape ? PlayerOrientation.portrait : lastLandscape)
        orientations = UIInterfaceOrientationMask.landscape.contains(target) ? .landscape : PlayerOrientation.portrait
        PlayerOrientation.lock(orientations, turningTo: target)
    }

    private func heldElsewhere(than current: UIInterfaceOrientation) -> UIInterfaceOrientationMask? {
        guard let held = heldOrientation.current, !held.contains(current.mask) else { return nil }
        return held
    }

    func leave() {
        levels.restoreBrightness()
        heldOrientation.stop()
        PlayerOrientation.unlock()
        UIApplication.shared.isIdleTimerDisabled = false
    }
}

extension VideoFit {
    var gravity: AVLayerVideoGravity {
        switch self {
        case .fit: .resizeAspect
        case .fill: .resizeAspectFill
        case .stretch: .resize
        }
    }
}
