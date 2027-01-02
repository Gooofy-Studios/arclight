# Playback pipeline

This is the core of Arclight: getting Dolby Vision and Atmos from the file to the TV and receiver
intact. The Apple direct-play engine is the riskiest piece, so it's the first thing we build.

## Why the native pipeline

A media file has two layers: the **container** (MKV, MP4, TS) and the **streams** inside it (HEVC
video with a DV RPU, E-AC-3 audio, PGS subtitles).

- The platform's hardware decoders and display pipeline handle the **streams** correctly: they
  switch the TV into DV mode, pass HDR metadata through, and bitstream Atmos.
- The platform's high-level players don't accept every **container**. `AVPlayer` only plays MP4, MOV
  and HLS, not MKV.

So we split the job. We read (demux) the container ourselves and hand the compressed streams to the
platform's low-level renderers. As far as I can tell, that's what Infuse and VidHub do on Apple too.

| Platform       | Who demuxes                               | Who decodes and renders                              |
|----------------|-------------------------------------------|------------------------------------------------------|
| Apple          | FFmpeg `libavformat` (ours)               | AVFoundation, VideoToolbox                           |
| Android        | Media3 extractors                         | MediaCodec                                           |
| Windows, Linux | libmpv (FFmpeg inside)                    | libmpv with hardware decoding (D3D11, VA-API, NVDEC) |
| Web            | The browser, or the server (remux to HLS) | The browser's `<video>` element                      |

![Playback pipeline](../diagrams/playback-pipeline.svg)

## Playback planner (shared code)

Before anything plays, the shared planner decides how. It runs in KMP so every platform makes the
same decision for the same input.

**Inputs**

- `MediaItem` with its `MediaVersion`s and streams (codec, profile, DV profile/level/compatibility
  ID, bit depth, audio channels, Atmos flag)
- `DeviceCapabilities` reported by the platform engine (decoders, DV support, HDR types of the
  connected display, audio passthrough formats from HDMI/EDID)
- User preferences (audio language, subtitle mode, max bitrate on remote connections)

**Output:** a `PlaybackPlan`

```kotlin
data class PlaybackPlan(
    val version: MediaVersion,
    val method: PlaybackMethod,         // DirectPlay, ServerRemux, ServerTranscode
    val video: VideoPlan,               // passthrough / DV conversion / transcode
    val audio: AudioPlan,               // passthrough / local decode / server transcode
    val subtitle: SubtitlePlan?,        // render locally / burn-in on server
    val displayMode: DisplayModeRequest,// frame rate + dynamic range
    val reasons: List<PlanReason>,      // shown in the diagnostics HUD
)
```

See the decision flow in [workflows → playback](../workflows.md#playback).

## Video path

### Dolby Vision handling

| Source profile               | What it contains                           | Apple                                             | Android TV (DV SoC)                           |
|------------------------------|--------------------------------------------|---------------------------------------------------|-----------------------------------------------|
| **P5**                       | Single layer, IPT-PQ-C2, no HDR10 fallback | Pass through                                      | Pass through                                  |
| **P8.1**                     | Single layer, HDR10-compatible base        | Pass through                                      | Pass through                                  |
| **P8.4**                     | Single layer, HLG-compatible base          | Pass through                                      | Pass through                                  |
| **P7 MEL**                   | Dual layer, minimal enhancement layer      | Convert RPU to P8.1, drop EL                      | Native or convert                             |
| **P7 FEL**                   | Dual layer, full enhancement layer         | Convert RPU to P8.1, drop EL (small quality loss) | Native on SoCs with FEL support, else convert |
| **No DV support on display** |                                            | Play the HDR10 base layer and report it           | Same                                          |

**Desktop:** no consumer Dolby Vision output on Windows or Linux. libmpv (through libplacebo) reads
the RPU and tone-maps DV to HDR10 when the display is in HDR mode, or to SDR otherwise. That's the
right picture, just not DV mode on the TV, and the HUD says so.

**Web:** DV only where the browser decodes it (Safari on Macs with HDR displays, over HLS / fMP4).
Everywhere else the base layer, or a server transcode for P5.

**P7 → P8.1 conversion** happens per access unit while demuxing:

1. Read the RPU NAL unit (type 62) from each base-layer access unit.
2. Rewrite the RPU to profile 8.1 with libdovi, dovi_tool's library (mode 2: the luma and chroma
   mapping curves become no-ops, so the base layer is shown as is with the DV dynamic metadata).
