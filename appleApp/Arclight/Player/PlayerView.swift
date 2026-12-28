import ArclightPlayer
import Shared
import SwiftUI

struct PlayerView: View {
    let sourceId: String
    let itemId: String
    let start: PlaybackStart
    @StateObject private var viewState = PlayerViewState()
    @StateObject private var airPlay = AirPlayRoute()
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        WithViewModel(make: {
            ViewModelStore(ArclightShared.shared.playerViewModel(sourceId: sourceId, itemId: itemId, start: start, capabilities: .current, isOnMobileData: MobileData.isInUse), state: \.state)
        }) { store in
            content(store)
                .onChange(of: airPlay.receiver?.name, initial: true) {
                    store.viewModel.onAction(action: PlayerActionCastTo(receiver: airPlay.receiver))
                }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(.black)
        .tvTransitions { dismiss.rotatingBack() }
        .toolbar(.hidden, for: .navigationBar)
        .disablesSwipeBack()
        .onAppear(perform: viewState.enter)
        .onDisappear(perform: viewState.leave)
    }

    @ViewBuilder private func content(_ store: ViewModelStore<PlayerViewModel, PlayerState>) -> some View {
        switch onEnum(of: store.state) {
        case .preparing: PlayerPlaceholder { PlayerLoadingView(isConverted: false, hasStarted: false) }
        case .failed(let failed): PlayerPlaceholder { Text(failed.error.userMessage).textStyle(.body) }
        case .awayFromServer:
            AwayFromServerDialog(
                onPlay: { store.viewModel.onAction(action: PlayerActionPlayAwayFromServer(remindsAgain: $0)) }
            )
            .closesOnEscape()
        case .ready(let ready):
            StreamRouter(context: PlayerContext(
                plan: ready.plan,
                stream: ready.stream,
                subtitles: ready.subtitles,
                subtitleToggle: ready.subtitleToggle,
                subtitleStyle: ready.subtitleStyle,
                sync: ready.sync,
                imageSubtitleStreamIndex: ready.imageSubtitleStreamIndex?.intValue,
                prompt: ready.prompt,
                chapters: ready.chapters,
                trickplay: ready.trickplay,
                controls: ready.controls,
                downloadsWholeVideo: ready.downloadsWholeVideo,
                networkLabel: ready.networkLabel,
                castingLabel: ready.castingLabel,
                castingTo: ready.castingTo,
                canCast: ready.canCast,
                device: ready.device,
                allowsSubtitles: ready.allowsSubtitles,
                castNotice: ready.castNotice,
                castInvitation: ready.castInvitation,
                accountChoice: ready.accountChoice,
                previousItem: ready.previousItem,
                nextItem: ready.nextItem,
                commands: store.viewModel.commands,
                actions: PlayerActions(viewModel: store.viewModel)
            ), viewState: viewState)
        }
    }
}

private struct PlayerPlaceholder<Content: View>: View {
    @ViewBuilder let content: () -> Content
    @Environment(\.closePlayer) private var closePlayer

    var body: some View {
        content()
            .foregroundStyle(.white)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .overlay(alignment: .topLeading) {
                CircleButton(icon: .x, label: "Close", action: { closePlayer() }).padding(Space.l)
            }
            .closesOnEscape()
    }
}

private struct ClosesOnEscape: ViewModifier {
    @Environment(\.closePlayer) private var closePlayer

    func body(content: Content) -> some View {
        content.onPlayerShortcut { if $0 is PlayerShortcutBack { closePlayer() } }
    }
}

private extension View {
    func closesOnEscape() -> some View {
        modifier(ClosesOnEscape())
    }
}

private struct StreamRouter: View {
    private static let castingIdentity = "casting"

    let context: PlayerContext
    let viewState: PlayerViewState

    var body: some View {
        if let device = context.device {
            RemotePlayerView(device: device, context: context, viewState: viewState)
        } else if let url = URL(string: context.stream.endpoint.url) {
            Group {
                if context.stream.isTranscoded {
                    ConvertedPlayerView(url: url, context: context, viewState: viewState)
                } else {
                    DirectPlayerView(input: MediaInput(url: url, headers: context.stream.endpoint.headers, downloadsWholeFile: context.downloadsWholeVideo), context: context, viewState: viewState)
                }
            }
            .id(context.castingLabel == nil ? context.stream.endpoint.url : Self.castingIdentity)
        }
    }
}

private struct DirectPlayerView: View {
    let input: MediaInput
    let context: PlayerContext
    let viewState: PlayerViewState

    @StateObject private var engine = DirectPlaybackEngine()

    var body: some View {
        PlayerScreen(engine: engine, context: context, viewState: viewState) {
            DirectVideoView(engine: engine).overlay {
                ImageSubtitleOverlay(engine: engine, sync: context.sync, position: context.subtitleStyle.position)
            }
        }
        .onAppear {
            engine.open(
                input,
                startAt: context.stream.startSeconds,
                audioStreamIndex: context.stream.audioStreamIndex?.intValue,
                subtitleStreamIndex: context.imageSubtitleStreamIndex,
                prefersBaseLayer: context.plan.prefersBaseLayer
            )
        }
        .onChange(of: context.stream.audioStreamIndex?.intValue) { _, index in
            index.map(engine.selectAudioTrack)
        }
        .onChange(of: context.imageSubtitleStreamIndex) { _, index in
            engine.selectImageSubtitle(index)
        }
    }
}

private struct RemotePlayerView: View {
    let device: DevicePlayback
    let context: PlayerContext
    let viewState: PlayerViewState

    @StateObject private var engine = RemotePlaybackEngine()

    var body: some View {
        PlayerScreen(engine: engine, context: context, viewState: viewState) { Color.black }
            .onAppear {
                engine.connect(control: context.actions.controlDevice)
                update()
            }
            .onChange(of: device) { update() }
            .onDisappear(perform: viewState.levels.stopFollowing)
    }

    private func update() {
        engine.update(device)
        if let volume = device.volume { viewState.levels.follow(volume.doubleValue) }
    }
}

private struct ConvertedPlayerView: View {
    let url: URL
    let context: PlayerContext
    let viewState: PlayerViewState

    @StateObject private var engine = ConvertedPlaybackEngine()

    var body: some View {
        PlayerScreen(engine: engine, context: context, viewState: viewState) { ConvertedVideoView(engine: engine) }
            .onAppear { engine.open(url, startAt: context.stream.startSeconds) }
            .onChange(of: url) { engine.open(url, startAt: context.stream.startSeconds) }
    }
}
