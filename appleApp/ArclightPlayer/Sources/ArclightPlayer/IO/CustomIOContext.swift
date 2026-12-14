import CFFmpeg
import Foundation

final class CustomIOContext {
    private static let bufferSize: Int32 = 1 << 18

    let context: UnsafeMutablePointer<AVIOContext>

    private let source: ByteSource
    private var position: Int64 = 0

    init(source: ByteSource) {
        self.source = source
        let buffer = av_malloc(Int(Self.bufferSize))!.assumingMemoryBound(to: UInt8.self)
        context = avio_alloc_context(buffer, Self.bufferSize, 0, nil, Self.readPacket, nil, Self.seek)!
        context.pointee.opaque = Unmanaged.passUnretained(self).toOpaque()
    }

    deinit {
        av_freep(&context.pointee.buffer)
        var pointer: UnsafeMutablePointer<AVIOContext>? = context
        avio_context_free(&pointer)
    }

    private static let readPacket: @convention(c) (UnsafeMutableRawPointer?, UnsafeMutablePointer<UInt8>?, Int32) -> Int32 = { opaque, buffer, count in
        guard let opaque, let buffer else { return cffmpeg_error_io() }
        return Unmanaged<CustomIOContext>.fromOpaque(opaque).takeUnretainedValue().read(buffer, count: count)
    }

    private static let seek: @convention(c) (UnsafeMutableRawPointer?, Int64, Int32) -> Int64 = { opaque, offset, whence in
        guard let opaque else { return -1 }
        return Unmanaged<CustomIOContext>.fromOpaque(opaque).takeUnretainedValue().seek(offset, whence: whence)
    }

    private func read(_ buffer: UnsafeMutablePointer<UInt8>, count: Int32) -> Int32 {
        do {
            let length = try source.read(into: buffer, at: position, count: Int(count))
            guard length > 0 else { return cffmpeg_error_eof() }
            position += Int64(length)
            return Int32(length)
        } catch {
            return cffmpeg_error_io()
        }
    }

    private func seek(_ offset: Int64, whence: Int32) -> Int64 {
        switch whence & ~AVSEEK_FORCE {
        case AVSEEK_SIZE: return source.size
        case SEEK_SET: position = offset
        case SEEK_CUR: position += offset
        case SEEK_END: position = source.size + offset
        default: return -1
        }
        return position
    }
}
