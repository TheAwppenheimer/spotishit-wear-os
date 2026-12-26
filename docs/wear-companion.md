# Wear OS companion

This repository extends SpotiShit's existing native Wear OS companion for a Samsung Galaxy Watch 8 Classic. The watch is a remote display and control surface. The phone remains responsible for playback and library state. This integration does not use Spotify OAuth or Spotify Web API.

## Communication boundary

The phone and watch use the existing Wear OS Data Layer bridge and the shared protocol in `android/wear/shared/com/music/spotui/wear/shared/WearProtocol.kt`. The phone-side implementation is in `android/app/src/mobile/java/com/music/spotui/wear/WearBridge.kt`. This is distinct from the encrypted phone-to-TV local-network protocol and from the plugin AIDL API.

The bridge already publishes Now Playing metadata, position, playback status, like/shuffle/repeat state, artwork, connection state, and a bounded queue window. It accepts transport, seek, like, shuffle, repeat, queue-row selection, and output handoff commands. The existing watch also supports browsing/search through the phone's media browser. The initial source-level assessment and known protocol gaps are in [the pre-implementation audit](wear-companion-audit.md).

## Current watch experience

- Double-tap the central play/pause control to switch the rotating bezel between seek and media-volume control. A single tap remains play/pause.
- Each seek detent requests a five-second move. Volume detents use the active media device's system volume step.
- The Now Playing layout uses round-screen spacing, large controls, cached blurred artwork, and scrolling marquee text for long titles and artist names.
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

The current source changes were built as a release variant and installed during development on the target watch. The latest ambient view, marquee, bezel steps, frame rate and ambient timeout behavior have not all been re-measured and visually verified together. No performance claim is made here. Verify the behavior on the target watch before publishing a release build.

## Distribution

This checkout includes SpotiShit source under the repository's AGPL-3.0 license and retains its license and third-party notices. Review the root `LICENSE`, `NOTICE.md`, `licenses/`, and shipped dependency inventory before distributing a build. The initial audit discusses source availability, signing, reused code, trademarks, and content-provider rights; it is not a legal clearance.
