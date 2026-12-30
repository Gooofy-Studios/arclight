<p align="center">
  <img src="docs/images/header.webp" alt="Arclight on a tablet and a phone, showing a home screen with movies and shows" width="100%">
</p>

# Arclight

Arclight plays the movies and shows on your own Emby, Jellyfin or Plex server, on iPhone, iPad and
Android. It's free, and you don't need an account.

**[App Store](https://apps.apple.com/app/id6843515075)** ·
**[Google Play](https://play.google.com/store/apps/details?id=com.gooofystudios.arclight)** ·
**[Website](https://gooofystudios.com/arclight)** ·
**[Help](https://gooofystudios.com/arclight/help)**

<p align="center">
  <img src="docs/images/player.webp" alt="A movie playing in Arclight" width="24%">
  <img src="docs/images/movie.webp" alt="A movie's page with ratings and a Resume button" width="24%">
  <img src="docs/images/episodes.webp" alt="A list of episodes with the current one highlighted" width="24%">
  <img src="docs/images/library.webp" alt="A library of movie posters" width="24%">
</p>

## What it does

- **Plays the original file when your device can.** Dolby Vision, HDR10 and Dolby Atmos work on devices
  that support them. When a file has to be converted, Media info tells you why.
- **Puts all your servers in one library.** A movie that's on two of them shows up once, and you choose
  which copy to play.
- **Keeps your place.** Resume any movie or episode, skip the intro and go straight to the next episode.
- **Lets you arrange the home screen.** Pick the rows, their order and one of three looks: Dark, Light
  or Storm.
- **Gives everyone a profile.** Each has its own history and settings, with an optional PIN and age limit.
- **Works with Trakt, AirPlay and Google Cast.** AirPlay is on iPhone and iPad, Google Cast on Android.

Arclight is a player. It doesn't come with any movies or shows, so you need your own server.

## Ideas and bugs

- **Want a feature?** Look through [Ideas](https://github.com/Gooofy-Studios/arclight/discussions/categories/ideas)
  and upvote the ones you'd use. If yours isn't there, add it.
- **Found a bug?** [Report it](https://github.com/Gooofy-Studios/arclight/issues/new/choose) with your
  device and app version.
- **Found a security problem?** Report it privately, as described in [SECURITY.md](SECURITY.md).

## Building it yourself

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

## What's in the code

The app shares its core in Kotlin Multiplatform, with SwiftUI on iPhone and iPad and Compose on Android.
The plan, the architecture and the decisions behind them are in [docs](docs/README.md).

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

## License

Arclight's code is open source under the [GNU General Public License](LICENSE.md), version 3 or later.
You can use, change, share and sell it. If you distribute your own version, share its source code under
the same license.

The Arclight name, logos, icons and splash videos aren't included, so give your version its own.
[NOTICE.md](NOTICE.md) covers that and the extra permissions for app stores and Google libraries.
To help with the code, read [CONTRIBUTING.md](CONTRIBUTING.md).

Arclight isn't affiliated with Emby, Jellyfin, Plex, Dolby or Trakt. The titles and artwork in the
screenshots belong to their owners.
