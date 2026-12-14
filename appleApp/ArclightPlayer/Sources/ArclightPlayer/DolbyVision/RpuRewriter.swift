import CFFmpeg

enum RpuRewriter {
    private static let profile81Mode: UInt8 = 2

    static func convertToProfile81(_ nal: ArraySlice<UInt8>) -> [UInt8]? {
        let rpu = nal.withUnsafeBufferPointer { dovi_parse_unspec62_nalu($0.baseAddress, $0.count) }
        defer { dovi_rpu_free(rpu) }
        guard dovi_rpu_get_error(rpu) == nil,
              dovi_convert_rpu_with_mode(rpu, profile81Mode) == 0,
              let written = dovi_write_unspec62_nalu(rpu) else { return nil }
        defer { dovi_data_free(written) }
        return Array(UnsafeBufferPointer(start: written.pointee.data, count: Int(written.pointee.len)))
    }
}
