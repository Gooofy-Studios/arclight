# Arclight docs

Arclight is a video player for your own media library. It connects to Emby, Jellyfin, Plex and
network shares, and plays everything through each platform's own video pipeline, so Dolby Vision,
HDR and Atmos reach your TV and receiver the way they were mastered.

I started it because Emby's apps don't do that, and Infuse and VidHub do. These docs cover what
we're building, why, and how. If you're new to the project, read them in the order below.

Targets: iOS, iPadOS, macOS, tvOS, Android and Android TV first; Windows, Linux and the web after
launch.

## Reading order

| #  | Doc                                                                  | What it answers                                                            |
|----|----------------------------------------------------------------------|----------------------------------------------------------------------------|
| 1  | [Vision](product/01-vision.md)                                       | What Arclight is and who it's for                                          |
| 2  | [Competitive analysis](product/02-competitive-analysis.md)           | How Infuse, VidHub and the server apps compare, and where the gaps are     |
| 3  | [Features](product/03-features.md)                                   | Full feature catalogue: what, how, why, priority                           |
| 4  | [Pricing](product/04-pricing.md)                                     | Free vs Pro, prices, paywall rules                                         |
| 5  | [Architecture overview](architecture/01-overview.md)                 | Modules, layers, tech stack, platform matrix                               |
| 6  | [Playback pipeline](architecture/02-playback-pipeline.md)            | The core engine: demuxing, Dolby Vision, audio, subtitles, per platform    |
| 7  | [Sources & library](architecture/03-sources-and-library.md)          | Connector abstraction, data model, unified library                         |
| 8  | [Accounts, sync & billing](architecture/04-accounts-sync-billing.md) | Account numbers, Supabase sync, RevenueCat + Paddle, encrypted credentials |
| 9  | [Workflows](workflows.md)                                            | Flowcharts for onboarding, playback, sign-in, purchase, sync               |
| 10 | [Glossary](glossary.md)                                              | DV profiles, JOC, FEL/MEL, passthrough and other terms                     |

## Decisions so far

| Area                  | Decision                                                                                                                                                                                        |
|-----------------------|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Shared core           | Kotlin Multiplatform                                                                                                                                                                            |
| Code architecture     | Clean MVVM (core / data / domain / presentation), organized feature-first with one Gradle module per feature                                                                                    |
| Presentation          | ViewModels shared in KMP; SwiftUI consumes them via SKIE and one adapter; navigation stays native                                                                                               |
| UI                    | SwiftUI on Apple (one multiplatform target, one bundle ID). Compose everywhere else: Jetpack Compose for phones, tablets and TV in one Android APK, Compose Multiplatform on desktop (JVM) and web (Wasm) |
| Apple playback        | Client-side demux engine first (FFmpeg → AVSampleBufferDisplayLayer); AVPlayer + server HLS engine as the fallback for server remux / transcode                                                 |
| Local database        | SQLDelight: SQL-first, code generated once into `commonMain`, migrations verified in CI                                                                                                         |
| Watch state           | Owned by the media server (Emby/Jellyfin/Plex) when there is one                                                                                                                                |
| Accounts              | Anonymous by default, optional account number (Mullvad style, no email)                                                                                                                         |
| Credential encryption | End-to-end with a vault key derived from the account number (Argon2id); the number never leaves the device                                                                                      |
| Backend               | Supabase (Auth, Postgres with RLS, Realtime, Edge Functions). One project per environment                                                                                                       |
| Sync                  | Own small sync over Supabase REST + Realtime, SQLDelight as local truth. No iCloud                                                                                                              |
| Billing               | RevenueCat across App Store, Google Play and Paddle web checkout (merchant of record)                                                                                                           |
| Pricing               | Every feature is free. Pro adds an account and sync: $0.99/mo, $7.99/yr, $24.99 lifetime                                                                                                                         |
| License               | Open source: GPL-3.0-or-later, without the name and artwork. See [NOTICE](../NOTICE.md) |
| Repo                  | Monorepo `Gooofy-Studios/arclight`                                                                                                                                                              |
