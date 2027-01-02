# Accounts, sync and billing

You never need an account to watch anything. Every feature except sync is free and works anonymously.
An account is what lets your setup follow you between devices, and creating one needs Pro, whether you
bought it on an iPhone, a Google TV or our website. And if a media server already stores something,
it stays there.

The account itself is just a number, the way Mullvad does it. No email, no password, no Sign in with
Apple. We don't collect anything that identifies you.

## Account numbers

An account is a random 16-character code, shown as `7KQM 2XTD 9HRB 4VNP`. It uses Crockford base32
(digits and capital letters without I, L, O and U), so each code carries 80 bits. Lowercase works too,
and I, L and O are read as 1, 1 and 0. Older all-digit numbers still sign in. That code is the whole
account: anyone who has it can sign in, and nobody without it can.

- **Creating one** is one tap once you have Pro: Settings → Account → Create account number. The app shows the number
  and asks you to save it (copy, save to a password manager, or show it as a QR code to photograph).
- **Signing in** on another device means entering the number, or scanning a QR code from a device
  that's already signed in.
- **Seeing it later**: Settings → Account on any signed-in device shows the number again.
- **Losing it** on every device means the account is gone. We can't recover it, because we never see
  it (see below). Store purchases still restore through the store; web purchases can be moved to a
  new account by support using the Paddle receipt.

### What the server sees

The number never leaves your devices. The app derives two separate keys from it with Argon2id (slow
and memory-hard, so guessing numbers is impractical even with a leaked database):

![Account number keys](../diagrams/account-number-keys.svg)

| Derived value | Where it goes                                                  | What it's for                                           |
|---------------|----------------------------------------------------------------|---------------------------------------------------------|
| **Login key** | Sent to Supabase Auth over TLS. Auth stores a hash of it       | Proving you own the account                             |
| **Vault key** | Nowhere. Kept in Keychain / Keystore / platform secure storage | Encrypting server passwords and tokens before they sync |

Supabase Auth handles sessions with a synthetic identity: the email field is
`<hash of login key>@accounts.gooofystudios.com` (never mailed to) and the password is the login key.
That way we use Auth's normal sessions, refresh tokens and rate limits instead of minting our own
JWTs. The account is created by an Edge Function so the client never needs admin rights.

Rate limits on sign-in plus Argon2id on the client make online guessing impractical: 10¹⁶ possible
numbers, each guess costing a full Argon2id run.

## Identity

| State     | Supabase       | RevenueCat app user ID  | What works                                                               |
|-----------|----------------|-------------------------|--------------------------------------------------------------------------|
| Anonymous | none           | RevenueCat anonymous ID | Every feature except sync |
| Signed in | Account (UUID) | Supabase user UUID      | Sync, Pro on every platform, web checkout                                |

RevenueCat gets the Supabase UUID, never the account number.

## Deleting an account

