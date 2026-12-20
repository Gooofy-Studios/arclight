import CoreMedia

struct PreparedMedia {
    let demuxer: Demuxer
    let videoPlan: VideoPlan
    var audioPlan: AudioPlan?
    let subtitleDecoder: ImageSubtitleDecoder?
    let boost: VolumeBoost

    init(input: MediaInput, audioStreamIndex: Int?, subtitleStreamIndex: Int?, forcedBaseLayerReason: String?, boost: VolumeBoost, startingAt time: CMTime) throws {
        self.boost = boost
        demuxer = try Demuxer(input: input, audioStreamIndex: audioStreamIndex, subtitleStreamIndex: subtitleStreamIndex)
        videoPlan = try VideoPlanner.plan(for: demuxer.video, forcedBaseLayerReason: forcedBaseLayerReason)
        audioPlan = AudioPlan.make(for: demuxer, boost: boost)
        subtitleDecoder = ImageSubtitleDecoder.make(for: demuxer)
        if time > .zero { demuxer.seek(to: time.seconds) }
    }
}
