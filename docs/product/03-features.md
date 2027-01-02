# Features

Everything we plan to build, with a priority on each:

| Priority | Meaning                                                 |
|----------|---------------------------------------------------------|
| **P0**   | MVP. Needed for the first TestFlight / internal release |
| **P1**   | v1.0. Needed for public launch                          |
| **P2**   | After launch                                            |

v1 is iPhone, iPad, and Android phones and tablets. Android TV follows in the first update after it.
Features that only matter on desktop, tvOS or the web are P2 until those platforms come in.

This doc is about what each feature does and why someone would care. How we build it is in
the [architecture docs](../architecture/01-overview.md).

---

## 1. Playback

The core of the product. See [playback pipeline](../architecture/02-playback-pipeline.md).

| Feature                           | P  | What & how                                                                                                                                                                                             | Why                                                                              |
|-----------------------------------|----|--------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------|
| Native direct play                | P0 | Demux the file in-app and feed compressed streams to the platform's hardware decoder and renderer. Desktop: libmpv. Web: only what the browser can decode                                              | Correct DV/HDR, no server transcoding, low power use                             |
| Dolby Vision P5 / P8.1 / P8.4     | P0 | Pass the DV configuration and RPU through to the native decoder                                                                                                                                        | It's why I started this                                                          |
| Dolby Vision P7                   | P1 | Apple: convert RPU to P8.1 and drop the enhancement layer on the fly. Android TV: native where the SoC supports it, otherwise the same conversion                                                      | Most UHD Blu-ray remuxes are P7                                                  |
| Prefer HDR10 for converted DV     | P1 | Setting, global and per title: play the HDR10 base layer instead of a P7 FEL conversion                                                                                                                | Some FEL titles look better as HDR10 than converted, so picky viewers get the choice |
| HDR10 / HDR10+ / HLG              | P0 | Pass static and dynamic metadata through                                                                                                                                                               | Correct tone mapping on the TV                                                   |
| Atmos via DD+ (E-AC-3 JOC)        | P0 | Pass the compressed bitstream to the system audio renderer                                                                                                                                             | Atmos on every platform, including Apple TV                                      |
| Lossless audio passthrough        | P2 | TrueHD, DTS-HD MA, DTS:X bitstreamed on Android TV (AudioTrack encodings). On Apple, decode to multichannel PCM                                                                                        | Receivers decode the original track                                              |
| Display mode matching             | P2 | Switch the TV to the content's frame rate and dynamic range before playback, and restore it afterwards. tvOS: `AVDisplayCriteria`. Android TV: `Display.Mode` / `Surface.setFrameRate`                 | Avoids 3:2 judder on 24p film and makes sure HDR mode is on                      |
| Diagnostics HUD                   | P0 | Overlay showing container, codecs, DV profile and conversion, decoder in use, display mode, audio path (passthrough / decoded), bitrate, dropped frames, and plain-language reasons for every fallback | You can see what's happening and why. If one feature defines Arclight, it's this |
| Playback plan explanation         | P1 | Before playing, the planner records why it chose direct play, server remux or transcode. Shown in the HUD and in "Media info"                                                                          | No more guessing why something is transcoding                                    |
| Server remux / transcode fallback | P0 | When the device can't play a stream, ask the server to remux or transcode only the incompatible part                                                                                                   | Everything plays, even if not in full quality                                    |
| Software decode fallback          | P2 | libavcodec (Apple) and Media3 FFmpeg extension (Android) for codecs the hardware can't handle (VC-1, MPEG-2 on some devices)                                                                           | Old files still play without a server                                            |
| Resume and progress reporting     | P0 | Resume from the server's saved position; report progress, pause and stop events back                                                                                                                   | Watch state stays in sync with every other client of that server                 |
| Mark watched at threshold         | P0 | Mark as played after a configurable threshold (default 90%) or once credits start                                                                                                                      | Matches user expectation                                                         |
| Skip intro / credits              | P1 | Uses server markers (Emby/Jellyfin chapters and segments, Plex markers). Separate manual / auto settings for intro and credits                                                                         | Comes up constantly in Infuse and Plex forums                                    |
| Next episode / autoplay           | P1 | "Up next" card at credits, countdown, autoplay with a limit before an "Are you still watching?" prompt                                                                                                 | Watching a season back to back without touching the remote                       |
| Audio track auto-selection        | P0 | Picks per device capability and user language preference, e.g. TrueHD Atmos on Android TV, DD+ Atmos on Apple TV                                                                                       | The best track without fiddling                                                  |
| Subtitles: text                   | P0 | SRT, WebVTT, styled ASS/SSA (libass)                                                                                                                                                                   | Anime and foreign film                                                           |
| Subtitles: image                  | P1 | PGS, VobSub                                                                                                                                                                                            | UHD remuxes ship PGS                                                             |
| Subtitle search                   | P2 | OpenSubtitles lookup for files without subtitles                                                                                                                                                       | Serverless sources                                                               |
| Subtitle styling                  | P1 | Size, font, color, background, position, offset                                                                                                                                                        | Accessibility and preference                                                     |
| Audio / subtitle sync offset      | P1 | Per-session delay adjustment                                                                                                                                                                           | Broken files and Bluetooth latency                                               |
| Chapters                          | P1 | Chapter list and chapter skip                                                                                                                                                                          | Long films and concerts                                                          |
| Trickplay thumbnails              | P1 | Seek previews from server trickplay images (Jellyfin, Emby, Plex BIF)                                                                                                                                  | Fast, accurate seeking                                                           |
| Picture in Picture                | P1 | iOS, iPadOS, macOS, Android; browser PiP on the web                                                                                                                                                    | Multitasking                                                                     |
| AirPlay / Cast                    | P2 | AirPlay from Apple devices; Google Cast to Android TV and Chromecast                                                                                                                                   | Phone-to-TV sharing                                                              |
| Playback speed                    | P2 | 0.5x to 2x with pitch correction                                                                                                                                                                       | Lectures and rewatching                                                          |
| Audio night mode                  | P2 | Dynamic range compression and dialogue boost when decoding locally                                                                                                                                     | Late-night viewing                                                               |

