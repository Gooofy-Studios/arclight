import CFFmpeg
import Foundation

final class ProfileSevenConverter {
    struct Stats {
        var accessUnits = 0
        var rpusConverted = 0
        var rpuFailures = 0
        var enhancementNalsDropped = 0
        var lastError: String?
    }

    private let nalLengthSize: Int
    private let rewritesRPU: Bool
    private(set) var stats = Stats()

    init(nalLengthSize: Int, rewritesRPU: Bool) {
        self.nalLengthSize = nalLengthSize
        self.rewritesRPU = rewritesRPU
    }

    func convert(_ accessUnit: Data) -> Data {
        stats.accessUnits += 1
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
        if header.isEnhancementLayer {
            stats.enhancementNalsDropped += 1
            return nil
        }
        guard header.isRPU, rewritesRPU else { return nal }

        switch RpuRewriter.convertToProfile81(nal) {
        case .success(let rewritten):
            stats.rpusConverted += 1
            return rewritten[...]
        case .failure(let error):
            stats.rpuFailures += 1
            stats.lastError = error.message
            return nil
        }
    }
}
