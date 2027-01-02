# Architecture overview

## The big picture

One shared Kotlin core, with a playback engine per platform family and two UI toolkits: SwiftUI on
Apple, Compose everywhere else. If it isn't UI and it isn't decoding media, we write it once.

| App          | Platforms                           | UI                                  | Playback engine                                       |
|--------------|-------------------------------------|-------------------------------------|-------------------------------------------------------|
| `appleApp`   | iOS, iPadOS, macOS, tvOS            | SwiftUI                             | FFmpeg demux → AVFoundation (+ AVPlayer HLS fallback) |
| `androidApp` | Android phones, tablets, Android TV | Compose, with separate TV screens   | Media3 / ExoPlayer                                    |
| `desktopApp` | Windows, Linux                      | Compose Multiplatform (JVM)         | libmpv                                                |
| `webApp`     | Any modern browser                  | Compose Multiplatform (Kotlin/Wasm) | Browser `<video>` + MSE / hls.js                      |

v1 ships `appleApp` on iPhone and iPad and `androidApp` on phones and tablets. Android TV comes next, in
the same `androidApp` package. The rest of the table is the long-term plan.

macOS stays on SwiftUI with the Apple engine, because that's where Dolby Vision works properly on a
Mac.

![System overview](../diagrams/system-overview.svg)

## What's shared and what isn't

| Layer              | Shared in KMP                                                                        | Per platform                                                                       |
|--------------------|--------------------------------------------------------------------------------------|------------------------------------------------------------------------------------|
| UI                 | Compose screens for Android phones/tablets, desktop and web (`ui-compose`)           | SwiftUI; Compose screens for Android TV                                            |
| Presentation state | ViewModels, UI state, navigation effects                                             | Binding to the UI framework, navigation                                            |
| Domain             | Library model, playback planner, track selection, version ranking, profile rules     |                                                                                    |
| Data               | Connectors, local DB, Supabase sync, account-number key derivation, RevenueCat, TMDB | SMB client (`expect`/`actual`), secure storage                                     |
| Player contract    | `PlayerEngine`, `DeviceCapabilities`, `PlaybackSession` interfaces                   | Engine implementations                                                             |
| Playback engine    |                                                                                      | Apple: FFmpeg + AVFoundation. Android: Media3. Desktop: libmpv. Web: browser video |
| Platform services  |                                                                                      | Display mode switching, Now Playing, Top Shelf / Watch Next, PiP                   |

The playback planner lives in shared code. Give it a media item and what the device can do, and it
returns a plan: which version, which tracks, direct play or server remux / transcode, and why. The
engines just carry out plans. That way an Apple TV and a Shield make the same call for the same
file, and we can test those calls with plain unit tests.

## Code architecture

Clean MVVM with the usual four layers: core, data, domain and presentation. We organize it by
feature rather than by layer. Each feature is its own Gradle module with `data/`, `domain/` and
`presentation/` packages inside, and anything every feature needs goes in `core`.

![Feature module layers](../diagrams/feature-module-layers.svg)

### Rules

1. Dependencies point inward: `presentation → domain ← data`. Domain is plain Kotlin. No Ktor,
   database or Supabase types in there. Data implements the repository interfaces domain defines.
2. Features never import other features. They only share `core:model` entities and domain
   interfaces.
3. Use cases exist only where there's real logic, like `PlanPlayback`, `RankVersions`,
   `MergeUnifiedLibrary` or `LinkDevice`. For a simple read, the ViewModel calls the repository. We
   don't write use cases that just forward a call.
4. State flows one way. Every ViewModel exposes `StateFlow<UiState>`, an `onAction(action)` entry
   point, and a `Flow<Effect>` for one-off things like navigation or a toast. `UiState` is an
   immutable data class.
5. `appleApp` and `androidApp` hold UI, navigation, the native engines and platform services. No
   business logic.
6. Navigation stays native. A ViewModel emits something like `NavigateToDetail(id)`, and
   `NavigationStack` or Compose Navigation decides how to show it.

### ViewModels across platforms

| Platform              | How it uses a shared ViewModel                                                                                                                                                                                                                         |
|-----------------------|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Android, desktop, web | Directly, via `androidx.lifecycle` ViewModel (KMP) and `collectAsStateWithLifecycle` in Compose                                                                                                                                                        |
| Apple                 | Through one generic `ViewModelStore<VM, State>` `@Observable` adapter: observes `state` (SKIE turns `StateFlow` into an `AsyncSequence`), forwards actions, and calls `onCleared()` when the view goes away. Every SwiftUI screen uses it the same way |

