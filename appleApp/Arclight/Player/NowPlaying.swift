import ArclightPlayer
import MediaPlayer
import Shared

@MainActor
final class NowPlaying<Engine: PlaybackEngine> {
    private static var skipSeconds: Double { 10 }

    private let engine: Engine
    private let item: MediaItem
    private var info: [String: Any] = [:]
    private var commandTargets: [(MPRemoteCommand, Any)] = []

    init(engine: Engine, item: MediaItem) {
        self.engine = engine
        self.item = item
    }

    func start() {
        info = [
            MPMediaItemPropertyTitle: item.title,
            MPNowPlayingInfoPropertyMediaType: MPNowPlayingInfoMediaType.video.rawValue,
        ]
        if let label = item.playingLabel { info[MPMediaItemPropertyArtist] = label }
        registerCommands()
        update()
        Task { await loadArtwork() }
    }

    func update() {
        info[MPMediaItemPropertyPlaybackDuration] = engine.duration
        info[MPNowPlayingInfoPropertyElapsedPlaybackTime] = engine.currentTime
        info[MPNowPlayingInfoPropertyPlaybackRate] = engine.isPlaying ? 1.0 : 0.0
        MPNowPlayingInfoCenter.default().nowPlayingInfo = info
    }

    func stop() {
        commandTargets.forEach { command, target in command.removeTarget(target) }
        commandTargets.removeAll()
        MPNowPlayingInfoCenter.default().nowPlayingInfo = nil
    }

    private func registerCommands() {
        let center = MPRemoteCommandCenter.shared()
        center.skipForwardCommand.preferredIntervals = [NSNumber(value: Self.skipSeconds)]
        center.skipBackwardCommand.preferredIntervals = [NSNumber(value: Self.skipSeconds)]
        handle(center.playCommand) { $0.play() }
        handle(center.pauseCommand) { $0.pause() }
        handle(center.togglePlayPauseCommand) { $0.togglePlayback() }
        handle(center.skipForwardCommand) { $0.seek(to: $0.currentTime + Self.skipSeconds) }
        handle(center.skipBackwardCommand) { $0.seek(to: $0.currentTime - Self.skipSeconds) }
        let target = center.changePlaybackPositionCommand.addTarget { [weak self] event in
            guard let event = event as? MPChangePlaybackPositionCommandEvent else { return .commandFailed }
            let position = event.positionTime
            return MainActor.assumeIsolated {
                guard let self else { return .commandFailed }
                self.engine.seek(to: position)
                return .success
            }
        }
        commandTargets.append((center.changePlaybackPositionCommand, target))
    }

    private func handle(_ command: MPRemoteCommand, action: @escaping (Engine) -> Void) {
        let target = command.addTarget { [weak self] _ in
            MainActor.assumeIsolated {
                guard let self else { return .commandFailed }
                action(self.engine)
                return .success
            }
        }
        commandTargets.append((command, target))
    }

    private func loadArtwork() async {
        guard let url = (item.thumbUrl ?? item.posterUrl).flatMap(URL.init(string:)),
              let (data, _) = try? await URLSession.shared.data(from: url),
              let image = UIImage(data: data) else { return }
        info[MPMediaItemPropertyArtwork] = Self.artwork(image)
        update()
    }

    private nonisolated static func artwork(_ image: UIImage) -> MPMediaItemArtwork {
        MPMediaItemArtwork(boundsSize: image.size) { @Sendable _ in image }
    }
}
