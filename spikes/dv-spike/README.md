# Dolby Vision spike (Apple direct-play engine)

Throwaway iOS/iPadOS app that proves the riskiest part of the Apple direct-play engine: FFmpeg
demuxes MKV/MP4, we build the Dolby Vision format description ourselves, and AVFoundation's
sample buffer renderers decode and present it. No KMP, no shared code.

## Result

Dolby Vision works through our own demuxer on iPad Pro 13" (M4) and iPhone 15 Pro Max.

| Clip (synthetic, 1080p24) | Path taken                               | Decoder output                                   | Renderers |
|---------------------------|------------------------------------------|--------------------------------------------------|-----------|
| P5 (MKV and MP4)          | DV passthrough, `dvcC` in `dvh1`         | `DolbyVisionRPUData` attached, PQ                | OK        |
| P8.1 (MKV and MP4)        | DV passthrough, `dvvC` in `dvh1`         | `DolbyVisionRPUData` + `DolbyCompatibilityID`, PQ | OK        |
| P7 MEL (MKV)              | P7 → P8.1, every RPU rewritten, EL dropped | `DolbyVisionRPUData` + `DolbyCompatibilityID`, PQ | OK        |
| P7 FEL (MKV)              | P7 → P8.1, every RPU rewritten, EL dropped | `DolbyVisionRPUData` + `DolbyCompatibilityID`, PQ | OK        |
| HDR10 (MKV)               | Plain HEVC, `hvc1`                       | PQ + mastering display + MaxCLL, no DV keys      | OK        |
| P8.1, forced fallback     | HDR10 base layer, `hvc1`                 | PQ, no DV keys                                   | OK        |

Real-world test patterns (from a DV calibration pack, iPad only):

| Clip                                   | Path taken                                  | Decoder output                 | Renderers |
|----------------------------------------|---------------------------------------------|--------------------------------|-----------|
| P7 FEL, CM v4.0, 4K (`hev1`, MP4)      | P7 → P8.1, all RPUs rewritten, EL dropped   | `DolbyVisionRPUData`, 4K PQ    | OK        |
| P5, 3840×912 (`dvhe`, MP4)             | DV passthrough                              | `DolbyVisionRPUData`, PQ       | OK        |
| P8, 3840×912 (`dvhe`, MP4)             | DV passthrough                              | `DolbyVisionRPUData`, PQ       | OK        |

Jellyfin's public 4K60 DV test clips (`media/jellyfin/`, CC BY-SA, 33–51 Mbps, iPad):

| Clip              | Path taken                            | Decoder output                         | Dropped frames in steady playback |
|-------------------|---------------------------------------|----------------------------------------|-----------------------------------|
| 4K60 P5           | DV passthrough, `dvcC`                | `DolbyVisionRPUData`, PQ               | 0 of 704                          |
| 4K60 P8.1         | DV passthrough, `dvvC`, compat 1      | `DolbyVisionRPUData`, PQ               | 0 of 704                          |
| 4K60 P8.4 (HLG)   | DV passthrough, `dvvC`, compat 4      | `DolbyVisionRPUData`, HLG              | 0 of 704                          |

The pattern files first failed: they store VPS/SPS/PPS only in the stream (`hev1`/`dvhe`) with an empty
`hvcC`, and VideoToolbox can't create a decoder from that. The demuxer now rebuilds `hvcC` from the
parameter sets in the first keyframe. Synthetic test media never hit this case.

How we know DV reached the display pipeline: the iPad has no API that reports "DV mode", so the
spike reads the pixel buffer currently on screen (`AVSampleBufferVideoRenderer.displayedPixelBuffer()`,
iOS 18+). For every DV path VideoToolbox attaches `DolbyVisionRPUData` to the decoded frame, and
never for the HDR10 paths. So the decoder took the DV path and handed the RPU to the compositor. EDR
headroom rises above 1.0 during playback (iPad 2.0 of 16.0 potential, iPhone 3.1 to 8.0 of 8.0), so
the panel is in HDR presentation.

Seeking: four scripted seeks per clip (forward, backward, near the end, back into the middle) all
resumed at the target time, with no renderer failures on any clip.

A/V sync: every clip flashes white and beeps at each whole second. On the iPad's speakers, the
flash and beep landed together on the P7 FEL, P8.1 and HDR10 clips, including after manual seeks,
with no visible or audible offset.

Atmos: Dolby's official DD+ Atmos test files (`media/atmos/`, from the Dolby Digital Plus Online
Delivery Kit v1.5) are detected as E-AC-3 JOC and passed compressed to `AVSampleBufferAudioRenderer`
with no errors. On the iPad's speakers the speaker ID voices and the helicopter clearly move between
positions, so the objects are rendered. Spatial rendering happens only on the iPad's speakers or
AirPods/Beats; other Bluetooth headphones get a stereo downmix.

Bitrate stress: a 4K DV P8.1 clip made from a ProRes film trailer with `scripts/make-stress-clip.sh`
(hardware HEVC encode, 46 Mbps average, 76 Mbps peak, 5.1 E-AC-3) played for 60 s on the iPad as DV
with the RPU on every sampled frame. Apple's frame counters showed 20 dropped frames, all during the
four scripted seeks, and none in the 40 s of steady playback after them. The 1080p synthetic clip
drops a similar number around seeks, so those drops come from seeking, not from the bitrate.

