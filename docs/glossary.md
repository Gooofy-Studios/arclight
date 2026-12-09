# Glossary

| Term                        | Meaning                                                                                                  |
|-----------------------------|----------------------------------------------------------------------------------------------------------|
| **Container**               | File format that wraps streams: MKV (Matroska), MP4, MOV, TS. Says nothing about quality                 |
| **Demux**                   | Split a container into its separate compressed streams                                                   |
| **Remux**                   | Change the container without re-encoding streams. Cheap for the server, lossless                         |
| **Transcode**               | Re-encode a stream. Expensive for the server, loses quality, and usually drops DV                        |
| **Direct play**             | The client plays the original file as-is                                                                 |
| **Passthrough / bitstream** | Send compressed audio unchanged over HDMI so the receiver decodes it                                     |
| **HDR10**                   | HDR with static metadata (one set of values for the whole film)                                          |
| **HDR10+**                  | HDR with dynamic per-scene metadata (Samsung-led)                                                        |
| **HLG**                     | Hybrid Log-Gamma, broadcast HDR that is backwards-compatible with SDR                                    |
| **Dolby Vision (DV)**       | HDR with dynamic per-scene metadata (the RPU), processed by the display                                  |
| **RPU**                     | Reference Processing Unit, the DV metadata carried as NAL units in the HEVC stream                       |
| **Base layer (BL)**         | The main HEVC video stream. In P7 / P8.1 it's a valid HDR10 stream by itself                             |
| **Enhancement layer (EL)**  | Second stream in dual-layer DV (P7) that extends the base layer                                          |
| **MEL / FEL**               | Minimal / Full Enhancement Layer. MEL adds almost nothing; FEL adds real detail (up to 12-bit)           |
| **DV Profile 5**            | Single layer, no HDR10 fallback. Common in streaming rips. Wrong colors without DV support               |
| **DV Profile 7**            | Dual layer (BL + EL + RPU). Used on UHD Blu-ray                                                          |
| **DV Profile 8.1 / 8.4**    | Single layer with an HDR10 (8.1) or HLG (8.4) compatible base. The most widely supported profile         |
| **`dvcC` / `dvvC`**         | DV configuration record in the container, declares profile, level and compatibility                      |
| **E-AC-3 / DD+**            | Dolby Digital Plus. Lossy, used by streaming services                                                    |
| **JOC**                     | Joint Object Coding, how Atmos objects are carried inside DD+                                            |
| **TrueHD**                  | Dolby's lossless codec. UHD Blu-ray Atmos is usually TrueHD + Atmos                                      |
| **DTS-HD MA / DTS:X**       | DTS's lossless codec / object-based extension                                                            |
| **LPCM**                    | Uncompressed multichannel audio. What a player sends after decoding locally                              |
| **Frame rate matching**     | Switching the TV refresh rate to match the content (24p film at 24 Hz) to avoid judder                   |
| **Dynamic range matching**  | Switching the TV between SDR, HDR10, HLG and DV modes to match the content                               |
| **Trickplay**               | Thumbnail previews while seeking                                                                         |
| **PGS**                     | Presentation Graphic Stream, image-based Blu-ray subtitles                                               |
| **ASS / SSA**               | Styled text subtitles with positioning and effects, common for anime                                     |
| **Quick Connect**           | Jellyfin's code-based login for devices without a keyboard                                               |
| **GDM**                     | Plex's local network discovery protocol                                                                  |
| **KMP**                     | Kotlin Multiplatform                                                                                     |
| **SKIE**                    | Touchlab tool that makes Kotlin APIs idiomatic in Swift                                                  |
| **Entitlement**             | RevenueCat's name for an unlocked feature set (`pro`)                                                    |
| **Vault key**               | Key that encrypts synced credentials. Derived from the account number on the device, never sent anywhere |
| **Account number**          | Random 16-digit number that is the whole Arclight account. No email or password                          |
| **Argon2id**                | Slow, memory-hard key derivation function. Turns the account number into the login key and vault key     |
| **Login key**               | Derived from the account number; proves account ownership to Supabase Auth, which stores only a hash     |
| **Supabase**                | Hosted Postgres with Auth, auto-generated REST API (PostgREST), Realtime and Edge Functions              |
| **RLS**                     | Row-level security: Postgres rules that limit every query to the signed-in account's rows                |
| **Edge Function**           | Small server function on Supabase (Deno / TypeScript), used for account creation and device linking      |
| **Paddle**                  | Web checkout and merchant of record: charges cards and handles sales tax / VAT for us                    |
| **Merchant of record**      | The company legally selling to the customer, responsible for tax and refunds                             |
| **Compose Multiplatform**   | JetBrains' version of Compose that runs on desktop (JVM) and in the browser (Wasm)                       |
| **Kotlin/Wasm**             | Kotlin compiled to WebAssembly so it runs in a browser                                                   |
| **libmpv**                  | The mpv player as a library. Our desktop engine                                                          |
| **libplacebo**              | mpv's rendering library; does HDR and Dolby Vision tone mapping                                          |
| **MSE**                     | Media Source Extensions: browser API for feeding video segments to `<video>` from script                 |
| **hls.js**                  | JavaScript HLS player built on MSE, for browsers without native HLS                                      |