3. Drop enhancement layer NAL units: layer ID 1, or NAL type 63 wrappers in single-track MKV and MP4
   files, which is how most remuxes store it.
4. Rewrite the DV configuration record (`dvcC`/`dvvC`) to profile 8, BL compatibility ID 1.

It's byte shuffling on compressed data, no re-encoding, so it costs almost nothing.

For MEL nothing is lost. For FEL we lose what the enhancement layer added, which varies by title, so
there's a setting to play the HDR10 base layer instead (see [features](../product/03-features.md)).

### Apple engines

Apple has two engines behind the same `PlayerEngine` interface. The plan's method picks one:

| Plan method              | Engine                                                     | Why                                                                                         |
|--------------------------|------------------------------------------------------------|---------------------------------------------------------------------------------------------|
| Direct play              | **Direct-play engine** (below)                             | Full control over DV, audio and subtitles; works for every source, including SMB and WebDAV |
| Server remux / transcode | **HLS engine**: `AVPlayer` playing the server's HLS stream | Servers always return remux and transcode output as HLS, which AVPlayer handles natively    |

The direct-play engine is the primary path and is built first. The HLS engine comes next; it's
needed regardless, as the fallback whenever a stream can't be direct played. The diagnostics
HUD shows which engine is active.

HLS engine limits, which is why it's only the fallback: no TrueHD, DTS, PGS or ASS in AVPlayer HLS
(the server transcodes audio and burns in subtitles), and DV survives only if the server writes
correct DV signaling into its fMP4 segments.

#### Direct-play engine

![Apple direct-play engine](../diagrams/apple-direct-play-engine.svg)

- `AVSampleBufferDisplayLayer` decodes with VideoToolbox in hardware and handles DV and HDR
  presentation.
- The DV configuration goes into the format description's sample description extension atoms, the
  same way an MP4 file declares it.
- The format description uses codec type `dvh1` with `hvcC` plus `dvcC` (profile 7 and below) or
  `dvvC` (profile 8 and up). Without DV it's plain `hvc1` with the HDR10 colour, mastering display
  and content light extensions.
- Files tagged `hev1` / `dvhe` may ship an empty `hvcC` and carry VPS/SPS/PPS only in the stream. The
  engine rebuilds `hvcC` from the first keyframe, otherwise VideoToolbox decodes nothing at all.
- Before the first frame the engine checks `VTIsHardwareDecodeSupported(kCMVideoCodecType_DolbyVisionHEVC)`
  and creates a throwaway `VTDecompressionSession` with the format description. If either fails, it
  plays the HDR10 base layer and the HUD says why.
- `AVSampleBufferRenderSynchronizer` keeps the video layer, the audio renderer and the subtitle
  overlay on one clock.
- E-AC-3 (including Atmos JOC) and AC-3 go to `AVSampleBufferAudioRenderer` still compressed. iOS
  renders Atmos spatially on the built-in speakers and AirPods/Beats; other Bluetooth headphones get a
  stereo downmix.
- tvOS display matching: set `AVDisplayManager.preferredDisplayCriteria` with the content's frame
  rate and format description before the first frame, and reset it on exit.

### Android engine

- Media3 / ExoPlayer has its own Matroska, MP4 and TS extractors, so no FFmpeg demuxer is needed.
- DV goes through the `video/dolby-vision` MediaCodec decoder when present; otherwise Media3 falls
  back to the HEVC base layer. P7 conversion is a custom extractor wrapper.
- Frame rate: `Surface.setFrameRate` (Android 11+) or `preferredDisplayModeId` on older Android TV
  builds.
- HDR capability: `Display.getHdrCapabilities` / `Display.Mode.getSupportedHdrTypes`.

