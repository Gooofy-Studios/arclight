import Foundation

final class HTTPByteSource: ByteSource {
    private static let blockSize: Int64 = 2 << 20
    private static let parallelFetches = 4
    private static let blocksAhead: Int64 = 32
    private static let blocksBehind: Int64 = 8
    private static let blocksAheadWhileOpening: Int64 = 1
    private static let minimumFreeBytes: Int64 = 2 << 30
    private static let retryDelay: TimeInterval = 5

    let size: Int64

    private let url: URL
    private let headers: [String: String]
    private let session: URLSession
    private let keepsWholeFile: Bool
    private let file: PlaybackFile?
    private let lock = NSCondition()
    private var blocks: [Int64: StoredBlock] = [:]
    private var inFlight: [Int64: URLSessionDataTask] = [:]
    private var readIndex: Int64 = 0
    private var failure: Error?
    private var isLowOnSpace = false
    private var isOpening = true
    private var backgroundResumesAt = Date.distantPast
    private var bytesReceived: Int64 = 0
    private var firstRequestAt: Date?

    init(url: URL, headers: [String: String], keepsWholeFile: Bool) throws {
        self.url = url
        self.headers = headers
        self.keepsWholeFile = keepsWholeFile
        let configuration = URLSessionConfiguration.default
        configuration.timeoutIntervalForRequest = 30
        configuration.requestCachePolicy = .reloadIgnoringLocalCacheData
        session = URLSession(configuration: configuration)
        size = try Self.contentLength(of: url, headers: headers, session: session)
        file = try? PlaybackFile(size: size)
    }

    deinit {
        session.invalidateAndCancel()
    }

    var averageBitsPerSecond: Double? {
        lock.lock()
        defer { lock.unlock() }
        guard let firstRequestAt, bytesReceived > 0 else { return nil }
        return Double(bytesReceived) * 8 / max(Date().timeIntervalSince(firstRequestAt), 0.001)
    }

    var totalBytesReceived: Int64 {
        lock.lock()
        defer { lock.unlock() }
        return bytesReceived + inFlight.values.reduce(0) { $0 + $1.countOfBytesReceived }
    }

    var bufferedEnd: Int64 {
        lock.lock()
        defer { lock.unlock() }
        var index = readIndex
        while blocks[index] != nil { index += 1 }
        return min(index * Self.blockSize, size)
    }

    func read(into buffer: UnsafeMutablePointer<UInt8>, at offset: Int64, count: Int) throws -> Int {
        guard offset < size else { return 0 }
        let index = offset / Self.blockSize
        let block = try waitForBlock(index)
        let start = offset - index * Self.blockSize
        let length = min(count, Int(blockLength(index) - start))
        switch block {
        case .disk:
            return try file?.read(into: buffer, at: offset, count: length) ?? 0
        case .memory(let data):
            data.copyBytes(to: buffer, from: Int(start)..<Int(start) + length)
            return length
        }
    }

    private var keepsWindowOnly: Bool { !keepsWholeFile || isLowOnSpace }

    func startDownloadingAhead() {
        lock.lock()
        defer { lock.unlock() }
        isOpening = false
        fillDownloads()
    }

    private var blockCount: Int64 { (size + Self.blockSize - 1) / Self.blockSize }

    private func waitForBlock(_ index: Int64) throws -> StoredBlock {
        lock.lock()
        defer { lock.unlock() }
        readIndex = index
        if blocks[index] == nil, inFlight[index] == nil { startFetch(index) }
        if keepsWindowOnly { evictOutsideWindow() }
        fillDownloads()
        while true {
            if let block = blocks[index] { return block }
            if let failure {
                self.failure = nil
                throw failure
            }
            lock.wait()
        }
    }

    private func fillDownloads() {
        guard Date() >= backgroundResumesAt else { return }
        while inFlight.count < Self.parallelFetches, let next = nextBlockToFetch() {
            startFetch(next)
        }
    }

    private func nextBlockToFetch() -> Int64? {
        let ahead = isOpening ? Self.blocksAheadWhileOpening : keepsWindowOnly ? Self.blocksAhead : blockCount
        if let next = firstMissing(in: readIndex..<min(readIndex + ahead + 1, blockCount)) { return next }
        return keepsWindowOnly || isOpening ? nil : firstMissing(in: 0..<readIndex)
    }

