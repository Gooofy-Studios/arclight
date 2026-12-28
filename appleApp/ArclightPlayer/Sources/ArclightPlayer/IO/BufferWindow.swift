struct BufferWindow {
    static let small = BufferWindow(blocksAhead: 32, blocksBehind: 8)
    private static let shareKeptBehind: Int64 = 4

    let blocksAhead: Int64
    let blocksBehind: Int64

    func limited(to other: BufferWindow) -> BufferWindow {
        BufferWindow(blocksAhead: min(blocksAhead, other.blocksAhead), blocksBehind: min(blocksBehind, other.blocksBehind))
    }
}

extension BufferWindow {
    init(bytes: Int64) {
        let blocks = bytes / HTTPByteSource.blockSize
        self.init(blocksAhead: blocks, blocksBehind: blocks / Self.shareKeptBehind)
    }
}
