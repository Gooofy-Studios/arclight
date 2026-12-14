import Foundation

final class ProfileSevenConverter {
    private let nalLengthSize: Int
    private let rewritesRPU: Bool

    init(nalLengthSize: Int, rewritesRPU: Bool) {
        self.nalLengthSize = nalLengthSize
        self.rewritesRPU = rewritesRPU
    }

    func convert(_ accessUnit: Data) -> Data {
        var output: [UInt8] = []
        output.reserveCapacity(accessUnit.count)
        for nal in HEVCNalUnits.split([UInt8](accessUnit), lengthSize: nalLengthSize) {
            if let converted = convertNal(nal) {
                output.append(contentsOf: bigEndian(converted.count, size: nalLengthSize))
                output.append(contentsOf: converted)
            }
        }
        return Data(output)
    }

    private func convertNal(_ nal: ArraySlice<UInt8>) -> ArraySlice<UInt8>? {
        let header = HEVCNalHeader(nal)
        if header.isEnhancementLayer { return nil }
        guard header.isRPU, rewritesRPU else { return nal }
        return RpuRewriter.convertToProfile81(nal)?[...]
    }
}