### Desktop engine (Windows, Linux)

- libmpv, LGPL build, loaded through JNA from the JVM app. Video is drawn with the mpv render API
  into the Compose window.
- Hardware decoding: D3D11VA on Windows, VA-API / NVDEC on Linux.
- HDR: on Windows, mpv outputs HDR10 when Windows HDR is on (`target-colorspace-hint`). On Linux it
  depends on the compositor (KDE Plasma 6 and recent GNOME have HDR on Wayland).
- Audio passthrough over HDMI: WASAPI exclusive mode on Windows, ALSA on Linux
  (`audio-spdif=ac3,eac3,truehd,dts-hd`).
- Frame rate matching: our own code switches the display mode (Windows `ChangeDisplaySettingsEx`,
  Linux through the compositor where possible). Best effort.
- Most of the planner's work is easy here: libmpv opens anything, so the plan is almost always
  direct play.

### Web engine

- The browser's `<video>` element. Direct play only when the browser supports the container and
  codecs (MP4 / WebM with H.264, HEVC, VP9 or AV1, depending on browser and OS).
- Everything else (MKV, most UHD remuxes): ask the server for HLS and play it with hls.js over Media
  Source Extensions (native HLS on Safari).
- Later experiment: demux MKV in the browser (FFmpeg compiled to Wasm) and feed fMP4 segments to
  MSE, so remuxes direct-play without the server. Promising, but heavy.
- Network limits: browsers block `http://192.168.x.x` from an `https://` page, and SMB isn't
  reachable at all. The web app works with Plex (HTTPS through plex.direct), and Jellyfin/Emby
  behind HTTPS with CORS allowed.
- Audio: E-AC-3 only on browsers that ship a decoder (Safari, Edge on Windows). No passthrough.
  Otherwise the server transcodes audio.

## Audio path

| Source track             | Apple                                                                | Android TV                                                      | Desktop               | Web                                                   |
|--------------------------|----------------------------------------------------------------------|-----------------------------------------------------------------|-----------------------|-------------------------------------------------------|
| E-AC-3 + JOC (DD+ Atmos) | Pass compressed to `AVSampleBufferAudioRenderer` → Atmos             | `ENCODING_E_AC3_JOC` passthrough                                | Passthrough           | Browser decode where available, else server transcode |
| AC-3                     | Passthrough                                                          | Passthrough                                                     | Passthrough           | Same as above                                         |
| TrueHD (incl. Atmos)     | Decode with libavcodec → up to 7.1 LPCM. **Atmos lost** (tvOS limit) | `ENCODING_DOLBY_TRUEHD` passthrough if the sink supports it     | Passthrough over HDMI | Server transcode                                      |
| DTS / DTS-HD MA / DTS:X  | Decode → LPCM                                                        | Passthrough if supported, else decode (Media3 FFmpeg extension) | Passthrough or decode | Server transcode                                      |
| AAC / FLAC / Opus        | Native or decode → PCM                                               | Native                                                          | Native                | Native (FLAC/Opus browser-dependent)                  |

The planner prefers tracks in this order, based on what the current device can output: lossless
passthrough → Atmos passthrough → lossless decoded → lossy. That's why Apple TV usually picks a DD+
Atmos track over TrueHD when both exist.

Passthrough capability comes from the HDMI sink: `AVAudioSession` route data on Apple,
`AudioCapabilities` on Android, the audio device's supported formats through libmpv on desktop.
Browsers can't pass anything through.

## Subtitle path

| Format         | Rendering                                                      |
|----------------|----------------------------------------------------------------|
| SRT, WebVTT    | Native text rendering in a shared style model                  |
| ASS / SSA      | libass → bitmaps → overlay layer                               |
| PGS, VobSub    | libavcodec subtitle decoder → bitmaps → overlay layer          |
| Server burn-in | Last resort, forces a server transcode, and the HUD reports it |

All overlays render in the UI layer above the video, synced to the render clock, so they never force
a transcode. On desktop, libmpv renders subtitles itself (it bundles libass). On the web, text
subtitles use WebVTT tracks; ASS uses a Wasm build of libass (JASSUB-style); PGS needs a canvas
renderer or server burn-in.

