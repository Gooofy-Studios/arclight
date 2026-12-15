import CFFmpeg
import CoreMedia
import Foundation

enum AnnexB {
    private static let lengthSize = 4

    static func startsWithStartCode(_ data: Data) -> Bool {
        let bytes = data.prefix(4)
        return bytes.starts(with: [0, 0, 1]) || bytes.starts(with: [0, 0, 0, 1])
    }

    static func lengthPrefixed(_ data: Data) -> Data {
        var output = Data(capacity: data.count + lengthSize)
        for nal in nalUnits([UInt8](data)) {
            output.append(contentsOf: bigEndian(nal.count, size: lengthSize))
            output.append(contentsOf: nal)
        }
        return output
    }

    static func configurationRecord(codecID: AVCodecID, from accessUnits: [Data]) -> Data? {
        let nalUnits = accessUnits.flatMap { nalUnits([UInt8]($0)) }
        switch codecID {
        case AV_CODEC_ID_H264: return record(parameterSets(nalUnits, types: [7, 8], type: { Int($0 & 0x1F) }), atom: "avcC", make: makeH264Format)
        case AV_CODEC_ID_HEVC: return record(hevcParameterSets(nalUnits), atom: "hvcC", make: makeHEVCFormat)
        default: return nil
        }
    }

    private static func nalUnits(_ bytes: [UInt8]) -> [ArraySlice<UInt8>] {
        let starts = startCodeEnds(bytes)
        return starts.indices.compactMap { index in
            let end = index + 1 < starts.count ? startCodeBegin(bytes, before: starts[index + 1]) : bytes.count
            let nal = bytes[starts[index]..<end]
            return nal.isEmpty ? nil : nal
        }
    }

    private static func startCodeEnds(_ bytes: [UInt8]) -> [Int] {
        var ends: [Int] = []
        var index = 0
        while index + 2 < bytes.count {
            if bytes[index] == 0, bytes[index + 1] == 0, bytes[index + 2] == 1 {
                ends.append(index + 3)
                index += 3
            } else {
                index += 1
            }
        }
        return ends
    }

    private static func startCodeBegin(_ bytes: [UInt8], before end: Int) -> Int {
        var begin = end - 3
        while begin > 0, bytes[begin - 1] == 0 { begin -= 1 }
        return begin
    }

    private static func hevcParameterSets(_ nalUnits: [ArraySlice<UInt8>]) -> [ArraySlice<UInt8>] {
        let baseLayer = nalUnits.filter { $0.count >= 2 && HEVCNalHeader($0).layerID == 0 }
        return parameterSets(baseLayer, types: HEVCNalHeader.parameterSetTypes) { Int($0 >> 1 & 0x3F) }
    }

    private static func parameterSets(_ nalUnits: [ArraySlice<UInt8>], types: [Int], type: (UInt8) -> Int) -> [ArraySlice<UInt8>] {
        types.flatMap { wanted in unique(nalUnits.filter { type($0[$0.startIndex]) == wanted }) }
    }

    private static func unique(_ nalUnits: [ArraySlice<UInt8>]) -> [ArraySlice<UInt8>] {
        nalUnits.reduce(into: []) { kept, nal in
            if !kept.contains(where: { $0.elementsEqual(nal) }) { kept.append(nal) }
        }
    }

    private static func record(
        _ parameterSets: [ArraySlice<UInt8>],
        atom: String,
        make: (UnsafePointer<UnsafePointer<UInt8>>, UnsafePointer<Int>, Int) -> CMVideoFormatDescription?
    ) -> Data? {
        guard !parameterSets.isEmpty else { return nil }
        let buffers = parameterSets.map { Array($0) }
        let pointers = buffers.map { buffer in
            let pointer = UnsafeMutablePointer<UInt8>.allocate(capacity: buffer.count)
            pointer.initialize(from: buffer, count: buffer.count)
            return pointer
        }
        defer { pointers.forEach { $0.deallocate() } }
        let sizes = buffers.map(\.count)
        let format = pointers.map { UnsafePointer($0) }.withUnsafeBufferPointer { pointerBuffer in
            sizes.withUnsafeBufferPointer { make(pointerBuffer.baseAddress!, $0.baseAddress!, buffers.count) }
        }
        guard let format,
              let atoms = CMFormatDescriptionGetExtension(format, extensionKey: kCMFormatDescriptionExtension_SampleDescriptionExtensionAtoms) as? [String: Any]
        else { return nil }
        return atoms[atom] as? Data
    }

    private static func makeH264Format(_ pointers: UnsafePointer<UnsafePointer<UInt8>>, _ sizes: UnsafePointer<Int>, _ count: Int) -> CMVideoFormatDescription? {
        var format: CMVideoFormatDescription?
        CMVideoFormatDescriptionCreateFromH264ParameterSets(
            allocator: nil, parameterSetCount: count, parameterSetPointers: pointers, parameterSetSizes: sizes,
            nalUnitHeaderLength: Int32(lengthSize), formatDescriptionOut: &format
        )
        return format
    }

    private static func makeHEVCFormat(_ pointers: UnsafePointer<UnsafePointer<UInt8>>, _ sizes: UnsafePointer<Int>, _ count: Int) -> CMVideoFormatDescription? {
        var format: CMVideoFormatDescription?
        CMVideoFormatDescriptionCreateFromHEVCParameterSets(
            allocator: nil, parameterSetCount: count, parameterSetPointers: pointers, parameterSetSizes: sizes,
            nalUnitHeaderLength: Int32(lengthSize), extensions: nil, formatDescriptionOut: &format
        )
        return format
    }
}
