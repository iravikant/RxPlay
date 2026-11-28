# RxPlay — Phase 1 (Foundation + Playback Core)

Offline-first Android music player: Kotlin, Jetpack Compose, Material 3, Media3, Hilt.

## Status
**Phase 1 is written but NOT yet compiled or tested** (no Android SDK/network in the authoring environment).
Open in Android Studio (Narwhal or newer, JDK 17), let Gradle sync, fix any version-pin issues, then run.

## Implemented
- Gradle + version catalog (compileSdk/targetSdk 36, minSdk 26)
- Grey/white/warm-gradient design system, light + dark
- `RxPlaybackService` (MediaSessionService, foreground type `mediaPlayback`) — the single ExoPlayer
  - audio focus, becoming-noisy pause, wake lock, survives swipe-from-Recents while playing
  - system notification / lock screen / Bluetooth controls come from the MediaSession
- `PlayerController` — one shared MediaController, StateFlow state, queued commands before connect
- MediaStore library (off-main-thread, cursor closed), search, sort, refresh
- Permission gate (explain → request → Settings shortcut, revocation re-check on resume)
- Home, Library, animated mini player, full-screen player (seek, shuffle, repeat, speed)

## Phase 2 additions
Room (favorites, play history), library filters (Favorites, Recently played, Most played), queue sheet (play, move, remove, clear), sleep timer with fade-out.

## Phase 3 additions — Scheduler
- Schedules in Room (migration 1→2) with execution history; one-time, daily, weekdays, custom days
- `AlarmManager.setExactAndAllowWhileIdle` when "Alarms & reminders" is granted, otherwise an approximate
  fallback that the UI labels honestly; banner + Settings shortcut; re-checked on resume
- `ScheduleReceiver` (not exported) → `ScheduleExecutor` → the same single `PlayerController`/service
- Idempotent execution (`lastTriggerMs`), next occurrence armed before playback, >10 min late = reported MISSED
- `ScheduleBootReceiver` re-registers alarms after boot, app update, time/time-zone change, permission change;
  it never starts playback. Alarms are also re-registered on every app process start
- Optional auto-stop (second alarm), fade-in with start volume (player gain), repeat track, per-schedule enable switch
- Missing file → FILE_MISSING status shown on the card

### Scheduler limits (read this)
- Manifest declares `SCHEDULE_EXACT_ALARM` (user-granted), **not** `USE_EXACT_ALARM`. Google Play requires a
  declaration for exact-alarm use; confirm your app category qualifies before publishing.
- Starting a `mediaPlayback` foreground service from the background relies on the exact-alarm exemption;
  without exact access, playback may be refused by Android 12+ and will be logged as such only if it errors.
- OEM battery optimizers can suppress alarms; users may need to exempt RxPlay.
- Scheduling a playlist/shuffle source is deferred until playlists exist.

2. ✅ Playlists, albums/artists/genres/folders. Still open: queue persistence across process death, drag-to-reorder
3. ✅ Scheduler
4. Quick Settings TileService, document picker, direct HTTPS streams
5. YouTube embedded player (official IFrame only; no stream extraction, no background audio)
6. Settings, equalizer, instrumented tests, polish

## Known platform limits
- OEM battery managers may kill background playback.
- YouTube background playback is not offered in-app (policy); we hand off to the official app.
- Exact alarms need user/policy eligibility (Phase 3).

## Build / test
`./gradlew :app:assembleDebug` · `./gradlew :app:testDebugUnitTest`
(Generate the wrapper with `gradle wrapper --gradle-version 8.11.1` or let Android Studio do it.)


## Phase 4 additions — YouTube + player polish (not compiled yet)
- **YouTube**: links (youtu.be, watch, Shorts, embed, live, playlist; start time `t=`) open in the *official* IFrame player
  inside a WebView (`YouTubePlayer`, `YouTubeEmbedHtml`). Video is always visible; nothing is extracted, hidden or played
  in the background. The WebView pauses on `ON_STOP`, navigation away from YouTube hosts is blocked, local audio is paused
  when a video starts and the video closes if local audio starts. Failures (private, embedding disabled, error 153) show a
  clear message and an **Open in YouTube** button. History reuses the stream history table.
- **Share sheet**: sharing a link to RxPlay opens the Online tab and plays it (`SharedLinkBus`).
- **Seek bar**: custom `RxSeekBar` with pure, unit-tested state logic (`SeekMath`): drag tracks the finger, release holds the
  thumb until the player catches up (no snap-back), tap-to-seek, time bubble, haptics, TalkBack range semantics.
- **Player screen**: blurred-artwork backdrop, artwork that eases with play/pause, left-aligned title block, and a top-right
  glass chip cluster: speed (popup menu) · favorite · sleep timer (shows remaining time) · queue.
- **Mini player**: warm gradient + blurred artwork + scrim, white content, amber progress.

### YouTube notes
- The embed uses `https://<applicationId>` as its origin/Referer. If a particular video reports error 153, that is
  YouTube rejecting the embedder identity or the owner disabling embedding; the app falls back to "Open in YouTube".
- Background YouTube listening is intentionally unsupported (policy). Use the official YouTube app.
