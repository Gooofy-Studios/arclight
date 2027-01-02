# Workflows

The main things people do in Arclight, step by step, and what happens behind each step.

## Onboarding and sources

### First launch

![First launch](diagrams/first-launch.svg)

- The welcome screen offers two ways in: add a server, or sign in with an account number from another
  device. It doesn't ask anyone to create an account. That's offered later, in Settings.
- After signing in, the app waits until the first synced server connects, then opens Home. If none
  does, it says why (no Pro, no servers, servers not answering or no internet) and offers Add a server.
- The welcome screen can't be skipped, because the app has nothing to show without a server.
- On the web, "Search the local network" is skipped: browsers can't do local discovery. The web app
  goes straight to adding a server by address or signing in to Plex.
- Discovery runs for a few seconds when the screen opens. Search again repeats it.

### Adding a server

![Add a server](diagrams/add-a-server.svg)

- For remote access, the connector stores every endpoint it learns (local IP, public URL, Plex
  relay) and tries them in order next time.
- If you're signed in, the source is encrypted and synced, and your other devices pick it up on
  their own.

### Adding a share (SMB / WebDAV)

![Add a share](diagrams/add-a-share.svg)

- Items appear in the library as soon as they're matched, without waiting for the whole scan.
- Rescans are incremental: only new or modified files are probed again.

## Playback

### Browse to play

![Browse to play](diagrams/browse-to-play.svg)

### Playback planning

How the shared planner picks the method. Each "no" adds a reason code shown in the diagnostics HUD.

![Playback planning](diagrams/playback-planning.svg)

### Track selection

![Track selection](diagrams/track-selection.svg)

On tvOS, rank 1 isn't available (no TrueHD passthrough), so a DD+ Atmos track wins over TrueHD Atmos
when both exist. If only TrueHD Atmos exists, it's decoded to 7.1 PCM and the HUD explains that
Atmos is lost.

### Display mode matching

![Display mode matching](diagrams/display-mode-matching.svg)

### Session lifecycle

![Playback session lifecycle](diagrams/playback-session-lifecycle.svg)

A failure while preparing or playing triggers **one automatic retry** with the next fallback (direct
play → remux → transcode), and the HUD records why.

## Account and sync

An account is a 16-character code. No email, no password.
See [accounts, sync & billing](architecture/04-accounts-sync-billing.md#account-numbers) for how
the number turns into keys.

### Creating an account or signing in

Same flow on phones, tablets, computers and the web. Creating an account needs Pro, which the Edge
Function checks with RevenueCat first. Signing in doesn't.

![Create account or sign in](diagrams/create-account-or-sign-in.svg)

### Signing in on a TV

Scan the QR code to add servers or type your account number on your phone, or use the remote. The details are
in [accounts, sync & billing → device linking](architecture/04-accounts-sync-billing.md#device-linking-tv-sign-in).

### Buying Pro

![Buying Pro](diagrams/buying-pro.svg)

### Pro on a new device

![Pro on a new device](diagrams/pro-on-a-new-device.svg)

Restore purchases only appears where there's a store (Apple, Google Play). On Windows, Linux and the
web, entering the account number is the only way to bring Pro over.
