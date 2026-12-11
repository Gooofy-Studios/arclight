protocol ByteSource: AnyObject {
    var size: Int64 { get }

    func read(into buffer: UnsafeMutablePointer<UInt8>, at offset: Int64, count: Int) throws -> Int
}

enum ByteSourceError: Error {
    case http(status: Int)
    case missingLength
    case transport(Error)
}

struct NetworkStats {
    let downloadBitsPerSecond: Double
    let fileBitsPerSecond: Double
}