The player screen follows the same pattern: controls state, track menus, HUD data, up-next and skip
markers live in a shared `PlayerViewModel`. Only the engine and its rendering are native.

## Repository layout

```
arclight/
├── build-logic/               Gradle convention plugins (arclight.kmp.library, arclight.kmp.feature, ...)
├── shared/
│   ├── core/
│   │   ├── common             Result and error types, dispatchers, logging
│   │   ├── model              Shared entities: MediaItem, MediaVersion, MediaStream, Profile
│   │   ├── network            Ktor client setup
│   │   ├── database           Local DB
│   │   ├── storage            Secure storage + settings (expect/actual)
│   │   └── player             PlayerEngine contract, DeviceCapabilities, diagnostics
│   ├── sources/
│   │   ├── embycommon         Shared base for Jellyfin and Emby
│   │   ├── jellyfin
│   │   ├── emby
│   │   ├── plex
│   │   ├── smb                expect/actual: smbj (Android), libsmb2 (Apple)
│   │   └── webdav
│   ├── features/
│   │   ├── home               data/ domain/ presentation/
│   │   ├── library            Browsing, search, unified library merge
│   │   ├── playback           PlaybackPlanner, TrackSelector, PlayerViewModel
│   │   ├── sources            Add / edit source flows
│   │   ├── account            Auth, device link, sync
│   │   ├── billing            RevenueCat, paywall
│   │   ├── trakt              Watch history sync and list rows
│   │   ├── profiles
│   │   └── settings
│   └── umbrella               DI graph; exports the single Shared.xcframework to Xcode
├── ui-compose/                Compose Multiplatform screens shared by Android, desktop and web
├── androidApp/                Android entry point, TV screens, Media3 engine
├── desktopApp/                Windows + Linux entry point, libmpv engine, installers
├── webApp/                    Kotlin/Wasm entry point, browser engine; also arclight.app/pro
├── appleApp/                  Xcode project: SwiftUI + Apple engines
│   ├── Arclight/              App target (all four Apple platforms)
│   └── ArclightPlayer/        Swift package: demux bridge, renderers, display criteria
├── supabase/                  Migrations, RLS policies, Edge Functions
└── docs/
```

We use real Gradle modules from day one. With convention plugins, each module's build file is a few
lines, and the compiler holds the boundaries for us. Package-only boundaries tend to erode as the
codebase grows.

For v1, shared code compiles for Android and iOS only. Every library we add to `commonMain` must
already support all KMP targets (tvOS, macOS, JVM and Wasm too), so adding a platform later is a few
lines in the convention plugins, not a library swap.

### Module graph

![Module components](../diagrams/module-components.svg)

Compose screens live in `ui-compose`, not in `androidApp`, so Android phones/tablets, desktop and
web share them. TV screens are only for Android TV, so they stay in `androidApp`. They use the same
Compose foundation and theme as the phone screens, not `androidx.tv`.

Apple gets one umbrella framework. Exporting several KMP frameworks to Xcode duplicates the Kotlin
runtime and breaks type identity between them, so `umbrella` exports everything Swift needs in one
go.

## Tech stack