People can delete their account in Account and sync, or on
[gooofystudios.com](https://gooofystudios.com/privacy/arclight/delete-account) with their number. The
number stays in the browser there too. Both call the `delete-account` Edge Function, which deletes
the user and everything they synced. Servers and settings already on their devices stay.

Other devices notice when the app opens or comes back to the foreground, and sign themselves out. Each
one first tries the account number again, so a lost session or a bad connection never signs anyone out.

Deleting an account doesn't cancel a subscription, so both places say so and link to the store.

## Device linking (TV sign-in)

TVs can take the number directly with the on-screen keyboard, but the nicer path is a phone. The
setup and Connect pages show a QR code. It opens a small page that the TV itself
serves on the home network (port 4680, or any free one), and nothing goes through our servers. From there you
can add a Jellyfin or Emby server, start Plex linking or sign in with your account number.

- The TV makes a new key pair each time the page starts. The phone encrypts everything it sends with
  the TV's public key (X25519, libsodium on the TV and TweetNaCl in the browser), and the replies are
  encrypted too.
- The QR code carries a six-character code after the `#`, so the browser never sends it unencrypted. Every
  request needs it, and it changes after ten wrong tries in a row.
- The server only runs while setup or Add a source is open.
- The page itself is plain HTTP, because a TV can't get a certificate for a home address. Someone
  listening on the network can't read what you type, but someone able to change traffic on it could
  replace the page.

Because the whole account is the number, signing in gives the TV everything, credentials included.

## What syncs

Sync needs Pro. Without it, changes are still recorded on the device, so they go up as soon
as Pro is active.

| Data                           | Synced | Notes                                                                                   |
|--------------------------------|--------|-----------------------------------------------------------------------------------------|
| Servers                        | ✅      | Address, username and password, for every profile. Each device signs in to the server as itself |
| Settings                       | ✅      | Theme, media badges, home screen, audio language, mark as watched, skipping, next episode, subtitle style, HDR10. Light/dark mode stays per device |
| Trakt sign-in and switches     | ✅      | One set per profile, so a second device is connected too. The queue of changes stays on the device |
| Profiles                       | ✅      | Name, colour, kid rating limit and a hash of the PIN. Which profile is active stays per device |
| Watch state for file sources   | Later  |                                                                                         |
| Watch state for server sources | ❌      | Stays on the server                                                                     |
| Devices                        | Later  | Name, platform, last seen                                                               |
| Library cache                  | ❌      | Rebuilt per device                                                                      |

Servers added before sync existed have no saved password, so they stay on the device they were
added on. Remove and add them again to sync them.

### Schema

Everything lives in one table, `sync_items`:

| Column       | What it holds                                                        |
|--------------|----------------------------------------------------------------------|
| `account_id` | The Supabase user. Row-level security: `account_id = auth.uid()`     |
| `collection` | `sources`, `settings`, `profiles` or `secrets` (Trakt)               |
| `item_key`   | Keyed hash (BLAKE2b with the vault key) of the server ID, setting name, profile ID or secret name |
| `payload`    | The item, encrypted with the vault key (XSalsa20-Poly1305)           |
| `deleted`    | Tombstone for removed items                                          |
| `updated_at` | Set by a trigger, so device clocks don't decide the order of rows    |

Supabase sees how many items an account has and when they change, nothing else: no server
addresses, usernames, passwords, setting names or values. A signed-in device can only ever read and
write its own account's rows, and anonymous requests are refused.

### Who can sync

The source is public and so is the Supabase key in the app, so the server decides who has paid.

- `create-account` gets the app's RevenueCat customer ID and asks RevenueCat whether it has Pro. If not,
  no account is created. One purchase can belong to only one account.
- `private.account_access` holds how long each account is paid for. Row-level security on `sync_items`
  refuses reads and writes after that date. Only our functions can change it.
- Access is granted for up to 30 days at a time, or until the plan ends if that's sooner. When it runs
  out, the app calls `renew-access`, which asks RevenueCat again. A refund therefore ends sync within 30
  days, and there's no webhook to miss.
- Purchases from RevenueCat's Test Store count only on the dev project.
- An account can hold 5,000 items of up to 100,000 characters each.

### How sync works

Local storage stays the source of truth. Supabase is a mailbox between devices.

![Sync](../diagrams/sync.svg)

- Every change to a synced item is recorded locally with the time it was made, and kept until it
  has been pushed.
- Push one second after a change. Pull on launch, whenever the app comes back to the front, and
  when Sync now is pressed.
- While the app is open it also listens on Supabase Realtime, and pulls when one of the account's
  rows changes. The free plan allows 200 devices listening at once. Past that, a device still
  syncs on launch, on return and with Sync now.
- Six switches choose what syncs on each device: Servers and profiles, Trakt, Home screen,
  Appearance, Playback, and Subtitles.
- Pull before push. A remote row wins unless this device has an unpushed change that is newer.
  Settings are one row per key, so changing subtitle size on the TV doesn't overwrite audio
  language from the phone.
- Signing in merges: everything already on the device is queued for upload, and the account's
  items are downloaded. Where both have the same setting, the account's value wins unless the
  device changed it after signing in.
- Signing in to a different account than this device last used asks first, and nothing syncs until
  it's answered. The device's servers, profiles and Trakt sign-ins are either added to the account
  or removed from the device. They're removed only after the account has been read and its servers
  have been tried. Cancelling signs out. A newly created account doesn't ask.
- Signing out asks whether to keep the servers, profiles and Trakt sign-ins on the device or remove
  them. Removing syncs first, then signs out, and doesn't delete anything from the account. Signing
  in again brings back what had synced.
- A synced server is signed in to with the synced password and this device's own device ID. If the
  server can't be reached (a home server while you're away), it's retried on every sync until it
  works. It stays on the retry list until the sign-in succeeds, so closing the app halfway
  doesn't lose it.
