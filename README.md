<div align="center">

<img src="docs/assets/logo.png" width="128" alt="Spotishit logo">

# Spotishit for Wear OS

**An unofficial fork of [Spotishit](https://github.com/obeliskbots/spotishit) that builds out its watch app.**

![License: AGPL-3.0](https://img.shields.io/badge/license-AGPL--3.0-blue)
![Based on Spotishit 2.3.0](https://img.shields.io/badge/based%20on-Spotishit%202.3.0-e5484d)
![Wear OS](https://img.shields.io/badge/Wear%20OS-3%2B-4285f4?logo=wearos&logoColor=white)

[The goal](#the-goal) ·
[What this fork adds](#what-this-fork-adds) ·
[Status](#status) ·
[Building](#building) ·
[Installing](#installing) ·
[Credits](#credits)

</div>

---

## The goal

Spotishit is an open-source music player for Android phones and Android TV, made by O.B.L. and the
Spotishit contributors. It already comes with a small Wear OS app. This fork works on turning that
app into a full companion: everything you would reach for your phone to do while music plays should
work from your wrist, on a round screen and with a rotating bezel. The watch it is made for is the
Samsung Galaxy Watch 8 Classic.

The phone stays in charge. It finds and plays the music and holds the library; the watch shows what
is playing and controls it. The watch app needs no Spotify login of its own.

If you want the music player itself and have no use for the watch changes, get the
[original project](https://github.com/obeliskbots/spotishit).

## What this fork adds

- **Rotating bezel.** On Now Playing the bezel seeks in five-second steps or changes the volume.
  Double-tap play/pause to switch between the two.
- **Lyrics.** Timed lyrics follow the song, and a tap on a line goes there. The screen stays on while
  they play, which can be turned off under More.
- **Search.** Type or dictate on the watch, then play what the phone finds.
- **Queue editing.** In Up next, tap Edit and then a song to move it to the top, up or down, or to
  remove it.
- **Playlist shortcuts.** Start a playlist with one tap under More > Playlists. The ones pinned in the
  phone's library come first.
- **Sleep timer.** Stop the music after a set time or at the end of the song, also when the watch
  itself plays the sound.
- **Cover reveal.** Pull down on Now Playing to see the artwork with a clock.
- **Ambient view.** A dim clock with the title and artist when the watch goes to sleep. Waking it
  returns to the page that was open.
- **Round-screen layout.** Long titles scroll and stay clear of the progress ring.

Spotishit's own watch app already had the Now Playing controls, the queue, the library, song
recognition, the tile and playing sound on the watch itself. They are all still here.

Nearly all changes are in [`android/wear`](android/wear) (the watch app) and
[`android/app/src/mobile/java/com/music/spotui/wear`](android/app/src/mobile/java/com/music/spotui/wear)
(the phone's side of the connection). The rest of the source is Spotishit 2.3.0, because the watch
app is built together with the phone app and works only with it.
[See every change](https://github.com/obeliskbots/spotishit/compare/v2.3.0...TheAwppenheimer:spotishit-wear-os:main).

## Status

This is work in progress. The current version builds and passes its watch tests, but has not yet been
tried on a real watch. Still to check there: bezel steps, lyrics timing, the ambient view and battery
use.

## Building

You need JDK 21 and the Android SDK with `platforms;android-36` and `build-tools;36.0.0`, found
through `ANDROID_HOME` or `android/local.properties` (`sdk.dir=...`).

```bash
git clone https://github.com/TheAwppenheimer/spotishit-wear-os.git
cd spotishit-wear-os/android
./gradlew :app:assembleMobileRelease :wear:assembleRelease
```

| APK | Path under `android/` |
| --- | --- |
| Phone | `app/build/outputs/apk/mobile/release/` (`arm64-v8a` for almost every phone) |
| Watch | `wear/build/outputs/apk/release/wear-release.apk` |

Build both on the same computer. The watch and the phone only connect when both apps are signed with
the same key, and a build is signed with the debug key of the computer it was made on.

The watch tests run with `./gradlew :wear:testDebugUnitTest`. More build notes are in
[`android/README.md`](android/README.md).

## Installing

1. Back up your settings in the phone app (Backup and restore), then uninstall the official Spotishit
   from the phone and the watch. Android does not install this build over it, because it is signed
   with another key. Uninstalling erases the app's data.
2. Install the phone APK on the phone.
3. Turn on wireless debugging in the watch's developer options, then install the watch APK:

   ```bash
   adb connect WATCH_IP:PORT
   adb -s WATCH_IP:PORT install wear-release.apk
   ```

The official watch app does not connect to this phone app, and the other way round.

## More documentation

- [Wear OS companion notes](docs/wear-companion.md): how the watch and the phone talk, and the known
  limits.
- [Spotishit's own README](https://github.com/obeliskbots/spotishit/blob/v2.3.0/README.md): the
  player's features, extensions, architecture and TV app.
- [CONTRIBUTING.md](CONTRIBUTING.md) and [SECURITY.md](SECURITY.md) come from Spotishit.

Please do not report problems with this fork to the Spotishit project.

## Credits

Spotishit is made by O.B.L. and the [Spotishit contributors](https://github.com/obeliskbots/spotishit),
and nearly everything in this repository is their work. The projects that Spotishit builds on, among
them BitChord and Revera, are credited in [NOTICE.md](NOTICE.md) and
[`licenses/UPSTREAM.txt`](licenses/UPSTREAM.txt). This fork is not made or endorsed by the Spotishit
project.

## Legal

Spotishit is free software: you can redistribute it and modify it under the terms of the
[GNU Affero General Public License version 3](LICENSE). It is distributed in the hope that it will be
useful, but **without any warranty**.

Spotishit is not affiliated with, endorsed by, or sponsored by Spotify AB or any other music
service. All product names and trademarks are the property of their owners and are used only to
identify the services a user chooses to connect. Spotishit does not host or distribute music. Users
are responsible for using it, and any extension they install, in line with the law and with the
terms of the services they connect. See [NOTICE.md](NOTICE.md) for the full notice and upstream
attributions, and [`licenses/`](licenses) for third-party licence texts.