| Concern          | Choice                                                                                                | Notes                                                                                                                                         |
|------------------|-------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------------------|
| Language         | Kotlin 2.x (shared, Android, desktop, web), Swift 6 (Apple)                                           |                                                                                                                                               |
| Compose UI       | Jetpack Compose (Android), Compose Multiplatform (desktop JVM, web Wasm)                              | Same screens on all three                                                                                                                     |
| Swift interop    | [SKIE](https://skie.touchlab.co)                                                                      | Exposes `Flow`, `suspend`, sealed classes and enums to Swift idiomatically                                                                    |
| Networking       | Ktor client                                                                                           | Darwin engine on Apple, OkHttp on Android and desktop, Fetch in the browser                                                                   |
| Serialization    | kotlinx.serialization                                                                                 |                                                                                                                                               |
| Local database   | SQLDelight                                                                                            | Native driver on Apple, Android driver on Android, JDBC SQLite on desktop, web worker driver (SQLite in OPFS) in the browser; FTS5 for search |
| DI               | Koin                                                                                                  | Works across KMP and is simple                                                                                                                |
| Concurrency      | Coroutines + Flow                                                                                     |                                                                                                                                               |
| Settings         | Multiplatform Settings / DataStore                                                                    | Non-secret preferences                                                                                                                        |
| Secure storage   | Keychain / Android Keystore / Windows Credential Manager / libsecret / WebCrypto non-extractable keys | Server tokens, vault key, login key                                                                                                           |
| Backend          | [Supabase](https://supabase.com) via [supabase-kt](https://github.com/supabase-community/supabase-kt) | Auth, Postgres (PostgREST), Realtime, Edge Functions. Plain HTTP, so Ktor fallback on any target                                              |
| Key derivation   | Argon2id (libsodium on native, a Wasm build in the browser)                                           | Account number → login key + vault key                                                                                                        |
| Billing          | RevenueCat `purchases-kmp` (stores) + Paddle (web checkout)                                           | One `pro` entitlement                                                                                                                         |
| Crash reporting  | Sentry KMP SDK + native SDKs                                                                          |                                                                                                                                               |
| Images           | Nuke (Apple), Coil 3 (Android, desktop, web)                                                          | Coil 3 is multiplatform                                                                                                                       |
| Demuxing (Apple) | FFmpeg libavformat, LGPL build, dynamically linked                                                    | LGPL compliance; no GPL components                                                                                                            |
| Subtitles        | libass (ASS/SSA), libavcodec (PGS / VobSub)                                                           |                                                                                                                                               |
| DV RPU handling  | Port of the relevant parts of [dovi_tool](https://github.com/quietvoid/dovi_tool) logic (MIT)         | P7 → P8.1 conversion                                                                                                                          |
| Android engine   | AndroidX Media3 (ExoPlayer) + FFmpeg extension for software audio                                     |                                                                                                                                               |
| Desktop engine   | libmpv (LGPL build) through JNA, rendered with the mpv render API                                     | HDR, DV tone mapping via libplacebo, audio passthrough                                                                                        |
| Web engine       | HTML `<video>`, Media Source Extensions, hls.js for server HLS                                        | What the browser can decode, plus server help                                                                                                 |

## Platform capability matrix

What each platform can do on its best path.

| Capability                  | tvOS              | iOS / iPadOS    | macOS           | Android TV                          | Android             | Windows                     | Linux                   | Web                   |
|-----------------------------|-------------------|-----------------|-----------------|-------------------------------------|---------------------|-----------------------------|-------------------------|-----------------------|
| Open MKV locally            | ✅                 | ✅               | ✅               | ✅                                   | ✅                   | ✅                           | ✅                       | ❌ server remux        |
| DV P5 / P8                  | ✅                 | ✅               | ✅ Apple silicon | ✅ if SoC supports DV                | ⚠️ device-dependent | ⚠️ tone-mapped to HDR10/SDR | ⚠️ tone-mapped          | ⚠️ Safari on Mac only |
| DV P7                       | Converted to P8.1 | Converted       | Converted       | Native on some SoCs, else converted | Converted           | Tone-mapped                 | Tone-mapped             | ❌                     |
| HDR10 / HDR10+              | ✅ / ✅             | ✅               | ✅ EDR displays  | ✅                                   | ✅ device-dependent  | ✅ with Windows HDR on       | ⚠️ compositor-dependent | ⚠️ browser-dependent  |
| DD+ Atmos                   | ✅ passthrough     | ✅ spatial audio | ✅               | ✅ passthrough                       | ✅                   | ✅ passthrough               | ✅ passthrough           | ⚠️ browser-dependent  |
| TrueHD / DTS-HD passthrough | ❌ decoded to PCM  | ❌ decoded       | ❌ decoded       | ✅ device-dependent                  | ❌ decoded           | ✅ over HDMI                 | ✅ over HDMI             | ❌                     |
| Frame rate matching         | ✅                 | n/a             | ⚠️              | ✅                                   | n/a                 | ⚠️                          | ⚠️                      | ❌                     |
| Dynamic range matching      | ✅                 | n/a             | n/a             | ✅                                   | n/a                 | ⚠️                          | ❌                       | ❌                     |
| SMB shares                  | ✅                 | ✅               | ✅               | ✅                                   | ✅                   | ✅                           | ✅                       | ❌                     |

The web column is the most limited: browsers can't open MKV, can't reach SMB, and can only call
servers over HTTPS. The web app is still worth having for Plex (HTTPS by default), servers behind a
reverse proxy, and quick access from any computer. If it turns out too limited, it's the first thing
we'd drop.

## Cross-cutting rules

- If there's a server, it owns watch state, metadata and users. Our local DB is only a cache.
- Nothing secret goes into Supabase in plain text, and the account number never leaves the device.
  See [accounts, sync & billing](04-accounts-sync-billing.md).
- Every playback fallback carries a reason code the diagnostics HUD can show.
- Every screen is designed for remote and focus navigation first.