- Offline: changes stay queued and push on the next sync.

This is a few hundred lines in `features/account`. The data is tiny, so a sync framework would be
more machinery than problem.

## Trakt

`features/trakt` keeps watch history the same on Trakt and the profile's servers, and turns the
watchlist and personal lists into Home rows. It's free, and only syncing the sign-in to other devices needs Pro.

- Sign-in opens a browser sheet and uses PKCE, so the apps hold a client ID and no secret. Trakt
  returns to `gooofystudios.com/arclight/trakt`, which opens the app through associated domains and
  App Links. If that fails, the page has a button that opens the app.
- TVs show a code and a QR code for Trakt's activation page instead, and check whether the code was
  approved until it expires.
- Titles are matched by IMDb, TMDB and TVDB IDs. Episodes use their show's IDs with the season and
  episode number.
- The first connection merges. Watched on either side becomes watched on both, and Trakt only gets
  what it's missing, dated with the server's last played date. A device that receives the sign-in
  through sync doesn't merge again.
- After that the most recent change wins. Marking something as unwatched removes only the plays
  this device sent to Trakt, and an older Trakt play won't mark it as watched again. Removing a
  play on Trakt changes nothing on the server.
- Changes made offline wait in a queue on the device with their own time. Trakt allows one write a
  second, and when it asks the app to slow down, the app waits as long as it's told.
- Changes made in other Emby apps after connecting aren't sent, and a title added to a server later
  isn't marked from old Trakt history. Sync now covers both: it repeats the full compare and fills
  in what either side is missing. Titles watched on both sides are skipped.
- Each profile has three switches, on by default and synced: Send to Trakt, Send titles you mark and
  Get from Trakt. Turning off sending also drops changes still waiting in the queue. Plays missed
  while Get from Trakt is off arrive with Sync now.
- If the Emby server has its own Trakt plugin, a title watched in Arclight reaches Trakt twice.
  Turning off the plugin or Send to Trakt fixes that.
- IMDb and Rotten Tomatoes ratings on details pages also come from Trakt. They're free, need no
  Trakt sign-in and use only the client ID and the title's IMDb ID (the show's, for an episode).
  The device keeps the last 500 titles' ratings. Ratings older than a day still show at once while
  Arclight asks Trakt for new ones.
- When Trakt has no rating or the Online ratings switch is off, the page shows Emby's own. Emby's
  community rating can come from IMDb or TMDB and doesn't say which, so it gets a star instead of the
  IMDb logo. Episode lists always use it, to avoid a request per row.

## Profiles

Profiles are free. Syncing them to other devices needs Pro.

- A profile signs in to each server as its own server user, so watch history stays on the server.
  The main profile uses the sign-ins added in Settings. A server a profile isn't linked to is hidden
  for it.
