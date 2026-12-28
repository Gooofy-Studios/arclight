struct BufferWindow {
    static let small = BufferWindow(blocksAhead: 32, blocksBehind: 8)
    private static let secondsKeptBehind = 60.0
    private static let minimumBlocks: Int64 = 4

    let blocksAhead: Int64
    let blocksBehind: Int64

    func limited(to other: BufferWindow) -> BufferWindow {
        BufferWindow(blocksAhead: min(blocksAhead, other.blocksAhead), blocksBehind: min(blocksBehind, other.blocksBehind))
    }
}

extension BufferWindow {
    init(seconds: Double, duration: Double, size: Int64) {
        guard duration > 0 else {
            self = .small
            return
        }
        let blocksPerSecond = Double(size) / duration / Double(HTTPByteSource.blockSize)
        func blocks(_ seconds: Double) -> Int64 { max(Int64((seconds * blocksPerSecond).rounded(.up)), Self.minimumBlocks) }
        self.init(blocksAhead: blocks(seconds), blocksBehind: blocks(Self.secondsKeptBehind))
    }
}
