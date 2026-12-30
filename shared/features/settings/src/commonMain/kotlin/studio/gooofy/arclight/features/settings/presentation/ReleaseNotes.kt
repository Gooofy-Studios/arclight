package studio.gooofy.arclight.features.settings.presentation

data class Release(val version: String, val changes: List<ReleaseChange>)

data class ReleaseChange(val title: String, val detail: String)

object ReleaseNotes {
    val releases = listOf(
        Release(
            "1.0.2",
            listOf(
                ReleaseChange("Continue watching pictures", "Change artwork has a new Wide tab for the picture shown in Continue watching. For an episode, change it from the show's page."),
                ReleaseChange("Artwork in use", "The image you have now comes first when you change artwork, marked In use."),
                ReleaseChange("Home button", "It's next to Back, and takes you to Home from any title, list or person."),
                ReleaseChange("Fixes", "Online ratings are still there after you restart the app."),
            ),
        ),
        Release(
            "1.0.1",
            listOf(
                ReleaseChange("Faster start", "The tuning in screen shows right away, and a slow server no longer holds up your video."),
                ReleaseChange("Buffer size", "Choose how much of a video loads ahead in Settings, Playback, from 256 MB to the whole video."),
                ReleaseChange("Change artwork", "Pick a different poster, backdrop or logo from a title's menu. You need to be an administrator of its Emby or Jellyfin server."),
                ReleaseChange("Artwork settings", "Choose which server's images to show, blur backgrounds for titles and episodes separately, and use the show's artwork for its episodes."),
                ReleaseChange("Your library, your way", "Set the poster shape for each category, switch servers from the Library tab, and show each library separately if you prefer."),
                ReleaseChange("Play from Continue watching", "Turn this on in Settings, Home screen to start a video when you tap its card."),
                ReleaseChange("Finding servers", "Search again when adding a server, and remove addresses you no longer use. Arclight also follows a server when its home address changes."),
                ReleaseChange("Fixes", "Seasons and episodes no longer go missing, backdrops are sharper and stay after you switch apps, and switching tabs is smoother on older Android phones."),
            ),
        ),
        Release(
            "1.0",
            listOf(
                ReleaseChange("Arclight is out", "The first public version, for iPhone, iPad and Android phones and tablets."),
                ReleaseChange("Clearer server problems", "When a server can't be reached, the message goes away on its own and a red icon stays on Home. Tap it to try again."),
                ReleaseChange("Loading screens", "Home, your library, favorites and lists now show when they're still loading."),
                ReleaseChange("Fixes", "Servers that take longer to answer over https can be added, and black title logos show up on dark backgrounds on iPhone and iPad."),
            ),
        ),
        Release(
            "0.9.8",
            listOf(
                ReleaseChange("New welcome screen", "Sign in with your account number the first time you open Arclight, and your servers are brought over before Home opens."),
                ReleaseChange("Live sync", "Changes reach your other devices right away. Sync now, in Settings, Account and sync, is there if something looks out of date."),
                ReleaseChange("More sync switches", "Choose separately whether your home screen, appearance, playback and subtitle settings sync."),
                ReleaseChange("Subtitles that remember", "Your subtitle choice is kept for each movie or show. You can also pick a subtitle language in Settings, and whether it's always on or only when the audio is in another language."),
                ReleaseChange("Switching accounts", "When you sign out or switch accounts, you choose what happens to the servers on that device."),
                ReleaseChange("Fixes", "Servers added on one device now show up on the others, standby starts while the player is locked, and episode pictures on iPad are no longer cut in half."),
            ),
        ),
        Release(
            "0.9.7",
            listOf(
                ReleaseChange("Free for everyone", "Unlimited servers, profiles, the home screen editor, automatic skip and Trakt no longer need Pro."),
                ReleaseChange("What Pro is now", "Pro adds an account that keeps your servers and settings the same on all your devices. You need it to create an account and to sync."),
                ReleaseChange("New account codes", "Account numbers now mix letters and digits, which makes them harder to guess. Older numbers still work."),
                ReleaseChange("Restoring Pro", "Signing in to your account now brings back Pro bought with the same store account."),
                ReleaseChange("Deleted accounts", "When you delete your account, your other devices sign out too. Your servers and settings stay on them."),
                ReleaseChange("Darker standby screen", "The picture behind the clock is dimmer."),
            ),
        ),
        Release(
            "0.9.6",
            listOf(
                ReleaseChange("Suggestions in the carousel", "Home's carousel suggests titles and says why each one was picked."),
                ReleaseChange("Continue watching", "Cards show your server's own artwork with the time left below, and open the title's details. You can show them in the carousel too, in Settings, Home screen."),
                ReleaseChange("Standby and screen off", "Choose how long a paused video waits before the clock appears, and whether the screen can turn off."),
                ReleaseChange("Tidier player", "The title's logo replaces its name, and play and pause still work while the controls are locked."),
                ReleaseChange("Casting volume", "The volume buttons now control the device you're casting to."),
            ),
        ),
        Release(
            "0.9.5",
            listOf(
                ReleaseChange("Smoother scrolling", "Home scrolls more smoothly, most of all on iPad, and posters now slide under the status bar."),
                ReleaseChange("Rotate button", "On iPhone and iPad, it turns the video to match how you hold the device, even with rotation lock on. Press again to flip between landscape and portrait."),
                ReleaseChange("Rewatching", "Titles you're watching again show Resume, and you can mark them as watched when you're done."),
                ReleaseChange("Smoother Android", "Pages follow your finger when you swipe back, and posters open into their details page."),
                ReleaseChange("Search results", "Tapping a result now zooms into its details."),
                ReleaseChange("Tidier player", "The volume and brightness bars no longer cover the buttons, and the standby clock is centered."),
                ReleaseChange("Fixes", "Casting from Android to another Arclight device now connects, Home rotates again on iPad after you leave a video, and More like this stays the same when you come back from an actor."),
            ),
        ),
        Release(
            "0.9.4",
            listOf(
                ReleaseChange("Plex and Jellyfin", "Add Plex and Jellyfin servers next to your Emby ones."),
                ReleaseChange("Keyboard shortcuts", "Control the player, switch tabs and search from a keyboard. See every key and gesture in Settings, About and help, Controls."),
                ReleaseChange("Player gestures", "Swipe on the left for volume, in the middle to seek and on the right for brightness. The player's settings are now in Settings, Playback too."),
                ReleaseChange("Standby screen", "The clock now appears after 30 seconds on pause. You can turn it off."),
                ReleaseChange("New Home carousel", "Each picture uncovers the next, and the carousel loops without end."),
                ReleaseChange("Faster loading", "Home and Library no longer wait for servers that can't be reached, and your progress updates right after you stop watching."),
                ReleaseChange("Better converted video", "Videos your device can't play directly now keep their resolution, up to 1080p."),
            ),
        ),
        Release(
            "0.9.3",
            listOf(
                ReleaseChange("Trakt", "Connect Trakt in Settings to keep your watch history the same in both places. Part of Arclight Pro."),
                ReleaseChange("Trakt lists on Home", "Add your watchlist or any of your lists as a row, showing the titles on your servers."),
                ReleaseChange("Trakt switches", "Choose what goes to Trakt and what comes back, or tap Sync now to compare everything again."),
                ReleaseChange("IMDb and Rotten Tomatoes", "See the IMDb rating with the critics' and audience scores. Turn off Online ratings in Settings, Home screen to hide them."),
                ReleaseChange("Rotate button", "The rotate button in the player is always there, even with rotation lock on."),
                ReleaseChange("Smoother playback on Android", "Fixed crashes with high-bitrate and 4K videos, and preloading now gets well ahead of what you're watching."),
            ),
        ),
        Release(
            "0.9.2",
            listOf(
                ReleaseChange("Switching server users", "Fixed a crash after switching users. Library, Home and Search now update right away."),
            ),
        ),
        Release(
            "0.9.1",
            listOf(
                ReleaseChange("Delete your account", "Remove your account number and everything synced with it from Account and sync."),
                ReleaseChange("Playback test", "See which formats this device can play directly."),
                ReleaseChange("Help and feedback", "Read the guides, send us a message or copy diagnostics for a bug report."),
            ),
        ),
        Release(
            "0.9.0",
            listOf(
                ReleaseChange("Plays the original file", "Dolby Vision, HDR10 and lossless sound play directly when your device supports them."),
                ReleaseChange("One library for all your Emby servers", "A title that's on more than one server shows up once."),
                ReleaseChange("A Home screen you arrange", "Choose the rows, their order and what they show."),
                ReleaseChange("Subtitles your way", "Set the size, position, color and timing, and preview them at true size."),
                ReleaseChange("Accounts without an email", "A 16-digit number syncs your encrypted setup to your other devices."),
                ReleaseChange("Play on another screen", "Use AirPlay, Google Cast or another device running Arclight."),
            ),
        ),
    )
}
