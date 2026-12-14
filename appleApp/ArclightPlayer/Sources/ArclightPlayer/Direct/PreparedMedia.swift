import CoreMedia

struct PreparedMedia {
    let demuxer: Demuxer
    let videoPlan: VideoPlan
    var audioPlan: AudioPlan?

    init(input: MediaInput, audioStreamIndex: Int?, forcedBaseLayerReason: String?, startingAt time: CMTime) throws {
        demuxer = try Demuxer(input: input, audioStreamIndex: audioStreamIndex)
        videoPlan = try VideoPlanner.plan(for: demuxer.video, forcedBaseLayerReason: forcedBaseLayerReason)
        audioPlan = AudioPlan.make(for: demuxer)
        if time > .zero { demuxer.seek(to: time.seconds) }
    }
}
