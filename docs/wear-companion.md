# Wear OS companion

This repository extends SpotiShit's existing native Wear OS companion for a Samsung Galaxy Watch 8 Classic. The watch is a remote display and control surface. The phone remains responsible for playback and library state. This integration does not use Spotify OAuth or Spotify Web API.

## Communication boundary

The phone and watch use the existing Wear OS Data Layer bridge and the shared protocol in `android/wear/shared/com/music/spotui/wear/shared/WearProtocol.kt`. The phone-side implementation is in `android/app/src/mobile/java/com/music/spotui/wear/WearBridge.kt`. This is distinct from the encrypted phone-to-TV local-network protocol and from the plugin AIDL API.

The bridge already publishes Now Playing metadata, position, playback status, like/shuffle/repeat state, artwork, connection state, and a bounded queue window. It accepts transport, seek, like, shuffle, repeat, queue-row selection, and output handoff commands. The watch also browses and searches through the phone's media browser.

The `lyrics` request is an addition to that protocol. The phone looks the song up through the same source and cache as its lyrics screen and answers with the lines and, when it has them, their start times. The answer is kept below the Data Layer's 100 KB message limit. A phone app without this request answers with an error, which the watch shows as a failed load, so both apps need to be updated.

## Current watch experience

- Double-tap the central play/pause control to switch the rotating bezel between seek and media-volume control. A single tap remains play/pause.
- Each seek detent requests a five-second move. Volume detents use the active media device's system volume step.
- The Now Playing layout uses round-screen spacing, large controls, cached blurred artwork, and scrolling marquee text for long titles and artist names.
- Lyrics (More > Lyrics) follow the song when the lines have times. A tap on a line goes there. After a touch or a bezel turn the lines stay put for four seconds. Lyrics without times are plain text to scroll. Word times are not sent. The display stays on while lyrics are open and music plays; "Keep the screen on" at the end of More turns that off.
- Search (More > Search) opens the watch's own keyboard and dictation, then lists what the phone finds. A tap plays a song or opens an album, artist or playlist.
- Pulling down reveals the cover while the controls move with the transition. Ambient content fades the artwork toward black and shows a dim clock, title, and artist. Battery Saver suppresses the transition animation.
- The app's ambient screen runs under Wear OS ambient lifecycle handling. The system can return to the watch face after its configured timeout, so this view does not replace or own the watch face.

## Build

From the repository's `android` directory:

```powershell
./gradlew.bat :wear:assembleDebug
./gradlew.bat :wear:assembleRelease
```

The watch and phone variants share application identity and Data Layer expectations. A phone/watch install pair must also use compatible signing identities. Release signing must be coordinated with the SpotiShit phone app before distributing an installable companion.

## Verification status

The watch UI was written against Spotishit 2.1 to 2.2, and a release variant of that version was installed on the target watch during development. It has since been moved to 2.3.0, where the Now Playing screen keeps 2.3.0's translations, small-watch scaling and progress ring.

The 2.3.0 version has not been run on a watch. Check the bezel steps, ambient timeout, cover reveal, marquee and frame rate there before publishing a release build. No performance claim is made here.

## Distribution

This checkout includes SpotiShit source under the repository's AGPL-3.0 license and retains its license and third-party notices. Review the root `LICENSE`, `NOTICE.md`, `licenses/`, and shipped dependency inventory before distributing a build. Source availability, signing, reused code, trademarks and content-provider rights all need their own review.
