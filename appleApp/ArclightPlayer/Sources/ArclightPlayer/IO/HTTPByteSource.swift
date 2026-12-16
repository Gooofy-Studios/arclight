import Foundation

final class HTTPByteSource: ByteSource {
    let size: Int64

    private let url: URL
    private let headers: [String: String]
    private let session: URLSession
    private let blockSize: Int64 = 8 << 20
    private let readAheadBlocks = 3
    private let lock = NSCondition()
    private var blocks: [Int64: Data] = [:]
    private var inFlight: [Int64: URLSessionDataTask] = [:]
    private var readIndex: Int64 = 0
    private var failure: Error?
    private var bytesReceived: Int64 = 0
    private var firstRequestAt: Date?

    init(url: URL, headers: [String: String]) throws {
        self.url = url
        self.headers = headers
        let configuration = URLSessionConfiguration.default
        configuration.timeoutIntervalForRequest = 30
        configuration.requestCachePolicy = .reloadIgnoringLocalCacheData
        session = URLSession(configuration: configuration)
        size = try Self.contentLength(of: url, headers: headers, session: session)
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
        return min(index * blockSize, size)
    }

    func read(into buffer: UnsafeMutablePointer<UInt8>, at offset: Int64, count: Int) throws -> Int {
        guard offset < size else { return 0 }
        let index = offset / blockSize
        NSLog("ARCDBG read off %lld count %d", offset, count)
        let block = try waitForBlock(index)
        prefetch(after: index)
        let start = Int(offset - index * blockSize)
        let length = min(count, block.count - start)
        block.copyBytes(to: buffer, from: start..<start + length)
        return length
    }

    private func waitForBlock(_ index: Int64) throws -> Data {
        lock.lock()
        defer { lock.unlock() }
        readIndex = index
        if blocks[index] == nil, inFlight[index] == nil { startFetch(index) }
        while blocks[index] == nil {
            if let failure { self.failure = nil; throw failure }
            lock.wait()
        }
        evictBlocks(keepingFrom: index)
        return blocks[index]!
    }

    private func prefetch(after index: Int64) {
        lock.lock()
        defer { lock.unlock() }
        for next in index + 1...index + Int64(readAheadBlocks) where next * blockSize < size {
            if blocks[next] == nil, inFlight[next] == nil { startFetch(next) }
        }
    }

    private func startFetch(_ index: Int64) {
        NSLog("ARCDBG fetch start %lld", index)
        if firstRequestAt == nil { firstRequestAt = Date() }
        let start = index * blockSize
        let end = min(start + blockSize, size) - 1
        let task = session.dataTask(with: request(range: start...end)) { [weak self] data, response, error in
            self?.finishFetch(index, data: data, response: response, error: error)
        }
        inFlight[index] = task
        task.resume()
    }

    private func finishFetch(_ index: Int64, data: Data?, response: URLResponse?, error: Error?) {
        lock.lock()
        defer { lock.unlock(); lock.broadcast() }
        inFlight[index] = nil
        NSLog("ARCDBG fetch done %lld", index)
        let status = (response as? HTTPURLResponse)?.statusCode ?? 0
        if let error {
            failure = ByteSourceError.transport(error)
        } else if status != 206 && status != 200 {
            failure = ByteSourceError.http(status: status)
        } else if let data {
            blocks[index] = data
            bytesReceived += Int64(data.count)
        }
    }

    private func evictBlocks(keepingFrom index: Int64) {
        blocks = blocks.filter { $0.key >= index - 1 && $0.key <= index + Int64(readAheadBlocks) }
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