### Not verified yet

- **Real film remuxes.** Real 4K P7 FEL with CM v4.0 works as a low-bitrate test pattern, and a
  re-encoded trailer covers the bitrate. A real UHD Blu-ray P7 FEL remux (TrueHD audio, 100 Mbps
  peaks) and a streaming P5 rip are still untested.
- **Frames dropped around seeks.** About 5 per seek at 24 fps, about 10 at 60 fps. Fine for a spike; worth a look in the real engine.
- **DV mode on a TV.** That needs an Apple TV; same AVFoundation path, but HDMI DV signaling is a separate
  step.
- **Runtime fallback.** If the video renderer fails on a DV format, the spike reloads with the HDR10
  base layer. It never failed, so that branch hasn't run.

### Known gaps (fine for a spike)

- No end-of-stream handling: the clock keeps running past the last frame.
- Only `hvcC` HEVC (MKV, MP4). Annex B input (TS) isn't handled.
- MP4s without a `colr` box show "unknown" colour in the overlay; the decoder still reads PQ from the stream.
- Audio: E-AC-3 and AC-3 only. The AAC magic cookie is a guess; TrueHD, DTS and PCM decode aren't
  in scope.
- Unbounded packet queues, local files only (no `AVIOContext` / `ByteSource`).
- P5 has no fallback: without DV, the IPT-PQ-C2 base shows wrong colours.

## What carries over to `appleApp/ArclightPlayer`

| Spike file                                                                    | Fate                                                                                                                                         |
|-------------------------------------------------------------------------------|----------------------------------------------------------------------------------------------------------------------------------------------|
| `scripts/build-ffmpeg.sh`                                                     | Keep. LGPL 2.1+, demux-only, dynamic frameworks with `@rpath` install names. Add TrueHD/DTS decoders and tvOS slices later                  |
| `scripts/build-libdovi.sh`                                                    | Keep. libdovi (MIT) as a static xcframework through cargo-c                                                                                  |
| `DolbyVision/*` (config record, `hvcC` filter, P7 converter, RPU rewriter)    | Move almost unchanged                                                                                                                        |
| `Player/FormatDescriptions.swift`, `SampleBufferFactory.swift`                | Move. `dvh1` + `hvcC` + `dvcC`/`dvvC` atoms, plus colour, mastering display and content light extensions                                     |
| `Player/VideoPlanner.swift`                                                   | Split. The profile decision goes to the shared KMP planner; format validation (`VTDecompressionSessionCreate`) stays in the Apple engine     |
| `Player/FeedLoop.swift`                                                       | Keep the pattern: one serial queue, each renderer pulls, packets for the other stream are parked. Add bounded buffers and EOF                |
| `Player/Demuxer.swift`                                                        | Rewrite around a custom `AVIOContext` on top of `ByteSource` (HTTP, SMB, WebDAV)                                                             |
| `displayedPixelBuffer()` attachment check                                     | Keep as a diagnostics HUD field: "decoder took the DV path"                                                                                  |
| UI, autoplay harness                                                          | Throw away (the harness may live on as a dev-only test target)                                                                               |

Findings for the architecture docs:

- `dvh1` with the DV record as a sample description extension atom is all AVFoundation needs. No
  private API, no `AVPlayer`.
- `VTIsHardwareDecodeSupported(kCMVideoCodecType_DolbyVisionHEVC)` is a reliable capability check
  (yes on the device, no in the Simulator), and `VTDecompressionSessionCreate` makes a cheap check
  before the first frame.
- `hev1`/`dvhe` files can have an empty `hvcC`. The engine must rebuild it from in-band parameter
  sets before creating the format description, or nothing decodes, not even the HDR10 fallback.
- In single-track MKV P7, the EL is carried as NAL type 63 wrappers, not as `nuh_layer_id` 1. The
  converter drops both forms.
- dovi_tool's current "mode 2" sets the luma/chroma mapping to no-op. The old mode 2 behaviour is now
  mode 4. We use mode 2.

## Running it

Needs Xcode 26+, Homebrew, and a signed-in Xcode account (the project uses team `WJ6BVSDK46`).

```bash
brew install rustup dovi_tool mkvtoolnix ffmpeg
```

```bash
export PATH=/opt/homebrew/opt/rustup/bin:$HOME/.cargo/bin:$PATH && rustup default stable && cargo install cargo-c --locked
```

```bash
./scripts/build-ffmpeg.sh && ./scripts/build-libdovi.sh && ./scripts/make-test-media.sh
```

Then open `DVSpike.xcodeproj` and run, or install and run the scripted test on a connected device
(it waits until the device is unlocked and writes `build/diagnostics-<udid>.log`):

```bash
xcodebuild -project DVSpike.xcodeproj -scheme DVSpike -destination 'generic/platform=iOS' -derivedDataPath build/dd -allowProvisioningUpdates build
```

```bash
./scripts/run-device-tests.sh <device-udid>
```

In the app: pick a clip from the app's Documents, subfolders included (`run-device-tests.sh` copies `media/` there), or from Files. The
overlay shows DV profile in → out, path, HDR format, audio path, converter counters, renderer
status, EDR headroom and the attachments on the displayed frame. "Force HDR10 base layer" flips the
fallback path for A/B checks.

`vendor/`, `build/` and `media/` are git-ignored and rebuilt by the scripts.
