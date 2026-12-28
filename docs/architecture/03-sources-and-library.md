# Sources and library

## Two kinds of source

| Kind              | Examples                                                  | Who owns metadata and watch state                                                                                     |
|-------------------|-----------------------------------------------------------|-----------------------------------------------------------------------------------------------------------------------|
| **Server source** | Jellyfin, Emby, Plex                                      | The server. Arclight reads and reports; the local DB is a cache                                                       |
| **File source**   | SMB, WebDAV, later NFS / FTP / cloud drives / local files | Arclight. It scans files, matches metadata from TMDB, and stores watch state (synced through Supabase when signed in) |

Both kinds produce the same domain model, so UI and playback code never care where an item came
from.

## Connector abstraction

```kotlin
interface SourceConnector {
    val kind: SourceKind

    suspend fun authenticate(request: AuthRequest): SourceSession
    suspend fun libraries(session: SourceSession): List<Library>
    fun items(session: SourceSession, query: ItemQuery): Flow<PagingData<MediaItem>>
    suspend fun item(session: SourceSession, id: ItemId): MediaItem
    suspend fun playbackInfo(session: SourceSession, version: MediaVersion, caps: DeviceCapabilities): StreamEndpoint
    suspend fun reportProgress(session: SourceSession, event: ProgressEvent)
}
```

Optional capabilities are separate interfaces so a connector only implements what its backend
supports:

| Interface                         | Jellyfin      | Emby     | Plex     | SMB / WebDAV      |
|-----------------------------------|---------------|----------|----------|-------------------|
| `QuickLoginSupport` (code on TV)  | Quick Connect |          | PIN link |                   |
| `MarkerSupport` (intro / credits) | ✅             | ✅        | ✅        |                   |
| `TrickplaySupport`                | ✅             | ✅        | ✅ BIF    |                   |
| `ServerTranscodeSupport`          | ✅             | ✅        | ✅        |                   |
| `LiveTvSupport` (P2)              | ✅             | ✅        | ✅        |                   |
| `Discovery`                       | UDP 7359      | UDP 7359 | GDM      | Bonjour / NetBIOS |

The web app can't do local discovery or SMB (browsers have no UDP or SMB access). There you add
servers by HTTPS address, and Plex servers come from your plex.tv account.

Jellyfin forked from Emby, so their connectors share a base client for the common API surface, with
subclasses for where they've diverged (auth headers, segments vs chapters for markers, API paths).

## Server addresses

Each saved server keeps its server Id and every address it is known by: the one you typed plus the local and remote addresses the server reports in `/System/Info/Public`. `ConnectionResolver` picks the one that works. It tries the current address first, then the others in parallel, and the first that answers with the same server Id wins, in the saved order. A new winner is saved without counting as a sync edit.

The check runs once per server after launch, again on every resume, and again when a request fails as unreachable. `SourceAccess` retries that request once on the new address.

When a request failed, no saved address answers and the server has a home address, the app looks for the same server Id on the home network (`ServerNetwork`), so a server whose IP changed is picked up by itself. A failed search is repeated after a minute at the earliest.

Addresses can be removed in the server's settings, except the last one. A removed address is remembered, so it doesn't come back when the server reports it again.

Discovery sends Emby's `who is EmbyServer?` broadcast to UDP port 7359 and lists the replies for 2.5 seconds on the Add server screen, leaving out servers already added. At the same time it checks port 8096 on every address of the home network, which finds servers that don't answer the broadcast. On iOS, local network access needs `NSLocalNetworkUsageDescription`, and broadcast on a real device also needs Apple's multicast networking entitlement.

Plex servers come from the linked Plex account instead of a typed address. When none of the saved addresses answer, the app asks plex.tv for the server's current ones. Plex's relay is tried last and never saved, so the app leaves it as soon as a direct address works again.

## Plex differences

