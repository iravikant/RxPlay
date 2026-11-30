<div align="center">

# 🎵 RxPlay

**A modern, offline-first Android music player with system media controls, smart playback scheduling, an equalizer, and a floating YouTube video experience.**

![Kotlin](https://img.shields.io/badge/Kotlin-Android-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?logo=jetpackcompose&logoColor=white)
![Media3](https://img.shields.io/badge/Playback-AndroidX%20Media3-4A5568)
![Hilt](https://img.shields.io/badge/DI-Hilt-34A853)
![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Build](https://img.shields.io/badge/Build-not%20verified-orange)

</div>

> **Development status:** The source for all five phases and the later PiP/state-management updates has been written, but the project **has not yet been compiled, run, or device-tested** in the authoring environment. Features below describe implemented source code unless marked as planned. Android Studio validation is required before release.

---

## Screenshots

<!-- NOTE: these are illustrative UI renders. Replace them with real device screenshots (same file names) before publishing. -->

| Home | Library | Now Playing | Queue |
|:---:|:---:|:---:|:---:|
| <img width="200"  alt="home" src="https://github.com/user-attachments/assets/f0a288a9-6816-4097-8075-11673c780020" /> | <img width="200" alt="library" src="https://github.com/user-attachments/assets/a365481e-ce1d-4c2a-a4b5-a20670055c96" /> | <img width="200"  alt="player" src="https://github.com/user-attachments/assets/4933a6a2-7819-4d81-aecc-4e66983fda5a" /> | <img width="200" alt="queue" src="https://github.com/user-attachments/assets/1e543359-2762-456c-831d-9eef64ccec30" /> |




## Table of contents

- [Overview](#overview)
- [Features](#features)
- [Architecture](#architecture)
- [Getting started](#getting-started)
- [Permissions and platform requirements](#permissions-and-platform-requirements)
- [Testing](#testing)
- [Roadmap](#roadmap)
- [Known limitations](#known-limitations)
- [Contributing](#contributing)

## Overview

RxPlay brings local music, playlists, playback history, and time-based audio schedules into one responsive Android app built with **Kotlin**, **Jetpack Compose**, **Material 3**, and **AndroidX Media3**. The interface uses a warm grey/white palette with charcoal-to-amber gradients, an animated mini player, and a dedicated now-playing screen.

For online media, RxPlay separates **authorized direct audio streams** (played through Media3) from **YouTube videos** (played through the official embedded player). This distinction is essential for accurate playback state and for compliance with provider restrictions.

### Tech stack

| Area | Technology |
| --- | --- |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Architecture | MVVM, repositories, reactive state (`StateFlow`) |
| Audio playback | AndroidX Media3 / ExoPlayer / `MediaSessionService` |
| Dependency injection | Hilt |
| Local persistence | Room, DataStore |
| Library indexing | Android MediaStore |
| Scheduling | AlarmManager + BroadcastReceiver |
| Audio effects | Platform `Equalizer`, `BassBoost`, `Virtualizer` |
| Online video | YouTube IFrame Player embedded in WebView |
| Minimum Android version | Android 8.0 (API 26) |
| Compile / target SDK | 36 / 36 |
| Gradle | 8.11.1 |
| Recommended Gradle JDK | 17 |

## Features

### 🎵 Local library and playback

- Discover local audio through MediaStore with off-main-thread queries and safe cursor handling.
- Browse songs, albums, artists, genres, folders, playlists, and favorites.
- Search, sort, filter, and manually refresh the music library.
- Animated mini player and a full-screen player with seek, repeat, shuffle, and speed controls.
- Swipe down to minimize the full player; **Back** closes the player and returns to Home.
- Playback queue: play, move, remove, or clear items.
- Favorites and playback history, including recently played and most played tracks.
- Sleep timer with fade-out.
- Custom seek bar with drag/tap interaction, time bubble, haptics, and accessibility range semantics.
- Adaptive full-player layout for short phones, landscape, and tablets.

### 🎧 Background playback and media controls

A **single `ExoPlayer` instance** lives in `RxPlaybackService` (`MediaSessionService`) rather than inside a screen.

- Continue supported local or authorized-stream playback while navigating away or locking the screen.
- Expose system media controls through MediaSession for the notification, lock screen, and supported Bluetooth/headset controls.
- Handle audio focus, becoming-noisy events, and playback wake locks.
- Publish shared playback state through `PlayerController` and `StateFlow`.
- Queue controller commands until the session connection is ready.

> Android and OEM battery-management rules can still affect long-running background playback.

### ⏰ Smart playback scheduler

Create time-based playback schedules for local audio:

- One-time, daily, weekdays, or custom-day recurrence.
- Per-schedule enable/disable controls.
- Optional auto-stop, initial volume/fade-in, and repeat-track settings.
- Room persistence for schedules and execution history.
- Exact alarms when eligible and permitted; an explicitly labeled approximate fallback otherwise.
- Future-alarm restoration after reboot, app update, time/time-zone changes, and relevant permission changes.
- Idempotent trigger handling, missed-execution reporting, and missing-file status.

**Scheduling caveats:** The manifest declares `SCHEDULE_EXACT_ALARM`, not `USE_EXACT_ALARM`. Exact-alarm access and Google Play policy eligibility must be reviewed before publishing. Android background-start rules and OEM restrictions may prevent playback even when an alarm triggers. The boot receiver re-registers future schedules; it does not automatically start audio. Playlist/shuffle scheduling remains planned.

### ⚙️ Settings, equalizer, and diagnostics

- **Settings tab:** theme (System / Light / Dark, applied app-wide including system-bar icons), resume last queue, default sleep timer and fade-out, library refresh, music-access and notification status, Quick Settings tile guidance with an **Add tile** action, schedule diagnostics, equalizer, and About.
- **Resume last queue:** local tracks only. The queue is restored *paused* at the saved position after the library loads; files deleted since are dropped, and streams are never restored. Stored in DataStore (`QueueSnapshot`).
- **Equalizer:** platform `Equalizer` / `BassBoost` / `Virtualizer` attached by `RxPlaybackService` to the ExoPlayer audio session and re-attached when the session id changes. Includes device presets, per-band sliders, bass boost, and surround. Settings persist. Unsupported devices or outputs show an explanatory "unavailable" state instead of failing.
- **Schedule diagnostics:** exact-alarm access, registered-vs-active alarms (with **Re-register now**), music access, notifications, battery optimization, an OEM background-limit hint, and recent missed/failed schedules. The rules live in `ScheduleDiagnostics` (pure and unit-tested), and the screen refreshes when you return from system settings.

### ▶️ YouTube links and floating video (PiP)

Paste or share a supported YouTube link from `youtube.com` or `youtu.be` (watch, Shorts, embed, live, and supported playlist URL forms).

**Current intended flow:**

1. Paste a valid YouTube URL in **Online** and tap **Play**.
2. RxPlay saves it to the recent URL history, then clears the input.
3. A dedicated `YouTubeVideoActivity` opens and requests Picture-in-Picture (PiP) once the embedded player is ready, where the device and player permit it.
4. If PiP cannot start, the visible dedicated player remains available.
5. Replay saved URLs from **Recently Played URLs**.

Additional behavior:

- The embedded player uses the official YouTube IFrame playback mechanism in a WebView.
- Local Media3 playback relinquishes its old queue/session controls before a YouTube video starts, preventing stale Play commands from restarting the previously played local song.
- YouTube and local audio do **not** share a fake playback state: the video Activity manages its own iframe state.
- Starting a new local or scheduled track closes an active YouTube video player.
- Playback or embedding errors offer an **Open in YouTube** handoff.

> **Important: PiP is not screen-off background YouTube audio.** Embedded video must remain visible while playing. RxPlay intentionally pauses YouTube video on screen-off and does not extract YouTube audio, run a hidden video player, or promise lock-screen YouTube listening. Embedding, autoplay, and PiP support depend on YouTube and the Android device. Use the official YouTube app for eligible background listening.

### 🌐 Direct online audio

- Authorized direct HTTPS audio URLs use the Media3 playback service.
- Compatible stream types may include MP3, AAC, or HLS, subject to format/decoder and server support.
- Recent online URLs are persisted for convenient replay.
- Unlike YouTube embeds, eligible direct audio streams can use the existing background media controls.

### 🎨 Interface and permissions

- Warm grey/white gradient theme with light and dark appearances.
- Artwork-driven visuals, blurred backgrounds, animated controls, and polished mini-player states.
- Permission flow with explanation, runtime request, Settings recovery, and re-check on resume.
- Lifecycle-aware state updates through `StateFlow`.

## Architecture

```text
UI (Jetpack Compose)
    ├── Home / Library / Player / Schedule / Online / Settings
    └── ViewModels + reactive state
             │
             ├── PlayerController ── MediaController
             │                         │
             │                  RxPlaybackService
             │                  (MediaSession + ExoPlayer + Equalizer)
             │
             ├── MediaStore repositories ── Local audio
             ├── Room repositories ──────── Favorites / history / schedules / playlists
             ├── DataStore ──────────────── Settings / queue snapshot
             └── ScheduleManager ───────── AlarmManager
                                          │
                                    ScheduleReceiver
                                          │
                                    ScheduleExecutor

Online YouTube URL ── YouTubeVideoActivity
                         └── WebView + official IFrame + Android PiP
```

The **Media3 service is the authority for local and direct-stream audio state**. The YouTube embed has a separate lifecycle and cannot be controlled by pretending the old local queue is the active media item.

## Getting started

### Prerequisites

- Android Studio **Narwhal or newer**, with Android SDK Platform 36 installed.
- **JDK 17** selected as the **Gradle JDK** (JDK 21 is another compatible option for Gradle 8.11.1).
- Android SDK build tools and project dependencies available to Gradle.
- An Android device or emulator running API 26 or higher. Use a physical device for meaningful background, PiP, and alarm testing.

### Open and configure

1. Open the project folder in Android Studio.
2. Go to **Settings → Build, Execution, Deployment → Build Tools → Gradle**.
3. Set **Gradle JDK** to **JDK 17**, for example an installed Eclipse Temurin 17.
4. Keep the Gradle distribution at **8.11.1** and sync the project.
5. Install the required Android SDK components if prompted.
6. Build, install, and grant only the permissions needed for the features you use.

**Gradle/JDK note:** Gradle 8.11.1 **cannot run on Java 25**. You can leave Java 25 installed on the computer; select JDK 17 or another compatible JDK specifically for Gradle. If the Gradle wrapper files are absent, generate them with a compatible locally installed Gradle distribution:

```bash
gradle wrapper --gradle-version 8.11.1
```

### Build

**Windows (PowerShell):**

```powershell
.\gradlew.bat :app:assembleDebug
```

**macOS / Linux:**

```bash
./gradlew :app:assembleDebug
```

A successful debug build writes an APK to `app/build/outputs/apk/debug/`. **No successful compile or test run has been verified for this source snapshot.**

## Permissions and platform requirements

| Capability | Notes |
| --- | --- |
| Local music access | Appropriate MediaStore audio permission for the Android version; explain and recover from denial |
| Foreground audio playback | Media playback foreground-service declarations and Android lifecycle requirements |
| Exact playback schedules | `SCHEDULE_EXACT_ALARM` special access, where available and eligible |
| Boot rescheduling | Boot-completed broadcast handling, without launching music from the boot receiver |
| YouTube / direct streams | Internet access; YouTube playback remains subject to iframe and provider restrictions |
| PiP | Device/OS support, visible video, and supported iframe behavior |

Do not use all-files access merely to index music, and do not bypass platform limits with hidden playback or unauthorized stream extraction.

## Testing

**Unit tests** (JVM): `EqMathTest`, `AppModelsTest`, `ScheduleDiagnosticsTest`, plus the existing suites.

```bash
./gradlew :app:testDebugUnitTest
```

**Instrumented tests** (device or emulator): `DatabaseInstrumentedTest` covers schedule persistence, edit, delete, and log pruning, as well as playlist order, reorder, and delete.

```bash
./gradlew :app:connectedDebugAndroidTest
```

**Still manual / device-only:** notification and Quick Settings commands, reboot restoration, process recreation, and OEM behavior.

### Device test checklist

- [ ] Grant, deny, and revoke library permission; verify empty, error, and recovery states.
- [ ] Browse songs, albums, artists, genres, and folders; refresh the library.
- [ ] Play a local track, lock the screen, and use notification and headset media controls.
- [ ] Test seek, shuffle, repeat, queue edits, favorites, speed, and the sleep timer.
- [ ] Verify Back from the full player returns to the mini player and Home.
- [ ] Create exact and approximate schedules; test missed, modified, canceled, and missing-file cases.
- [ ] Restart the device and verify future schedules are re-registered.
- [ ] Verify resume-last-queue restores paused at the saved position and drops deleted files.
- [ ] Test the equalizer on devices with and without effect support.
- [ ] Play a local song, then paste a valid YouTube URL and tap **Play**.
- [ ] Verify direct video-screen/PiP routing, URL input clearing, and a new recent-history entry.
- [ ] Verify the prior local song does **not** restart from a stale media notification or headset Play command.
- [ ] Reopen a saved URL and confirm only one YouTube player instance remains active.
- [ ] Test iframe autoplay rejection and videos with embedding disabled; verify the official-app handoff.
- [ ] Lock the screen during YouTube PiP and verify embedded playback pauses as intended.
- [ ] Play an authorized direct audio stream and verify background media controls.

## Roadmap

| Area | Source status |
| --- | --- |
| Foundation, Compose theme, Media3 playback core | Implemented in source; unverified |
| Local library, player screens, permissions | Implemented in source; unverified |
| Room favorites/history, queues, sleep timer | Implemented in source; unverified |
| Albums, artists, genres, folders, playlists | Implemented in source; unverified |
| Scheduler and reboot re-registration | Implemented in source; unverified |
| YouTube URL embed, share sheet, dedicated player, PiP | Implemented in source; unverified |
| Direct-to-PiP routing, input reset, recent history, stale-local-state fix | Implemented in source; unverified |
| Direct HTTPS audio playback | Described in later source updates; device verification required |
| Settings tab, theme, default sleep timer | Implemented in source; unverified |
| Resume last queue (local tracks only) | Implemented in source; unverified |
| Equalizer, bass boost, surround | Implemented in source; unverified |
| Schedule diagnostics | Implemented in source; unverified |
| Unit and instrumented tests | Added; not yet run |
| Quick Settings tile | Guidance and **Add tile** in Settings; tile behavior needs device verification |
| Drag-to-reorder queue | Planned (move up/down buttons exist today) |
| Scheduling a playlist or shuffled source | Planned |
| Document picker | Planned |
| Final polish | Planned / incomplete |

## Known limitations

- **No validated build yet:** This snapshot has not been compiled or tested in the original authoring environment. Fix any Gradle, SDK, or dependency issues found during the first local build.
- **OEM background limits:** Manufacturers may interrupt playback or suppress alarms.
- **Exact scheduling:** Permission, Google Play policy, foreground-service launch rules, and device power management determine reliability.
- **YouTube playback:** PiP availability is conditional; embedded YouTube video intentionally stops on screen-off, and third-party background YouTube audio is not supported.
- **Video embedding:** Private, blocked, or non-embeddable videos may fail with an iframe error (including error 153). Use the official YouTube handoff.
- **Media resumption:** Media3 system controls belong to local/authorized audio, not the embedded YouTube iframe.
- **Equalizer:** Availability depends on the device and audio output; unsupported setups show an "unavailable" state.

## Contributing

Keep the playback service as the single authority for local and authorized audio, avoid duplicate player instances, preserve the distinct YouTube lifecycle, and test state transitions across Activities, PiP, notification controls, and scheduled execution. New features should include meaningful error states and tests.

1. Fork the repository.
2. Create a feature branch: `git checkout -b feature/your-change`
3. Commit your changes and push the branch.
4. Open a pull request describing the change and how you tested it.

---

<div align="center">

**RxPlay** — *Your music, your schedule, your listening experience.*

</div>
