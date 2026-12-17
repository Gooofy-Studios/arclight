import AVFoundation
import Combine
import Shared

@MainActor
final class AirPlayRoute: ObservableObject {
    @Published private(set) var receiver: CastReceiver?
    private var routeChanges: AnyCancellable?

    init() {
        refresh()
        routeChanges = NotificationCenter.default.publisher(for: AVAudioSession.routeChangeNotification)
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in self?.refresh() }
    }

    private func refresh() {
        let name = AVAudioSession.sharedInstance().currentRoute.outputs.first { $0.portType == .airPlay }?.portName
        guard name != receiver?.name else { return }
        receiver = name.map { CastReceiver(name: $0, type: .airPlay) }
    }
}