- Linking shows a four-letter code and checks every two seconds whether it was accepted at plex.tv/link. Codes last 15 minutes and are replaced on their own. The account token is stored next to the server token, and syncs encrypted.
- Each profile can use its own Plex Home user, with that user's PIN if there is one.
- Plex has no favorites, so the heart, the menu entry and the filter are hidden for Plex titles.
- A conversion only starts after a `/decision` request with the same parameters. Subtitles inside the video file can't be downloaded directly, so the app asks for a conversion with WebVTT subtitles and joins the pieces.
- Audio and subtitle choices for a conversion are saved on the server for that user.
- Seek previews only show when the server has made its video preview thumbnails.

## File sources: building a library

![Share library scan](../diagrams/share-library-scan.svg)

- Scans are incremental and resumable, and run in the background on devices that allow it.
- Probing reads only the file header and the first few MB, not the whole file.
- `.nfo` files and local artwork take precedence over TMDB when present.

## Domain model

Every connector maps its backend's responses into these shared types, so the planner, the screens
and merging only ever see one model.

```kotlin
data class Source(
    val id: SourceId,
    val kind: SourceKind,
    val name: String,
    val endpoints: List<Endpoint>,
    val credentialRef: CredentialRef,
)

data class Library(
    val id: LibraryId,
    val sourceId: SourceId,
    val type: LibraryType,              // Movies, Shows, Mixed
)

data class MediaItem(
    val id: ItemId,
    val libraryId: LibraryId,
    val type: MediaItemType,            // Movie, Series, Season, Episode
    val title: String,
    val year: Int?,
    val providerIds: ProviderIds,       // TMDB, IMDb, TVDB
    val userData: UserData,             // played, position, favorite
    val versions: List<MediaVersion>,
)

data class MediaVersion(
    val id: VersionId,
    val sourceId: SourceId,
    val container: String,
    val sizeBytes: Long,
    val bitrate: Long,
    val editionName: String?,
    val streams: List<MediaStream>,
)

data class MediaStream(
    val index: Int,
    val type: StreamType,               // Video, Audio, Subtitle
    val codec: String,
    val language: String?,
    val dvProfile: DvProfile?,
    val hdrFormat: HdrFormat?,
    val channels: Int?,
    val isAtmos: Boolean,
    val isDefault: Boolean,
    val isForced: Boolean,
)

data class UnifiedItem(
    val key: ProviderKey,
    val providerIds: ProviderIds,
    val items: List<MediaItem>,         // the same title from every source
)
```

A source has many libraries, a library has many items, an item has many versions (files), and a
version has many streams (tracks). `UnifiedItem` sits on top and groups the same title across
sources.

`MediaItem.type` is an open set, so `track`, `album` and `artist` can be added later for music
without changing the structure.

## Unified library

With more than one source, the same film shows up more than once. We merge them like this:

1. **Key**: TMDB ID if present, otherwise IMDb, otherwise TVDB (episodes use series ID + season +
   episode).
2. **Merge**: all `MediaItem`s with the same key become one `UnifiedItem` with all their versions.
3. **Rank** versions for the current device:
    1. Can direct play > needs remux > needs transcode
    2. Best video the device can show (DV > HDR10+ > HDR10 > SDR; higher resolution)
    3. Best audio the device can output, in the same order as track selection
       (see [audio path](02-playback-pipeline.md#audio-path))
    4. Local connection > remote > relay
4. **Watch state**: when items from several servers merge, played state and position come from the
   most recent update across them, and progress is reported back to the server whose version was
   played.

Merging is on by default. Anyone who'd rather see every copy separately can turn it off.

## Local database

The DB (SQLDelight) stores:

- Sources and libraries
- A cache of server items for fast startup and offline browsing
- The full library of file sources
- Image URL cache keys (images themselves are cached by the platform image loader)

The cache is refreshed in the background: on app start, on pull-to-refresh, and through server
websocket events where supported (Jellyfin and Emby `LibraryChanged`, Plex notifications).

Server tokens and share passwords never go in the DB. They live in Keychain / Keystore, and the DB
only holds a reference. When you're signed in, sources sync through Supabase with credentials as
ciphertext (see [accounts, sync & billing](04-accounts-sync-billing.md)).
