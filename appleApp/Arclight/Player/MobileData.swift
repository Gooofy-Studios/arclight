import Network

enum MobileData {
    private static let monitor: NWPathMonitor = {
        let monitor = NWPathMonitor()
        monitor.start(queue: DispatchQueue(label: "MobileData"))
        return monitor
    }()

    static var isInUse: Bool { monitor.currentPath.isExpensive }

    static func startWatching() {
        _ = monitor
    }
}