## 2. Sources

See [sources & library](../architecture/03-sources-and-library.md).

| Feature               | P  | What & how                                                                           | Why                                |
|-----------------------|----|--------------------------------------------------------------------------------------|------------------------------------|
| Jellyfin              | P0 | REST API, Quick Connect login on TVs                                                 | Fastest-growing self-hosted server |
| Emby                  | P0 | REST API (shares a base with Jellyfin's connector), username / password              | What I run, and a big user base    |
| Plex                  | P1 | plex.tv PIN login, server discovery through plex.tv, direct and relay connections    | Largest server user base           |
| SMB                   | P1 | Browse shares; Arclight builds its own library with TMDB metadata. Not on the web    | NAS users without a server         |
| WebDAV                | P1 | Same as SMB                                                                          | Seedboxes, Nextcloud               |
| NFS / FTP / SFTP      | P2 | Same as SMB                                                                          | Advanced users                     |
| Cloud drives          | P2 | Google Drive, OneDrive, Dropbox via OAuth                                            | Media stored in the cloud          |
| Local files           | P2 | Files on the device or attached storage (macOS, Android, iOS Files app)              | Laptops and downloaded media       |
| Auto-discovery        | P1 | Jellyfin and Emby UDP discovery, Plex GDM, SMB via Bonjour / NetBIOS. Not on the web | Setup without typing IPs           |
| Multiple server users | P1 | Several server accounts per source, mapped to Arclight profiles                      | Families sharing one server        |
| Connection fallback   | P1 | Try local address, then remote, then relay, and remember what worked                 | Works at home and away             |

## 3. Library and browsing

| Feature                             | P  | What & how                                                                                                              | Why                                                        |
|-------------------------------------|----|-------------------------------------------------------------------------------------------------------------------------|------------------------------------------------------------|
| Home screen                         | P0 | Continue watching, next up, recently added, per-library rows                                                            | Familiar entry point                                       |
| Customizable home                   | P1 | Reorder, hide and add rows (genres, collections, playlists, "4K Dolby Vision")                                          | People want their home screen to show what they care about |
| Movies / shows / seasons / episodes | P0 | Grid and detail views with artwork, cast, ratings (IMDb, Rotten Tomatoes), media badges (4K, DV, Atmos)                 | Core browsing                                              |
| Unified library                     | P1 | Merge the same title across sources by provider IDs (TMDB / IMDb / TVDB) into one item with several versions            | No duplicates in multi-server setups                       |
| Best-version pick                   | P1 | For merged items, choose the version this device plays best (DV > HDR10 > SDR, direct play > transcode, local > remote) | Correct quality per device with no effort                  |
| Version picker                      | P0 | Manual choice between versions (4K DV vs 1080p, theatrical vs director's cut)                                           | Control when needed                                        |
| Search                              | P0 | Across all sources, with server-side search where available                                                             | Finding things fast                                        |
| Filters and sorting                 | P1 | Genre, year, resolution, HDR type, audio format, watched state                                                          | Big libraries                                              |
| Collections and playlists           | P1 | From the server, or local for serverless sources                                                                        | Franchises and watchlists                                  |
| Extras                              | P1 | Trailers, featurettes and deleted scenes from the server                                                                | Long-standing Infuse request                               |
| Cast and crew pages                 | P2 | Filmography within your own library                                                                                     | Discovery                                                  |
| Metadata for serverless sources     | P1 | Filename parsing plus TMDB lookup, with manual match fixing                                                             | SMB/WebDAV libraries need artwork and info                 |
| Top Shelf / home screen integration | P2 | tvOS Top Shelf, Android TV "Watch Next" channel                                                                         | Resume from the TV home screen                             |

## 4. Profiles and household

| Feature                          | P  | What & how                                                                                                  | Why                               |
|----------------------------------|----|-------------------------------------------------------------------------------------------------------------|-----------------------------------|
| Profiles                         | P1 | Several Arclight profiles per device, each mapped to server users                                           | Separate watch state per person   |
| Profile PIN                      | P1 | Optional PIN per profile                                                                                    | Privacy between household members |
| Kid profiles / parental controls | P1 | Rating limits; hides libraries and items above the limit; enforced server-side where the server supports it | Families                          |
| tvOS user switching              | P2 | Integrates with tvOS multi-user (system profiles)                                                           | Native Apple TV behavior          |

## 5. Accounts, sync and purchases

See [accounts, sync & billing](../architecture/04-accounts-sync-billing.md).

| Feature                            | P  | What & how                                                                                                                                            | Why                                                                               |
|------------------------------------|----|-------------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------------|
| No-account mode                    | P0 | Everything except sync works without signing in                                                                                                       | No friction                                                                       |
| Account number                     | P1 | With Pro, one tap creates a random 16-character account code. No email, no password. Enter it on any device to sign in                                         | Needed for sync, web checkout and Pro everywhere, without giving us personal data |
| TV sign-in by QR / code            | P1 | TV shows a QR code for a page on the home network, where a phone adds servers or sends the number encrypted. Typing it with the remote also works     | No awkward typing on a TV                                                         |
| Synced sources                     | P1 | Servers and shares added on one device appear on all of them, with credentials end-to-end encrypted by a key derived from the account number          | Setup once, not per device                                                        |
| Synced settings                    | P1 | Audio / subtitle preferences, subtitle style, home layout                                                                                             | Consistent experience                                                             |
| Watch state for serverless sources | P1 | Resume points and played state for SMB/WebDAV items, synced through Supabase                                                                          | No server to hold it                                                              |
| Pro purchase                       | P1 | App Store or Google Play in the apps, Paddle web checkout for desktop, web and link-out where allowed. One RevenueCat entitlement                     | One purchase, every screen                                                        |
| Trakt                              | P1 | Two-way watch history, plus the watchlist and personal lists as Home rows                                                                             | Popular with enthusiasts                                                          |

## 6. Platform integration

| Feature                      | P  | What & how                                                                                                                                         | Why                                                 |
|------------------------------|----|----------------------------------------------------------------------------------------------------------------------------------------------------|-----------------------------------------------------|
| TV remote navigation         | P2 | Full focus-based UI on tvOS and Android TV                                                                                                         | TV-first principle                                  |
| Siri Remote / D-pad gestures | P2 | Click-to-skip, swipe scrubbing, long-press menus                                                                                                   | Native-feeling control                              |
| Keyboard and mouse           | P1 | Shortcuts and pointer support on iPad and Android; macOS, Windows, Linux and the web later                                                         | iPads and tablets with a keyboard, desktop users    |
| Now Playing / media session  | P0 | Lock screen and Control Center controls, Android media session                                                                                     | Expected system behavior                            |
| Deep links                   | P1 | `arclight://` and universal links for items, used by device linking and sharing                                                                    | Sign-in flow and sharing                            |
| Widgets                      | P2 | Continue watching on iOS and Android home screens                                                                                                  | Quick resume                                        |
| visionOS                     | P2 | Native app with immersive cinema environment                                                                                                       | Infuse is already there                             |
| Windows and Linux app        | P2 | Compose Multiplatform desktop app with a libmpv engine, HDMI audio passthrough, HDR10 output; installers, auto-update, Microsoft Store and Flathub | HTPC users and people who watch on a laptop         |
| Web app                      | P2 | Compose Multiplatform on Kotlin/Wasm at app.arclight.app. Plays what the browser can, asks the server for HLS for the rest                         | Watch from any computer without installing anything |

## 7. Later / exploratory

| Feature           | P  | Notes                                                                   |
|-------------------|----|-------------------------------------------------------------------------|
| Live TV and DVR   | P2 | Emby, Jellyfin and Plex tuner support. Guide grid and recordings        |
| Watch together    | P2 | Jellyfin SyncPlay, Plex Watch Together                                  |
| Offline downloads | P2 | Download original or a server transcode; respects server permissions    |
| Music             | P2 | Separate audio engine and UX. Data model is already media-type-agnostic |
| Statistics        | P2 | Personal watch stats from server history                                |
