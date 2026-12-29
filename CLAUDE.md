# Claude Code handoff

This is the SpotiShit source repository with the Wear OS companion work in the current branch. Start by reading `docs/wear-companion.md`, then inspect the source diff before making changes.

## Product constraints

- SpotiShit is the playback backend. Do not add a watch-side audio engine.
- Do not integrate Spotify OAuth or Spotify Web API.
- Keep the watch and phone on the existing Wear OS Data Layer protocol unless a documented gap requires a versioned extension.
- The TV LAN protocol and plugin AIDL API are separate interfaces; do not conflate them with the watch contract.

## Main implementation areas

- `android/wear/src/main/java/com/music/spotui/wear/ui/NowPlayingScreen.kt`
- `android/wear/src/main/java/com/music/spotui/wear/ui/ArtworkBackground.kt`
- `android/wear/src/main/java/com/music/spotui/wear/ui/AmbientNowPlayingScreen.kt`
- `android/wear/src/main/java/com/music/spotui/wear/WearActivity.kt`
- `android/wear/shared/com/music/spotui/wear/shared/WearProtocol.kt`
- `android/app/src/mobile/java/com/music/spotui/wear/WearBridge.kt`

## Build

From `android`:

```powershell
./gradlew.bat :wear:assembleDebug
./gradlew.bat :wear:assembleRelease
```

For device work, check `adb devices -l` first because the watch's wireless debugging endpoint can change. Do not commit generated APKs, screenshots, signing keys, or machine-specific device addresses.

## Current state

The Now Playing screen has double-tap bezel-mode switching, five-second seek detents, media-volume detents, long-text marquee, cover reveal, and an ambient view with clock and metadata. More leads to lyrics that follow the song, search, playlist shortcuts and the sleep timer. Up next has an edit mode to move and remove songs. The target watch has run a development build of an earlier version, before the move to Spotishit 2.3.0. Recheck on-device behavior and ambient timing before making performance or release-readiness claims. See `docs/wear-companion.md` for details and limitations.
