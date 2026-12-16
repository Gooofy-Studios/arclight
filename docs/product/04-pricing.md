# Pricing

Freemium, with one firm rule: picture and sound quality are free. Correct Dolby Vision and Atmos are
Arclight's main feature, so the free version has to have them. Paywalling them would make the free
tier behave like the apps Arclight is meant to replace.

Pro is for people with more going on: more sources, more people in the house, more devices, plus
some conveniences.

## Free vs Pro

| Area                                                               | Free                                                                                                              | Pro                        |
|--------------------------------------------------------------------|-------------------------------------------------------------------------------------------------------------------|----------------------------|
| Sources                                                            | One server or one share                                                                                           | Unlimited                  |
| Playback quality                                                   | Full: Dolby Vision (incl. P7 conversion), HDR10/HDR10+/HLG, Atmos and lossless passthrough, display mode matching | Same                       |
| Diagnostics HUD                                                    | ✅                                                                                                                 | ✅                          |
| Browsing, search, resume, subtitles, next episode                  | ✅                                                                                                                 | ✅                          |
| Skip intro / credits                                               | Manual button                                                                                                     | Automatic                  |
| Unified library (merge across sources, best-version pick)          |                                                                                                                   | ✅                          |
| Arclight account sync (sources, settings, file-source watch state) |                                                                                                                   | ✅                          |
| Pro across every platform                                          |                                                                                                                   | ✅ (with an account number) |
| Profiles, PINs, parental controls                                  |                                                                                                                   | ✅                          |
| Customizable home screen                                           |                                                                                                                   | ✅                          |
| Trakt                                                              |                                                                                                                   | ✅                          |
| Later: Live TV, SyncPlay, downloads                                |                                                                                                                   | ✅                          |

Creating an account number is free and links any purchase to it. Sync and cross-platform Pro are
what the Pro entitlement adds.

## Prices (USD)

| Plan     | Price  | Notes                                                  |
|----------|--------|--------------------------------------------------------|
| Monthly  | $1.99  |                                                        |
| Yearly   | $14.99 | 7-day free trial (introductory offer)                  |
| Lifetime | $59.99 | One-time; covers every platform with an account number |

Other storefronts use the App Store / Play price tier closest to these. The web checkout charges the
same prices, so nobody feels cheated for buying in the app.

### Market reference (US, researched Dec 2026)

|            | Monthly     | Yearly       | Lifetime      | Covers                                                                |
|------------|-------------|--------------|---------------|-----------------------------------------------------------------------|
| Infuse Pro | $1.99       | $16.99       | $99.99        | Apple only                                                            |
| VidHub VIP | ~$1.49–1.99 | ~$9.99–12.99 | ~$19.99–31.99 | Apple + Android via account binding; some lifetime tiers per platform |

All products map to the single RevenueCat entitlement **`pro`**.
See [accounts, sync & billing](../architecture/04-accounts-sync-billing.md#billing).

## Paywall rules

- Never interrupt playback with a paywall.
- Show the paywall only when someone reaches for a Pro feature (adding a second source, creating a
  profile, enabling sync), plus once in onboarding after the first successful playback.
- Every paywall has an **Already have Pro? Enter your account number** link, plus **Restore
  Purchases** where there's a store.
- The "Buy on the web" option only appears in storefronts where the store's current rules allow
  linking out. Check the rules per region before turning it on; they've been changing.

## Sources

- [Infuse prices (App Store tracker)](https://apppricinglab.com/app/apple/1136220934), [Infuse Pro purchases & Family Sharing](https://community.firecore.com/t/infuse-pro-purchases-upgrades-and-family-sharing/12057)
- [VidHub on the App Store (Canada)](https://apps.apple.com/ca/app/id1659622164), [VidHub on the App Store](https://apps.apple.com/app/id1659622164)
