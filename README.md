# RxPlay

**A modern, offline-first Android music player with system media controls, smart playback scheduling, and a floating YouTube video experience.**

![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Playback-AndroidX%20Media3-4A5568)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Build](https://img.shields.io/badge/Build-not%20verified-orange)

> **Development status:** Phases 1–4 and the subsequent PiP/state-management updates have been written, but the project **has not yet been compiled, run, or device-tested** in the authoring environment. All features below describe implemented source code unless explicitly marked as planned. Android Studio validation is required before release.

---

## Overview

RxPlay brings local music, playlists, playback history, and time-based audio schedules into one responsive Android application. It uses **Kotlin**, **Jetpack Compose**, **Material 3**, and **AndroidX Media3**. Its grey, white, and warm-gradient interface includes an animated mini player and a dedicated now-playing screen.

For online media, RxPlay separates **authorized direct audio streams** (played through Media3) from **YouTube videos** (played through the official embedded player). This distinction is essential for accurate playback state and compliance with provider restrictions.

### Tech stack

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM, repositories, reactive state |
| Audio playback | AndroidX Media3 / ExoPlayer / MediaSessionService |
| Dependency injection | Hilt |
| Local persistence | Room |
| Library indexing | Android MediaStore |
| Scheduling | AlarmManager + BroadcastReceiver |
| Online video | YouTube IFrame Player embedded in WebView |
| Minimum Android version | Android 8.0 (API 26) |
| Compile / target SDK | 36 / 36 |
| Gradle | 8.11.1 |
| Recommended Gradle JDK | 17 |

## Features

### 🎵 Local library and playback

- Discover local audio through MediaStore with off-main-thread queries and safe cursor handling.
- Browse songs, albums, artists, genres, folders, playlists, and favorites.
- Search, sort, and manually refresh the music library.
- Use an animated mini player and a full-screen player with seek, repeat, shuffle, and speed controls.
- Open the playback queue to play, move, remove, or clear items.
- Save favorites and playback history; browse recently played and most played tracks.
- Set a sleep timer with fade-out.
- Use a custom seek bar with drag/tap interaction, time bubble, haptics, and accessibility range semantics.

### 🎧 Background playback and media controls

A **single `ExoPlayer` instance** lives in `RxPlaybackService` (`MediaSessionService`) rather than inside a screen.

- Continue supported local or authorized stream playback while navigating away or locking the screen.
- Expose system media controls through MediaSession for the notification, lock screen, and supported Bluetooth/headset controls.
- Handle audio focus, becoming-noisy events, and playback wake locks.
- Publish shared playback state through `PlayerController` and `StateFlow`.
- Queue controller commands until the session connection is ready.

> Android and OEM battery-management rules can still affect long-running background playback. A dedicated **Quick Settings `TileService`** is planned; it is **not** listed as complete.

### ⏰ Smart playback scheduler

Create time-based playback schedules for local audio:

- One-time, daily, weekdays, or custom-day recurrence.
- Per-schedule enable/disable controls.
- Optional auto-stop, initial volume/fade-in, and repeat-track settings.
- Room persistence for schedules and execution history.
- Exact alarms when eligible and permitted; an explicitly labeled approximate fallback otherwise.
- Future-alarm restoration after reboot, app update, time/time-zone changes, and relevant permission changes.
- Idempotent trigger handling, missed-execution reporting, and missing-file status.

**Scheduling caveats:** The manifest declares `SCHEDULE_EXACT_ALARM`, not `USE_EXACT_ALARM`. Exact-alarm access and related Google Play policy eligibility must be reviewed before publishing. Android background-start rules and OEM restrictions may prevent playback even when an alarm triggers. The boot receiver re-registers future schedules; it does not automatically start audio. Playlist/shuffle scheduling remains planned.

### ▶️ YouTube links and floating video (PiP)

Paste or share a supported YouTube link from `youtube.com` or `youtu.be` (including watch, Shorts, embed, live, and supported playlist URL forms).

**Current intended flow:**

1. Paste a valid YouTube URL in **Online** and tap **Play**.
2. RxPlay saves it in the recent URL history, then clears the input.
3. A dedicated `YouTubeVideoActivity` opens and requests Picture-in-Picture (PiP) once the embedded player is ready, where the device/player permits it.
4. If PiP cannot start, the visible dedicated player remains available.
5. Replay saved URLs from **Recently Played URLs**.

Additional behavior:

- The embedded player uses the official YouTube IFrame playback mechanism in a WebView.
- Local Media3 playback relinquishes its old queue/session controls before a YouTube video starts, preventing stale Play commands from restarting the previously played local song.
- YouTube and local audio do **not** share a fake playback state: the video Activity manages its own iframe state.
- Starting a new local or scheduled track closes an active YouTube video player.
- Playback/embedding errors offer an **Open in YouTube** handoff.

> **Important: PiP is not screen-off background YouTube audio.** Embedded video must remain visible while playing. RxPlay intentionally pauses YouTube video on screen-off and does not extract YouTube audio, run a hidden video player, or promise lock-screen YouTube listening. Embedding, autoplay, and PiP support depend on YouTube and the Android device. Use the official YouTube app for eligible background listening.

### 🌐 Direct online audio

- Authorized direct HTTPS audio URLs use the Media3 playback service.
- Compatible stream types may include MP3, AAC, or HLS, subject to format/decoder and server support.
- Recent online URLs are persisted for convenient replay.
- Unlike YouTube embeds, eligible direct audio streams can use the existing background media controls.

### 🎨 Interface and permissions

- Warm grey/white gradient theme with light and dark appearances.
- Artwork-driven player visuals, blurred backgrounds, animated controls, and polished mini-player states.
- Permission flow with explanation, runtime request, Settings recovery, and re-check on resume.
- Lifecycle-aware state updates through `StateFlow`.

## Architecture

```text
UI (Jetpack Compose)
    ├── Home / Library / Player / Online / Scheduler
    └── ViewModels + reactive state
             │
             ├── PlayerController ── MediaController
             │                         │
             │                  RxPlaybackService
             │                  (MediaSession + ExoPlayer)
             │
             ├── MediaStore repositories ── Local audio
             ├── Room repositories ──────── Favorites / history / schedules
             └── ScheduleManager ───────── AlarmManager
                                          │
                                    ScheduleReceiver
                                          │
                                    ScheduleExecutor

Online YouTube URL ── YouTubeVideoActivity
                         └── WebView + official IFrame + Android PiP
```

The **Media3 service is the authority for local/direct-stream audio state**. The YouTube embed has a separate lifecycle and cannot be controlled by pretending that the old local queue is the active media item.

## Getting started

### Prerequisites

- Android Studio **Narwhal or newer**, with Android SDK Platform 36 installed.
- **JDK 17** selected as the **Gradle JDK** (JDK 21 is another compatible option for Gradle 8.11.1).
- Android SDK build tools and project dependencies available to Gradle.
- An Android device or emulator running API 26 or higher; use a physical device for meaningful background/PiP/alarm testing.

### Open and configure

1. Open the project folder in Android Studio.
2. Go to **Settings → Build, Execution, Deployment → Build Tools → Gradle**.
3. Set **Gradle JDK** to **JDK 17**, for example the installed Eclipse Temurin 17.
4. Keep the Gradle distribution at **8.11.1** and sync the project.
5. Install the required Android SDK components if prompted.
6. Build, install, and grant only the permissions needed for the features you use.

**Gradle/JDK note:** Gradle 8.11.1 **cannot run on Java 25**. You can leave Java 25 installed on the computer; select JDK 17 or another compatible JDK specifically for Gradle. If the Gradle wrapper files are absent, generate them with a compatible locally installed Gradle distribution:

```bash
gradle wrapper --gradle-version 8.11.1
```

### Build and test

**Windows (PowerShell):**

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest
```

**macOS / Linux:**

```bash
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
```

A successful debug build usually writes an APK to `app/build/outputs/apk/debug/`. **No successful compile or test run has been verified for this source snapshot.**

## Permission and platform requirements

| Capability | Notes |
| --- | --- |
| Local music access | Appropriate MediaStore audio permission for the Android version; explain and recover from denial |
| Foreground audio playback | Media playback foreground-service declarations and Android lifecycle requirements |
| Exact playback schedules | `SCHEDULE_EXACT_ALARM` special access, where available and eligible |
| Boot rescheduling | Boot-completed broadcast handling, without launching music from the boot receiver |
| YouTube / direct streams | Internet access; YouTube playback remains subject to iframe and provider restrictions |
| PiP | Device/OS support, visible video, and supported iframe behavior |

Do not use all-files access merely to index music, and do not bypass platform limits using hidden playback or unauthorized stream extraction.

## Device test checklist

- [ ] Grant/deny/revoke library permission and verify appropriate empty/error/recovery states.
- [ ] Browse songs, albums, artists, genres, and folders; refresh the library.
- [ ] Play a local track, lock the screen, and use notification/headset media controls.
- [ ] Test seek, shuffle, repeat, queue edits, favorites, and sleep timer.
- [ ] Create exact and approximate schedules; test missed, modified, canceled, and missing-file cases.
- [ ] Restart the device and verify future schedules are re-registered.
- [ ] Play a local song, then paste a valid YouTube URL and tap **Play**.
- [ ] Verify direct video-screen/PiP routing, URL input clearing, and a new recent-history entry.
- [ ] Verify the prior local song does **not** restart from a stale media notification or headset Play command.
- [ ] Reopen a saved URL and confirm that only one YouTube player instance remains active.
- [ ] Test iframe autoplay rejection and videos with embedding disabled; verify the official-app handoff.
- [ ] Lock the screen during YouTube PiP and verify that embedded YouTube playback pauses as intended.
- [ ] Play an authorized direct audio stream and verify legitimate background media controls.
- [ ] Run unit tests and a debug/release build on a properly configured Android SDK environment.

## Development roadmap

| Area | Source status |
| --- | --- |
| Foundation, Compose theme, Media3 playback core | Implemented in source; unverified |
| Local library, player screens, permissions | Implemented in source; unverified |
| Room favorites/history, queues, sleep timer | Implemented in source; unverified |
| Albums, artists, genres, folders, playlists | Implemented in source; unverified |
| Scheduler and reboot re-registration | Implemented in source; unverified |
| YouTube URL embed, share sheet, dedicated player, PiP | Implemented in source; unverified |
| Direct-to-PiP URL routing, input reset, recent history, stale-local-state fix | Implemented in source; unverified |
| Direct HTTPS audio playback | Described in later source updates; device verification required |
| Queue persistence across process death | Planned |
| Drag-to-reorder queue | Planned |
| Scheduling a playlist or shuffled source | Planned |
| Quick Settings `TileService` | Planned |
| Document picker | Planned |
| Settings, equalizer, instrumented tests, final polish | Planned / incomplete |

## Known limitations

- **No validated build yet:** This snapshot has not been compiled or tested in the original authoring environment. Fix any Gradle, SDK, or dependency issues found during the first local build.
- **OEM background limits:** Manufacturers may interrupt playback or suppress alarms.
- **Exact scheduling:** Permission, Google Play policy, foreground-service launch rules, and device power management determine reliability.
- **YouTube playback:** PiP availability is conditional; embedded YouTube video intentionally stops on screen-off, and third-party background YouTube audio is not supported.
- **Video embedding:** Private, blocked, or non-embeddable videos may fail with an iframe error (including error 153). Use the official YouTube handoff.
- **Media resumption:** Media3 system controls belong to local/authorized audio, not the embedded YouTube iframe.
- **Pending functionality:** The roadmap identifies features not yet complete.

## Contributing and quality expectations

Keep the playback service as the single authority for local/authorized audio, avoid duplicate player instances, preserve the distinct YouTube lifecycle, and test state transitions across Activities, PiP, notification controls, and scheduled execution. New features should include meaningful error states and tests.

---

**RxPlay** — *Your music, your schedule, your listening experience.*


## Phase 5 — Settings, equalizer, diagnostics, tests (not compiled yet)
- **Settings tab** (5th tab): theme (System/Light/Dark, applied app-wide incl. system-bar icons), resume last queue,
  default sleep timer (highlighted in the player) + fade-out, library refresh, music-access status, notification status,
  Quick Settings tile guidance/“Add tile”, schedule diagnostics, equalizer, About.
- **Resume last queue**: local tracks only, restored paused at the saved position after the library loads; files deleted
  since are dropped; streams are never restored. Stored in DataStore (`QueueSnapshot`).
- **Equalizer**: platform `Equalizer`/`BassBoost`/`Virtualizer` attached by `RxPlaybackService` to the ExoPlayer audio session
  (re-attached when the session id changes). Presets from the device, per-band sliders, bass boost, surround; settings persist.
  Unsupported devices/outputs show an explanatory “unavailable” state instead of failing.
- **Schedule diagnostics**: exact-alarm access, registered-vs-active alarms (with “Re-register now”), music access,
  notifications, battery optimization, OEM background-limit hint, recent missed/failed schedules. Rules live in
  `ScheduleDiagnostics` (pure, unit-tested); the screen refreshes when you return from system settings.
- **Tests**: unit — `EqMathTest`, `AppModelsTest`, `ScheduleDiagnosticsTest` (+ existing). Instrumented (device/emulator) —
  `DatabaseInstrumentedTest` (schedule persistence/edit/delete/log pruning, playlist order/reorder/delete).
  Run: `./gradlew :app:testDebugUnitTest` and `./gradlew :app:connectedDebugAndroidTest`.
- Still manual/device-only: notification & Quick Settings commands, reboot restoration, process recreation, OEM behavior.
