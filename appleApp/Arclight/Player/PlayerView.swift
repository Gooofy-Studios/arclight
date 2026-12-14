import ArclightPlayer
import Shared
import SwiftUI

struct PlayerView: View {
    let sourceId: String
    let itemId: String
    let start: PlaybackStart

    var body: some View {
        WithViewModel(make: {
            ViewModelStore(ArclightShared.shared.playerViewModel(sourceId: sourceId, itemId: itemId, start: start, capabilities: .current), state: \.state)
        }) { store in
            switch onEnum(of: store.state) {
            case .preparing: ProgressView()
            case .failed(let failed): Text(failed.error.userMessage)
            case .ready(let ready):
                StreamRouter(context: PlayerContext(
                    plan: ready.plan,
                    stream: ready.stream,
                    subtitles: ready.subtitles,
                    actions: PlayerActions(viewModel: store.viewModel)
                ))
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .background(.black)
        .toolbar(.hidden, for: .navigationBar)
    }
}

private struct StreamRouter: View {
    let context: PlayerContext

    var body: some View {
        if let url = URL(string: context.stream.endpoint.url) {
            Group {
                if context.stream.isTranscoded {
                    ConvertedPlayerView(url: url, context: context)
                } else {
                    DirectPlayerView(input: MediaInput(url: url, headers: context.stream.endpoint.headers), context: context)
                }
            }
            .id(context.stream.endpoint.url)
        }
    }
}

private struct DirectPlayerView: View {
    let input: MediaInput
    let context: PlayerContext

    @StateObject private var engine = DirectPlaybackEngine()

    var body: some View {
        PlayerScreen(engine: engine, context: context) { DirectVideoView(engine: engine) }
            .onAppear {
                engine.open(input, startAt: context.stream.startSeconds, audioStreamIndex: context.stream.audioStreamIndex?.intValue)
            }
            .onChange(of: context.stream.audioStreamIndex?.intValue) { _, index in
                index.map(engine.selectAudioTrack)
            }
    }
}

private struct ConvertedPlayerView: View {
    let url: URL
    let context: PlayerContext

    @StateObject private var engine = ConvertedPlaybackEngine()

    var body: some View {
        PlayerScreen(engine: engine, context: context) { ConvertedVideoView(engine: engine) }
            .onAppear { engine.open(url, startAt: context.stream.startSeconds) }
    }
}
