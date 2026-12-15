import CoreMedia

struct PreparedMedia {
    let demuxer: Demuxer
    let videoPlan: VideoPlan
    var audioPlan: AudioPlan?
    let subtitleDecoder: ImageSubtitleDecoder?

    init(input: MediaInput, audioStreamIndex: Int?, subtitleStreamIndex: Int?, forcedBaseLayerReason: String?, startingAt time: CMTime) throws {
        demuxer = try Demuxer(input: input, audioStreamIndex: audioStreamIndex, subtitleStreamIndex: subtitleStreamIndex)
        videoPlan = try VideoPlanner.plan(for: demuxer.video, forcedBaseLayerReason: forcedBaseLayerReason)
        audioPlan = AudioPlan.make(for: demuxer)
        subtitleDecoder = ImageSubtitleDecoder.make(for: demuxer)
        if time > .zero { demuxer.seek(to: time.seconds) }
    }
}
