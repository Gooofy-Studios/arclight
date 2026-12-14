import Foundation

enum HEVCNalUnits {
    static func split(_ accessUnit: [UInt8], lengthSize: Int) -> [ArraySlice<UInt8>] {
        var nalUnits: [ArraySlice<UInt8>] = []
        var reader = 0
        while reader + lengthSize <= accessUnit.count {
            let length = accessUnit[reader..<(reader + lengthSize)].reduce(0) { $0 << 8 | Int($1) }
            let start = reader + lengthSize
            reader = start + length
            guard length >= 2, reader <= accessUnit.count else { break }
            nalUnits.append(accessUnit[start..<reader])
        }
        return nalUnits
    }

    static func containsRPU(_ accessUnit: Data, lengthSize: Int) -> Bool {
        split([UInt8](accessUnit), lengthSize: lengthSize).contains { HEVCNalHeader($0).isRPU }
    }
}

struct HEVCNalHeader {
    static let parameterSetTypes = [32, 33, 34]
    private static let unspecified62 = 62
    private static let unspecified63 = 63

    let type: Int
    let layerID: Int

    init<C: Collection<UInt8>>(_ nal: C) where C.Index == Int {
        let first = Int(nal[nal.startIndex])
        let second = Int(nal[nal.startIndex + 1])
        type = (first >> 1) & 0x3F
        layerID = (first & 0x01) << 5 | second >> 3
    }

    var isEnhancementLayer: Bool { layerID > 0 || type == Self.unspecified63 }
    var isRPU: Bool { type == Self.unspecified62 }
}