- Each profile signs in with its own device ID (this device's ID plus the profile ID), so two
  profiles on the same server user don't replace each other's token.
- Home screen, audio language, subtitle style, skipping, next episode, mark as watched and HDR10
  belong to a profile. Theme, mode and media badges are shared.
- Kid profiles send a rating limit (`MaxOfficialRating`) with every request, and the server user's
  own parental settings still apply. Emby ignores the limit on its Resume and Latest endpoints, so
  kid profiles read those rows from `/Items` instead.
- A PIN is stored as a hash. Forgot PIN asks for the password of the profile's server user and
  turns the PIN off when it works. It isn't offered when that server user has no password.
  For Plex it asks for the Plex Home PIN.

In the stores, sessions carry a profile ID and only the active profile's are shown. Per-profile
settings are stored under `profile.<id>.<key>` (the main profile keeps the plain key), and synced
server keys are `<profile>/<server>` for every profile but the main one.

## Billing

![Billing](../diagrams/billing.svg)

| Where you buy                                      | How                                               | Why                                                                                                                               |
|----------------------------------------------------|---------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------------------|
| Apple devices                                      | App Store in-app purchase                         | Required on tvOS. Default everywhere on Apple                                                                                     |
| Android devices                                    | Google Play billing                               | Default on Play                                                                                                                   |
| Windows, Linux, web                                | Paddle checkout at `arclight.app/pro`             | No store to go through                                                                                                            |
| Phone or tablet, where the store allows a link out | "Buy on the web" link to the same Paddle checkout | Lower fees. Rules differ by storefront and change often, so we turn this on per region only after checking the current guidelines |

- **Paddle** is the merchant of record: it charges the card, handles VAT and US sales tax, and
  issues receipts. We don't register for tax anywhere.
- RevenueCat tracks Paddle purchases next to store purchases, so `arclight_pro` is one entitlement whatever
  the source.
- Web checkout needs an account (the purchase has to attach to something), so the checkout page asks
  for your account number or creates one.
- Apple Family Sharing is enabled on App Store products. Web purchases cover one account.
- If you bought Pro in a store before creating an account, signing in (`logIn(uuid)`) links that
  purchase.
- Restore Purchases is available on every store platform and works anonymously within that store. It
  doesn't sign anyone in, and it moves the purchase away from the account that had it.
- Signing in moves it back: when the account has no Pro, the app checks the store account on that device
  and links any purchase it finds. This only happens on sign-in, so two accounts on one store account
  don't keep taking the purchase from each other.

Products, prices and the free vs Pro split are in [Pricing](../product/04-pricing.md).

## Supabase project layout

```
supabase/
├── migrations/          SQL schema, RLS policies, updated_at triggers
├── functions/
│   ├── create-account/  Checks Pro, then creates the Auth user from a login key (never sees the number)
│   ├── renew-access/    Checks Pro again when an account's paid time runs out
│   └── delete-account/  Deletes the user and everything they synced
└── tests/               RLS and function tests against a local Supabase (CI)
```

From Kotlin we use [supabase-kt](https://github.com/supabase-community/supabase-kt) (Auth,
PostgREST, Realtime, Functions). It's built on Ktor, which we already use. If a module doesn't build
for a target we need (we check each time we add a platform), we call the same REST endpoints
with Ktor
directly. Supabase is plain HTTP, so there's always that fallback.

## Environments

|                    | Dev                                  | Prod                     |
|--------------------|--------------------------------------|--------------------------|
| Supabase project   | `arclight-dev`                       | `arclight-prod`          |
| RevenueCat project | Sandbox                              | Production               |
| Paddle             | Sandbox                              | Live                     |
| Sentry             | Off                                  | `production`             |
| Config             | Debug builds read dev URL + anon key | Release builds read prod |

The Supabase anon key is public by design; RLS is what protects data.

## Rejected alternatives

- **Firebase.** Worked well on Apple and Android, but has no real desktop JVM or Kotlin/Wasm story,
  and lock-in is high. Supabase is Postgres plus HTTP, which runs everywhere Ktor runs, and we could
  self-host it.
- **Sign in with Apple / Google.** Ties identity to a big platform account and collects an email we
  don't need. Account numbers are simpler and more private.
- **Random vault key with device approval** (our first design). Survives a leaked number, but
  needs an existing device to approve every new one and leaves a "re-enter passwords" path. With
  account numbers, the number already gives full access, so deriving the vault key from it adds no
  new risk and removes all of that.
- **RevenueCat Web Billing on Stripe.** Slightly cheaper, but we'd be the merchant and own tax
  registration and filing.
- **PowerSync / other sync services.** Less code, but another paid dependency and a second SQLite
  layer next to SQLDelight, for very little data.