## I/O

- HTTP sources use range requests with a read-ahead buffer sized for UHD remux bitrates (100+ Mbps
  peaks).
- SMB and WebDAV go through a shared `ByteSource` interface, implemented natively per platform. The
  JVM desktop app reuses Android's smbj implementation. No SMB on the web.
- Seeking uses the container index (MKV Cues) and avoids linear scans.

## Diagnostics HUD

Every engine reports a `PlaybackDiagnostics` snapshot to shared code once per second:

| Section | Fields                                                                                           |
|---------|--------------------------------------------------------------------------------------------------|
| Plan    | Method, chosen version, reason codes                                                             |
| Video   | Codec, resolution, bit depth, DV profile in → out, HDR format, decoder (HW / SW), dropped frames. On Apple also whether the decoded frame carries DV metadata (`DolbyVisionRPUData`), which is the only on-device proof that DV took effect |
| Display | Requested vs actual frame rate and dynamic range                                                 |
| Audio   | Track codec, channels, Atmos, passthrough / decoded / transcoded, output device                  |
| Network | Current and average bitrate, buffer level, connection type (local / remote / relay)              |

Reason codes map to plain-language messages, for example:

- `DISPLAY_NO_DV`: "Your TV didn't report Dolby Vision support. Playing the HDR10 base layer."
- `TRUEHD_NO_PASSTHROUGH_TVOS`: "Apple TV can't pass TrueHD through. Decoding to 7.1 PCM, so Atmos
  isn't available."
- `DV_P7_CONVERTED`: "Dolby Vision Profile 7 converted to Profile 8.1."

## Licensing

- FFmpeg is LGPL-built (no `--enable-gpl`, no x264/x265) and dynamically linked as a framework /
  shared library, so the App Store build complies with the LGPL.
- libass (ISC) is fine under the same rules.
- libmpv is GPL by default; we build it with `-Dgpl=false` (LGPL) and ship it as a separate shared
  library next to the desktop app.
- hls.js is Apache 2.0.
- Dolby Vision decoding always happens in the platform's licensed decoders. We never decode DV
  ourselves, we only rewrite metadata.

## Open technical risks

| Risk                                                                       | Mitigation                                                                                                                        |
|----------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------|
| Building `CMVideoFormatDescription` with DV that AVFoundation accepts      | Proven in the [DV spike](../../spikes/dv-spike/README.md) on iPad and iPhone: P5, P8.1, P8.4 and P7 MEL/FEL converted to P8.1, synthetic and real files up to 4K60. Still to confirm on an Apple TV 4K |
| A/V sync and seeking accuracy with a custom demuxer                        | Spike: one `AVSampleBufferRenderSynchronizer`, sync confirmed by eye and ear, seeks land on target. Still to fix: about 5–10 dropped frames per seek |
| Dolby licensing of P7 → P8.1 conversion                                    | At least one player reportedly removed it over licensing concerns. Check with a lawyer or Dolby before launch; the HDR10 base layer is the fallback if we can't ship it |
| P7 FEL picture after conversion                                            | Dropping the FEL loses detail on some titles. Offer "prefer HDR10" per title and globally; test with real UHD Blu-ray remuxes |
| Android SoC fragmentation for DV and passthrough                           | Test on phones, tablets and TVs with and without DV decoders: Google TV sets, Shield, Chromecast with Google TV, Fire TV 4K Max, Google TV Streamer |
| Memory and CPU on low-end TV boxes                                         | Profile before launch; cap read-ahead buffers by device class                                                                     |
| Embedding libmpv video in a Compose Desktop window                         | Spike at the start of the desktop milestone; fallback is a native child window owned by mpv                                       |
| Web reaching home servers (mixed content, CORS, local network permissions) | Document HTTPS setups; Plex works out of the box; treat web as best effort                                                        |
| Kotlin/Wasm and Compose for web maturity                                   | Keep web last in the platform order; only pick `commonMain` libraries that already support Wasm                             |
