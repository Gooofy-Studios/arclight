# Competitive analysis

I put this together in December 2026.

Legend: ✅ supported · ⚠️ partial or limited · ❌ not supported · ? unknown

## Landscape

| App                             | Maker              | Model                                                                         | Platforms                                                 |
|---------------------------------|--------------------|-------------------------------------------------------------------------------|-----------------------------------------------------------|
| **Infuse**                      | Firecore           | Freemium, Pro subscription or lifetime                                        | iOS, iPadOS, macOS, tvOS, visionOS                        |
| **VidHub**                      | OKA Apps           | Freemium, VIP subscription or lifetime (some lifetime tiers are per-platform) | iOS, iPadOS, macOS, tvOS, Android, Android TV             |
| **Emby / Jellyfin / Plex apps** | Server vendors     | Bundled with the server (Emby Premiere / Plex Pass for some features)         | Everywhere, quality varies by platform                    |
| **Swiftfin / Findroid**         | Jellyfin community | Free, open source                                                             | Swiftfin: iOS, tvOS. Findroid: Android                    |
| **Kodi**                        | Community          | Free, open source                                                             | Android, Windows, macOS, Linux (no tvOS on the App Store) |

## Feature comparison

| Feature                                     | Infuse                             | VidHub                             | Server apps                                   | Arclight target                                            |
|---------------------------------------------|------------------------------------|------------------------------------|-----------------------------------------------|------------------------------------------------------------|
| Emby / Jellyfin / Plex                      | ✅                                  | ✅                                  | Own server only                               | ✅                                                          |
| SMB / NFS / WebDAV / FTP                    | ✅                                  | ✅                                  | ❌                                             | ✅ (NFS later)                                              |
| Cloud drives                                | ✅                                  | ✅                                  | ❌                                             | Later                                                      |
| Dolby Vision P5 / P8                        | ✅                                  | ✅                                  | ⚠️ varies, often transcoded                   | ✅                                                          |
| Dolby Vision P7 (UHD BD remux)              | ⚠️ converted (verify FEL handling) | ?                                  | ⚠️ often transcoded or HDR10 fallback         | ✅ converted to P8.1 on Apple, native on capable Android TV |
| Atmos via DD+ (E-AC-3 JOC)                  | ✅                                  | ✅                                  | ⚠️                                            | ✅                                                          |
| TrueHD Atmos passthrough                    | ❌ on tvOS (platform limit)         | ❌ on tvOS                          | ⚠️ Android TV only                            | ✅ on Android TV; decoded to multichannel PCM on Apple      |
| Frame rate / dynamic range matching         | ✅ tvOS                             | ✅ tvOS                             | ⚠️                                            | ✅ tvOS, Android TV                                         |
| Playback diagnostics ("why isn't this DV?") | ⚠️ basic info overlay              | ?                                  | ⚠️ server dashboard only                      | ✅ full diagnostics HUD with explanations                   |
| Automatic intro / credits skip              | ✅ (8.1.5+)                         | ?                                  | ✅ with server markers                         | ✅                                                          |
| Multiple user profiles                      | ⚠️ Apple TV only (8.2+)            | ?                                  | ✅                                             | ✅                                                          |
| Parental controls                           | ❌ (user request)                   | ?                                  | ✅ server-side                                 | ✅ per profile                                              |
| Extras (trailers, featurettes)              | ⚠️ (user request)                  | ?                                  | ✅                                             | ✅                                                          |
| Live TV / DVR                               | ❌ (verify)                         | ?                                  | ✅                                             | Later                                                      |
| Watch together (SyncPlay)                   | ❌                                  | ?                                  | ✅ Jellyfin, Plex                              | Later                                                      |
| Offline downloads                           | ✅                                  | ?                                  | ✅                                             | Later                                                      |
| Trakt sync                                  | ✅                                  | ?                                  | Plugin                                        | ✅                                                          |
| Merge one title across several servers      | ⚠️                                 | ?                                  | ❌                                             | ✅ with automatic best-version pick                         |
| One purchase across Apple **and** Android   | ❌ (Apple only)                     | ⚠️ via account binding             | n/a                                           | ✅                                                          |
| Music library                               | ❌                                  | ?                                  | ✅                                             | Later                                                      |
| Windows / Linux app                         | ❌                                  | ❌ (verify)                         | ✅ (Plex, Jellyfin Media Player, Emby Theater) | ✅ after launch                                             |
| Web app                                     | ❌                                  | ❌                                  | ✅ (server web clients)                        | ✅ after launch, best effort                                |
| Account without email                       | n/a (no accounts)                  | ❌ binds WeChat / Google / Apple ID | ❌                                             | ✅ account number                                           |
| Buy on the web                              | ❌                                  | ?                                  | ✅ (Emby Premiere, Plex Pass)                  | ✅ Paddle                                                   |

## Where Infuse is strong

Infuse has years of polish on Apple platforms, direct play that just works, a long list of sources
including cloud drives, and a lot of quiet fixes for weird files. We won't match that in v1, so
Arclight has to stand out on what Infuse doesn't do.

## Where we can win

**Platforms.** Infuse is Apple-only. If your TV is an Nvidia Shield or a Google TV, there's nothing
at that level. VidHub runs on Android, but moving a purchase across means binding a separate account
by hand. Neither has a Windows, Linux or web app.

**Privacy.** An Arclight account is a number. No email, no Apple or Google ID, nothing to leak.

**Explaining what's going on.** No player tells you its playback path. That's exactly what pushed me
to start this: Emby renders my DV badly and gives me no hint why. A HUD that says "DV Profile 7 →
converted to 8.1 → hardware decoder → TV in DV mode", or "your TV didn't report DV, so you're seeing
the HDR10 base layer", would have been helpful.

**More than one server.** If you have a 4K server and a 1080p one, or Plex plus a NAS, you see every
movie twice. We merge them into one title with several versions and pick the one the current device
plays best.

**Families.** Kid profiles and parental controls on every platform. Infuse only has profiles on
Apple TV.

**Things people keep asking Infuse for.** Extras, separate intro and credits skip, Live TV and
SyncPlay.

## Sources

- [Infuse 8.1 release](https://community.firecore.com/t/infuse-8-1-now-available/54038/1), [Infuse 8.4.7 release](https://community.firecore.com/t/infuse-8-4-7-now-available/60103), [Firecore release notes](https://firecore.com/releases)
- [Firecore upcoming features](https://community.firecore.com/t/upcoming-features-updated-8-14-26/12345/1)
- [Infuse: automatically skip intros](https://community.firecore.com/t/automatically-skip-intros/45953), [Jellyfin skip intro request](https://community.firecore.com/t/support-skip-intro-for-jellyfin/37841/15.md)
- [Infuse DV profile 7 & 8 thread](https://community.firecore.com/t/dolby-vision-profile-7-8-support-ts-mkv-files/19713?page=100)
- [VidHub on the App Store](https://apps.apple.com/app/id1659622164), [VidHub cross-platform guide](https://okaapps.com/blog/68b18104bbd93f236a27b62e)