    private func firstMissing(in range: Range<Int64>) -> Int64? {
        for index in range where blocks[index] == nil && inFlight[index] == nil { return index }
        return nil
    }

    private func startFetch(_ index: Int64) {
        if firstRequestAt == nil { firstRequestAt = Date() }
        let start = index * Self.blockSize
        let task = session.dataTask(with: request(range: start...start + blockLength(index) - 1)) { [weak self] data, response, error in
            self?.finishFetch(index, data: data, response: response, error: error)
        }
        inFlight[index] = task
        task.resume()
    }

    private func finishFetch(_ index: Int64, data: Data?, response: URLResponse?, error: Error?) {
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        let stored = error == nil && (status == 206 || status == 200) ? data.map { store($0, at: index) } : nil
        lock.lock()
        defer {
            lock.unlock()
            lock.broadcast()
        }
        inFlight[index] = nil
        if let stored {
            blocks[index] = stored.block
            bytesReceived += Int64(data?.count ?? 0)
            isLowOnSpace = isLowOnSpace || stored.isLowOnSpace
            if keepsWindowOnly { evictOutsideWindow() }
        } else if index == readIndex {
            failure = error.map(ByteSourceError.transport) ?? ByteSourceError.http(status: status)
        } else {
            pauseBackgroundDownloads()
        }
        fillDownloads()
    }

    private func store(_ data: Data, at index: Int64) -> (block: StoredBlock, isLowOnSpace: Bool) {
        guard let file else { return (.memory(data), true) }
        do {
            try file.write(data, at: index * Self.blockSize)
            return (.disk, file.availableBytes < Self.minimumFreeBytes)
        } catch {
            return (.memory(data), true)
        }
    }

    private func evictOutsideWindow() {
        let window = (readIndex - Self.blocksBehind)...(readIndex + Self.blocksAhead)
        for (index, block) in blocks where !window.contains(index) {
            blocks[index] = nil
            if case .disk = block { file?.discard(at: index * Self.blockSize, length: blockLength(index)) }
        }
    }

    private func pauseBackgroundDownloads() {
        backgroundResumesAt = Date().addingTimeInterval(Self.retryDelay)
        DispatchQueue.global().asyncAfter(deadline: .now() + Self.retryDelay) { [weak self] in
            guard let self else { return }
            lock.lock()
            fillDownloads()
            lock.unlock()
        }
    }

    private func blockLength(_ index: Int64) -> Int64 {
        min(Self.blockSize, size - index * Self.blockSize)
    }

    private func request(range: ClosedRange<Int64>) -> URLRequest {
        Self.request(url, headers: headers, range: range)
    }

    private static func contentLength(of url: URL, headers: [String: String], session: URLSession) throws -> Int64 {
        var result: Result<Int64, Error> = .failure(ByteSourceError.missingLength)
        let done = DispatchSemaphore(value: 0)
        session.dataTask(with: request(url, headers: headers, range: 0...0)) { _, response, error in
            defer { done.signal() }
            if let error { result = .failure(ByteSourceError.transport(error)); return }
            guard let http = response as? HTTPURLResponse else { return }
            guard http.statusCode == 206 || http.statusCode == 200 else { result = .failure(ByteSourceError.http(status: http.statusCode)); return }
            if let length = totalLength(http) { result = .success(length) }
        }.resume()
        done.wait()
        return try result.get()
    }

    private static func totalLength(_ response: HTTPURLResponse) -> Int64? {
        if let range = response.value(forHTTPHeaderField: "Content-Range"), let total = range.split(separator: "/").last {
            return Int64(total)
        }
        return response.expectedContentLength > 0 ? response.expectedContentLength : nil
    }

    private static func request(_ url: URL, headers: [String: String], range: ClosedRange<Int64>) -> URLRequest {
        var request = URLRequest(url: url)
        headers.forEach { request.setValue($1, forHTTPHeaderField: $0) }
        request.setValue("bytes=\(range.lowerBound)-\(range.upperBound)", forHTTPHeaderField: "Range")
        return request
    }
}

private enum StoredBlock {
    case disk
    case memory(Data)
}
