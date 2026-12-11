import CFFmpeg
import Foundation

struct RpuError: Error {
    let message: String
}

enum RpuRewriter {
    private static let profile81Mode: UInt8 = 2

    static func convertToProfile81(_ nal: ArraySlice<UInt8>) -> Result<[UInt8], RpuError> {
        let rpu = nal.withUnsafeBufferPointer { dovi_parse_unspec62_nalu($0.baseAddress, $0.count) }
        defer { dovi_rpu_free(rpu) }
        if let error = errorMessage(rpu) { return .failure(RpuError(message: "parse: \(error)")) }

        guard dovi_convert_rpu_with_mode(rpu, profile81Mode) == 0 else {
            return .failure(RpuError(message: "convert: \(errorMessage(rpu) ?? "unknown")"))
        }
        guard let written = dovi_write_unspec62_nalu(rpu) else {
            return .failure(RpuError(message: "write: \(errorMessage(rpu) ?? "unknown")"))
        }
        defer { dovi_data_free(written) }
        return .success(Array(UnsafeBufferPointer(start: written.pointee.data, count: Int(written.pointee.len))))
    }

    private static func errorMessage(_ rpu: OpaquePointer?) -> String? {
        dovi_rpu_get_error(rpu).map { String(cString: $0) }
    }
}
