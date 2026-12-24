# Security

Please don't report security problems in a public issue. Use **Report a vulnerability** on the
repository's Security tab, or email gooofy.dev@gmail.com. Include the steps to reproduce it and the
app version.

Only test against your own account and your own servers.

## What isn't a secret

The app contains a Supabase publishable key, RevenueCat public keys, a Trakt client ID and Sentry
addresses. Anyone can read them from an installed app, so finding one isn't a vulnerability. What
protects the data is on the server: each account can only reach its own rows, only paid accounts can
sync, and everything synced is encrypted before it leaves the device.
