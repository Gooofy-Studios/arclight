import Foundation

final class PlaybackFile {
    private static let directory = FileManager.default.temporaryDirectory.appendingPathComponent("Playback", isDirectory: true)
    private static let removeLeftovers: Void = { try? FileManager.default.removeItem(at: directory) }()
    private static let pageSize: Int64 = 4096

    private let url: URL
    private let descriptor: Int32

    init(size: Int64) throws {
        _ = Self.removeLeftovers
        try FileManager.default.createDirectory(at: Self.directory, withIntermediateDirectories: true)
        url = Self.directory.appendingPathComponent(UUID().uuidString)
        descriptor = open(url.path, O_RDWR | O_CREAT | O_TRUNC, 0o600)
        guard descriptor >= 0 else { throw PlaybackFileError.io(errno) }
        guard ftruncate(descriptor, off_t(size)) == 0 else {
            let code = errno
            close(descriptor)
            try? FileManager.default.removeItem(at: url)
            throw PlaybackFileError.io(code)
        }
    }

    deinit {
        close(descriptor)
        try? FileManager.default.removeItem(at: url)
    }

    var availableBytes: Int64 {
        let values = try? url.resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey])
        return values?.volumeAvailableCapacityForImportantUsage ?? 0
    }

    func write(_ data: Data, at offset: Int64) throws {
        try data.withUnsafeBytes { bytes in
            guard let base = bytes.baseAddress else { return }
            var written = 0
            while written < bytes.count {
                let result = pwrite(descriptor, base + written, bytes.count - written, off_t(offset) + off_t(written))
                guard result > 0 else { throw PlaybackFileError.io(errno) }
                written += result
            }
        }
    }

    func read(into buffer: UnsafeMutablePointer<UInt8>, at offset: Int64, count: Int) throws -> Int {
        let result = pread(descriptor, buffer, count, off_t(offset))
        guard result >= 0 else { throw PlaybackFileError.io(errno) }
        return result
    }

    func discard(at offset: Int64, length: Int64) {
        let alignedLength = length / Self.pageSize * Self.pageSize
        guard alignedLength > 0 else { return }
        var hole = fpunchhole_t(fp_flags: 0, reserved: 0, fp_offset: off_t(offset), fp_length: off_t(alignedLength))
        _ = fcntl(descriptor, F_PUNCHHOLE, &hole)
    }
}

enum PlaybackFileError: Error {
    case io(Int32)
}
