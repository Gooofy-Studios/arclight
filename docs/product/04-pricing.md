# Pricing

Every feature in the app is free, including Dolby Vision, Atmos, unlimited servers, profiles and Trakt.
The one thing we charge for is an account, because it's the only part that costs us money to run: it
keeps your setup on our server and syncs it between your devices.

## Free vs Pro

| Area                                                             | Free | Pro |
|------------------------------------------------------------------|------|-----|
| Playback in full quality, diagnostics, subtitles, casting        | ✅    | ✅   |
| Unlimited servers and the unified library                        | ✅    | ✅   |
| Automatic skip for intros and credits                            | ✅    | ✅   |
| Profiles, PINs and kid profiles                                  | ✅    | ✅   |
| Customizable home screen                                         | ✅    | ✅   |
| Trakt                                                            | ✅    | ✅   |
| Later: Live TV, SyncPlay, downloads                              | ✅    | ✅   |
| Account number                                                   |      | ✅   |
| Sync between devices (servers, sign-ins, settings, profiles)     |      | ✅   |

You need Pro to create an account. Signing in to an existing one is always possible, so nobody loses
access to their number or the option to delete it. When Pro ends, sync stops, but what was synced stays
on the server and everything on the device keeps working.

The server checks this, not only the app. See
[who can sync](../architecture/04-accounts-sync-billing.md#who-can-sync).

## Prices (USD)

| Plan     | Price  | Notes                                                  |
|----------|--------|--------------------------------------------------------|
| Monthly  | $0.99  |                                                        |
| Yearly   | $7.99  |                                                        |
| Lifetime | $24.99 | One-time; covers every platform with an account number |

Supabase's paid plan is $25 a month and includes 100,000 monthly users. After a 15% store fee, about 45
yearly plans pay for it.

Other storefronts use the App Store / Play price tier closest to these. The web checkout charges the
same prices, so nobody feels cheated for buying in the app.

### Market reference (US, researched Dec 2026)

|            | Monthly     | Yearly       | Lifetime      | Covers                                                                |
|------------|-------------|--------------|---------------|-----------------------------------------------------------------------|
| Infuse Pro | $1.99       | $16.99       | $99.99        | Apple only                                                            |
| VidHub VIP | ~$1.49–1.99 | ~$9.99–12.99 | ~$19.99–31.99 | Apple + Android via account binding; some lifetime tiers per platform |

All products map to the single RevenueCat entitlement **`arclight_pro`**.
See [accounts, sync & billing](../architecture/04-accounts-sync-billing.md#billing).

## Paywall rules

- Never interrupt playback with a paywall.
- Show the paywall only when someone creates an account, turns on sync or opens Pro in Settings.
- Every paywall has an **Already have Pro? Enter your account number** link, plus **Restore
  Purchases** where there's a store.
- The "Buy on the web" option only appears in storefronts where the store's current rules allow
  linking out. Check the rules per region before turning it on; they've been changing.

## Sources

- [Infuse prices (App Store tracker)](https://apppricinglab.com/app/apple/1136220934), [Infuse Pro purchases & Family Sharing](https://community.firecore.com/t/infuse-pro-purchases-upgrades-and-family-sharing/12057)
- [VidHub on the App Store (Canada)](https://apps.apple.com/ca/app/id1659622164), [VidHub on the App Store](https://apps.apple.com/app/id1659622164)
