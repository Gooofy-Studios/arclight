import CFFmpeg
import AudioToolbox
import CoreMedia

enum SampleBufferFactory {
    static func video(_ data: Data, packet: MediaPacket, format: CMVideoFormatDescription, hidden: Bool) -> CMSampleBuffer? {
        guard let block = blockBuffer(data) else { return nil }
        var timing = CMSampleTimingInfo(duration: packet.duration, presentationTimeStamp: packet.pts, decodeTimeStamp: packet.dts)
        var size = data.count
        var buffer: CMSampleBuffer?
        CMSampleBufferCreateReady(
            allocator: nil, dataBuffer: block, formatDescription: format,
            sampleCount: 1, sampleTimingEntryCount: 1, sampleTimingArray: &timing,
            sampleSizeEntryCount: 1, sampleSizeArray: &size, sampleBufferOut: &buffer
        )
        guard let buffer else { return nil }
        setAttachment(buffer, kCMSampleAttachmentKey_NotSync, !packet.isKeyframe)
        setAttachment(buffer, kCMSampleAttachmentKey_DoNotDisplay, hidden)
        return buffer
    }

    static func pcm(_ samples: Data, frames: Int, pts: CMTime, format: CMAudioFormatDescription) -> CMSampleBuffer? {
        guard let block = blockBuffer(samples) else { return nil }
        var buffer: CMSampleBuffer?
        CMAudioSampleBufferCreateReadyWithPacketDescriptions(
            allocator: nil, dataBuffer: block, formatDescription: format, sampleCount: frames,
            presentationTimeStamp: pts, packetDescriptions: nil, sampleBufferOut: &buffer
        )
        return buffer
    }

    static func audio(_ packet: MediaPacket, format: CMAudioFormatDescription) -> CMSampleBuffer? {
        guard let block = blockBuffer(packet.data) else { return nil }
        var description = AudioStreamPacketDescription(mStartOffset: 0, mVariableFramesInPacket: 0, mDataByteSize: UInt32(packet.data.count))
        var buffer: CMSampleBuffer?
        CMAudioSampleBufferCreateReadyWithPacketDescriptions(
            allocator: nil, dataBuffer: block, formatDescription: format, sampleCount: 1,
            presentationTimeStamp: packet.pts, packetDescriptions: &description, sampleBufferOut: &buffer
        )
        return buffer
    }

    private static func blockBuffer(_ data: Data) -> CMBlockBuffer? {
        var block: CMBlockBuffer?
        guard CMBlockBufferCreateWithMemoryBlock(
            allocator: nil, memoryBlock: nil, blockLength: data.count, blockAllocator: nil,
            customBlockSource: nil, offsetToData: 0, dataLength: data.count, flags: 0, blockBufferOut: &block
        ) == noErr, let block else { return nil }
        let status = data.withUnsafeBytes { bytes in
            CMBlockBufferReplaceDataBytes(with: bytes.baseAddress!, blockBuffer: block, offsetIntoDestination: 0, dataLength: data.count)
        }
        return status == noErr ? block : nil
    }

    private static func setAttachment(_ buffer: CMSampleBuffer, _ key: CFString, _ value: Bool) {
        guard value, let attachments = CMSampleBufferGetSampleAttachmentsArray(buffer, createIfNecessary: true),
              CFArrayGetCount(attachments) > 0 else { return }
        let dictionary = unsafeBitCast(CFArrayGetValueAtIndex(attachments, 0), to: CFMutableDictionary.self)
        CFDictionarySetValue(dictionary, Unmanaged.passUnretained(key).toOpaque(), Unmanaged.passUnretained(kCFBooleanTrue).toOpaque())
    }
}
