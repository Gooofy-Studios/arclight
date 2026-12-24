# Arclight

A video player for your own media library, for Emby, Jellyfin and Plex on iPhone, iPad and Android. The
plan, the architecture and the decisions behind them are in [docs](docs/README.md).

## What's here

| Path                      | What it is                                                                   |
|---------------------------|------------------------------------------------------------------------------|
| `shared/`                 | Kotlin Multiplatform core: models, connectors, view models, playback planner |
| `ui-compose/`             | Compose screens used by the Android app                                      |
| `androidApp/`             | Android app with the Media3 player                                           |
| `appleApp/Arclight`       | SwiftUI app for iPhone and iPad                                              |
| `appleApp/ArclightPlayer` | Swift package with the FFmpeg + AVFoundation Dolby Vision player             |
| `build-logic/`            | Gradle convention plugins                                                    |
| `supabase/`               | Database, access rules and functions for accounts and sync                   |
| `spikes/`                 | Throwaway experiments, kept for reference                                    |

## What works so far

Add an Emby, Jellyfin or Plex server, browse its libraries and folders, and play a movie or episode. On iPhone and
iPad, playback goes through our own player, so Dolby Vision (including converted P7) and Atmos
work the way the [DV spike](spikes/dv-spike/README.md) proved. On Android, Media3 plays the file
directly from the server.

## Building

You need JDK 21 or newer, Android Studio with SDK platform 37.1, and Xcode 26 or newer.

Android:

```bash
./gradlew :androidApp:installDebug
```

Shared unit tests:

```bash
./gradlew testAndroidHostTest
```

iPhone and iPad: get the player binaries once, then open `appleApp/Arclight.xcodeproj` and run.
Xcode builds the shared Kotlin framework itself.

```bash
appleApp/ArclightPlayer/scripts/fetch-binaries.sh
```

That downloads FFmpeg and libdovi from the GitHub release named in
`appleApp/ArclightPlayer/binaries.version`. To build them from source instead, run
`build-ffmpeg.sh` and `build-libdovi.sh` in the same folder (needs Rust and cargo-c). To publish a
new version, bump `binaries.version` and run the "Player binaries" workflow on GitHub.

FFmpeg is built LGPL-only and linked dynamically, so the App Store build complies with the LGPL.

### Your own keys

The app builds and plays without any keys. Accounts, purchases, Trakt and crash reports stay off until
you add your own. Create `Services.local.xcconfig` in the root folder and set the values you need from
`Services.xcconfig`. Git ignores the file.

## License

Arclight is source-available, not open source: you can read, build, change and share it for
noncommercial purposes. Commercial use and AI training aren't allowed. The full terms are in
[LICENSE.md](LICENSE.md). To help out, read [CONTRIBUTING.md](CONTRIBUTING.md), and report security
problems as described in [SECURITY.md](SECURITY.md).
