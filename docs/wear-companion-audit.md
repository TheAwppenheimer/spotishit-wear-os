# Initial SpotiShit Wear OS companion audit

This is the repository and protocol audit made before the current watch UI work. Its scope and phased plan are historical; see [current Wear OS companion notes](wear-companion.md) for the implementation status.

## Decision

Extend the existing Wear module and phone bridge rather than start a second companion. The checkout already includes a watch remote, a tile and a phone-side Data Layer bridge. The existing watch-speaker feature is outside the requested scope. Keep playback on the phone for the proposed experience.

## Scope and evidence

Reviewed [main at fe30d4fe7983535f090b5341178849430af13a9e](https://github.com/obeliskbots/spotishit/tree/fe30d4fe7983535f090b5341178849430af13a9e). Findings are from source and documentation inspection. No build, device test, or implementation was performed. Feature availability on a particular installed release remains unverified. Transport security implementation and its assessment are outside this review.

## Repository map

- `android/app` contains the phone and TV variants, player, library, lyrics, queue, and UI. The phone Wear integration lives under `src/mobile/java/com/music/spotui/wear`. The TV variant has a no-op Wear hook.
- `android/wear` contains the existing native Kotlin Compose watch app, navigation, Now Playing, list screens, tile, Data Layer client and optional watch playback and recognition.
- `android/wear/shared/.../WearProtocol.kt` is compiled into both sides. The Wear build uses application ID `com.music.spotishit`, min SDK 30, and Wear Compose and Tiles libraries. Build and signing distribution must be reconciled with the phone release.
- `android/app/src/main/.../ui/notification/PlaybackService.kt` exposes a Media3 session and browser. `SongPlayer` owns actual playback. The bridge uses both the session and internal player state.
- `android/spotify`, `android/innertube`, `modules/plugin-host` and plugin documentation cover source and extension integration. Their existence does not require a watch integration with any external music service.

## Phone and TV

The TV is a full player with its own UI and playback. The README describes QR or six-digit local-network pairing, phone control of TV playback, and synchronization of settings, themes, extensions and play order. Relevant application boundaries are `tvsync/TvPhoneLink.kt`, `TvCompanionService.kt`, `TvRemote.kt`, `TvSyncModels.kt` and `TvSyncSnapshotBuilder.kt`. The TV pairing UI and pairing server are separate from the Wear bridge.

At the application level the phone sends remote actions to the TV, the TV applies them to its player, and the phone receives a state response. TV synchronization snapshots include account, theme, preferences, extension and download information. These broad snapshots should not become the watch's library or playback contract.

TV remote actions documented in `TvRemote.kt` include toggle, play, pause, next, previous, seek, relative seek, volume, shuffle, repeat, playQueue, sound and state. The controller supplied by the TV UI handles queue navigation and list playback. TV behavior therefore depends on the active controller for some operations. The TV interface is not the Wear protocol. The existing Wear Data Layer integration is the preferable application boundary for this watch project.

## Existing Wear application contract

`WearProtocol.kt` defines the following application messages and state.

| Channel | Purpose |
| --- | --- |
| /spotishit/now | Published current state and bounded queue window |
| /spotishit/command | Short playback commands |
| /spotishit/request and /spotishit/reply | JSON requests with matching id |
| /spotishit/stream | Optional existing watch-speaker audio channel, outside scope |

The now item contains title, artist, album, trackId, durationMs, positionMs, positionAt, playing, loading, liked, shuffle, repeat, speaker, row, queue, cover, coverKey, accent, connected and stamp. Queue rows carry row, id, t, a, al and d. Repeat ordinal meanings in the shared contract are off, list, once and track. Cover is a small asset with a key and accent color.

Phone `WearBridge.kt` publishes changes and periodic position updates while a watch is nearby. It computes state from the player and uses a media browser for session actions. The watch derives progress from the last position and timestamp. The bridge checks roughly every second during playback and every two seconds otherwise. It loads cover art separately and republishes it when ready. The queue is a bounded window starting at the current row, not a complete editable queue.

### Available Wear commands

| Command | Effect |
| --- | --- |
| toggle, play, pause | Control phone playback when phone is speaker |
| next, previous | Navigate queue via session |
| seek:ms | Seek to a position |
| like | Toggle liked state |
| shuffle | Toggle shuffle |
| repeat | Cycle repeat mode |
| row:index | Play a queue row |
| hello | Request fresh state |
| speaker:watch, speaker:phone:row:ms | Existing output handoff |
| watch:ended:row, watch:skip:row, watch:state:playing:ms | Existing watch-speaker reporting |

The last two rows are outside the phone-only playback scope. Commands are mostly one-way. The bridge refreshes state after handling them, but a successful message send alone does not establish that the player applied the action.

### Requests and library

`children` takes a parent media ID, defaulting to root. `search` takes query. `play` takes item. `recognize` and `playRecognized` support existing song recognition. The list response contains items with id, title, subtitle, browsable and playable. Children use MediaBrowser.getChildren with first page size 100; search requests the first 60 results. The browser is also used by Android Auto. Its tree supplies the existing watch's Home and library browsing.

The app has playlists, albums, artists, liked songs and listening history in its library features. Verify each category's exact browser IDs and availability on an installed build before committing to watch navigation. The current Wear request format does not expose pagination, rich row artwork or explicit category types. Search is available at the bridge, but a dedicated search entry point was not established in the inspected watch navigation. Add one if missing.

## Lyrics and queue

The phone owns lyrics fetching and presentation. `LyricsViewModel` calls `LyricsApi.fetch` with title, artist, album and duration. `LyricsTiming.java` supports alignment, verification, shifts and transformations. The UI includes lyrics screens and a current-line strip. Sources can provide different timing detail. No lyrics request or lyric timeline appears in the current Wear contract. Add an explicit track-scoped response with plain text, optional line timestamps and optional word timestamps, and handle unavailable lyrics.

`PlaybackQueue.java` provides snapshots, listeners and queue operations. `QueueActions.java` exposes moveUpcoming and removeUpcoming. Manual entries also have ticket-based move and remove operations. Existing watch queue data supports viewing and selecting rows, but exposes no remove or reorder command. Verify the distinction between manual and generated entries before enabling edits. Use stable entry identities and a queue revision so duplicates and concurrent edits are handled correctly.

## Plugin API boundary

The separate plugin host uses versioned Android AIDL interfaces for source matching, streams, downloads, lyrics, settings and remote-device integrations. See `docs/plugins/ARCHITECTURE.md`, `API-CHANGES.md` and `modules/plugin-host`. These contracts serve extensions installed on the phone. They are distinct from the TV remote and Wear Data Layer messages. A watch is not a content plugin and should not receive source credentials or stream descriptors.

## Gap analysis

| Requirement | Existing support | Work needed |
| --- | --- | --- |
| Now Playing, cover, progress, transport, like, shuffle, repeat | State and commands exist | Verify UI and phone-only behavior on device |
| Volume | TV has volume action | Add a phone volume operation and volume state for watch; define media volume behavior |
| Library and shortcuts | Browser tree and selection | Confirm category coverage; add paging, shortcuts and configurable home |
| Search | Bridge request exists | Provide watch input and results, including empty and failure states |
| Lyrics | Phone fetching and timing exist | Add track-scoped retrieval and watch follow/scroll UI |
| Queue | Bounded view and select | Add revisioned removal and reorder where supported |
| Sleep timer | Phone has timer feature | Expose current timer, set and cancel; confirm fade semantics |
| Tile | Existing tile service | Review layout, freshness and actions against desired design |
| Rotary, haptics, connection recovery | Platform/UI foundations exist | Verify bezel focus, add feedback and stale-state handling |

## Proposed application architecture

Watch Compose screens use a single repository exposing state flows and commands. Retain the existing Wear bridge and Data Layer. Phone bridge maps requests into the session or existing internal functions. The phone remains authoritative for playback, library, queue, lyrics and timer. No Spotify OAuth or Web API is needed.

Google's Data Layer requires matching application IDs and signing identities across phone and watch. Establish the release signing and installation plan before choosing whether to distribute a fork or coordinate with upstream. An independently signed watch APK cannot simply pair with an upstream-signed phone APK through this mechanism. See [Data Layer overview](https://developer.android.com/training/wearables/data/overview).

Add an optional protocol version and capability list. Keep existing paths and fields compatible with older builds. Introduce additive request kinds for lyrics, queue pages and edits, volume and timer. Include request IDs, explicit outcomes, track or queue revision where relevant, and bounded page sizes. Reject stale edits with a refresh response. Treat unknown capabilities as unavailable. Avoid repeatedly transferring artwork or lyrics. Retain last known metadata with a visible stale indicator, refresh on reconnect, and expire pending requests.

Use Wear Compose rotary-aware lists with focus on the active scrollable screen. Make playback controls large, keep Now Playing one action away, and give lyrics a follow toggle so manual scrolling remains usable. Use a distinct dark green-accented visual identity. See [Wear Compose lists](https://developer.android.com/training/wearables/compose/lists).

## Distribution and licensing

The repository declares AGPL-3.0. Preserve notices and provide corresponding source for distributed covered binaries under the license, including relevant build materials. Modified versions supporting remote network interaction must assess the section 13 source-offer requirement. A separate companion's legal status depends on the actual relationship and code reused. Copying existing Wear code creates a strong reason to distribute the derived work under compatible AGPL terms. A separate process or package alone does not settle the question. Obtain legal review before release. See [AGPL-3.0](https://www.gnu.org/licenses/agpl-3.0.en.html).

The repository's `NOTICE.md` and `licenses/UPSTREAM.txt` identify GPL and AGPL upstream components including the app base, lyrics and Wear-related references. Font files include Montserrat under OFL 1.1. The phone bundles native FFmpeg/LAME components with LGPL terms and additional notices described in `licenses/ffmpeg/README.txt`. Avoid copying phone-only native dependencies into the watch. Review each shipped dependency and asset, including AndroidX and Google Play services terms, against the actual release dependency inventory. This audit does not certify all transitive licenses.

Keep copyright and attribution notices, track source provenance and publish source corresponding to each release. Review trademarks and avoid implying Spotify endorsement or copying proprietary assets. Lyrics and artwork rights and source-provider terms require separate review; software licensing does not grant rights to that content. The repository's notice says plugins are separately licensed. Public release remains conditional on dependency, content, branding, signing and store-policy review.

## Phased plan

1. **Baseline** — After approval, build the existing phone and watch variants, establish reproducible signing, record current behavior, and test on the Galaxy Watch 8 Classic.
2. **Contract** — Add capability discovery and compatible state extensions. Implement phone volume and timer adapters with tests.
3. **Library** — Verify browser categories, add paging and watch search, then shortcuts and home preferences.
4. **Lyrics and queue** — Add track-scoped lyrics, synchronized display and manual scrolling. Add revision-aware queue edits for supported entries.
5. **Watch experience** — Refine round layouts, rotary focus, haptics, tile, stale state and reconnection. Test accessibility and large text.
6. **Release review** — Exercise mixed versions, disconnections, rapid commands, duplicate tracks and missing timing. Audit shipped dependencies and notices, source availability, signing and distribution terms.

## Approval gate

No application implementation has begun. Approval is required before the baseline and development phases.
