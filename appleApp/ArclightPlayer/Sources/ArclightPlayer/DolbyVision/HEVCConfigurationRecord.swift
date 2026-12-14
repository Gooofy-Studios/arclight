import Foundation

enum HEVCConfigurationRecord {
    private static let headerSize = 22

    static func nalLengthSize(_ hvcC: Data) -> Int {
        Int(hvcC[hvcC.startIndex + 21] & 0x03) + 1
    }

    static func isValid(_ hvcC: Data) -> Bool {
        hvcC.count > headerSize && hvcC[hvcC.startIndex] == 1
    }

    static func hasParameterSets(_ hvcC: Data) -> Bool {
        hvcC[hvcC.startIndex + headerSize] > 0
    }

    static func removingEnhancementLayer(_ hvcC: Data) -> Data {
        let bytes = [UInt8](hvcC)
        let arrays = parameterSetArrays(bytes).compactMap { array in
            let kept = array.nalUnits.filter { HEVCNalHeader($0).layerID == 0 }
            return kept.isEmpty ? nil : ParameterSetArray(header: array.header, nalUnits: kept)
        }
        return serialize(header: bytes[0..<headerSize], arrays: arrays)
    }

    static func withParameterSets(_ hvcC: Data, from accessUnit: Data) -> Data {
        let nalUnits = HEVCNalUnits.split([UInt8](accessUnit), lengthSize: nalLengthSize(hvcC))
        let arrays = HEVCNalHeader.parameterSetTypes.compactMap { type -> ParameterSetArray? in
            let matching = nalUnits.filter { HEVCNalHeader($0).type == type && HEVCNalHeader($0).layerID == 0 }
            return matching.isEmpty ? nil : ParameterSetArray(header: 0x80 | UInt8(type), nalUnits: matching)
        }
        return serialize(header: [UInt8](hvcC)[0..<headerSize], arrays: arrays)
    }

    private struct ParameterSetArray {
        let header: UInt8
        let nalUnits: [ArraySlice<UInt8>]
    }

    private static func parameterSetArrays(_ bytes: [UInt8]) -> [ParameterSetArray] {
        var reader = headerSize
        let arrayCount = Int(bytes[reader])
        reader += 1

        var arrays: [ParameterSetArray] = []
        for _ in 0..<arrayCount {
            let header = bytes[reader]
            let nalCount = Int(bytes[reader + 1]) << 8 | Int(bytes[reader + 2])
            reader += 3
            var nalUnits: [ArraySlice<UInt8>] = []
            for _ in 0..<nalCount {
                let length = Int(bytes[reader]) << 8 | Int(bytes[reader + 1])
                nalUnits.append(bytes[(reader + 2)..<(reader + 2 + length)])
                reader += 2 + length
            }
            arrays.append(ParameterSetArray(header: header, nalUnits: nalUnits))
        }
        return arrays
    }

    private static func serialize(header: ArraySlice<UInt8>, arrays: [ParameterSetArray]) -> Data {
        var output = Array(header)
        output.append(UInt8(arrays.count))
        for array in arrays {
            output.append(array.header)
            output.append(contentsOf: bigEndian(array.nalUnits.count, size: 2))
            for nal in array.nalUnits {
                output.append(contentsOf: bigEndian(nal.count, size: 2))
                output.append(contentsOf: nal)
            }
        }
        return Data(output)
    }
}
