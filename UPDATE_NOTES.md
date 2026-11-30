# Update 4 — Smooth transitions + redesigned Schedule screen

Copy `app/` over your project (base: your project with update-3 applied). 9 files:

New:      core/designsystem/Motion.kt, feature/scheduler/ScheduleFormat.kt, test/ScheduleFormatTest.kt
Changed:  app/RxPlayApp.kt, feature/home/HomeScreen.kt,
          feature/library/{LibraryScreen, BrowsePane, TrackRow}.kt
Replaced: feature/scheduler/ScheduleScreen.kt   (full redesign — see assumptions)

## Motion system (core/designsystem/Motion.kt)
- `RxMotion` durations + emphasized easings; every transition uses them.
- `rxTabTransition`  bottom-tab switch (shared-axis X, direction follows tab order)
- `rxDrillTransition` list ⇄ detail (Albums/Artists/Genres/Folders)
- `rxFadeThrough`    Library section chips
- `rxSwapTransition` search bar ⇄ multi-select bar
- `Modifier.rxStaggerIn(i)` cascading entrance (Home blocks, Schedule header/hero)
- `Modifier.rxPressable(shape, onClick)` spring press-scale + clipped ripple (cards/buttons)
- `RxSkeletonList` shimmer placeholder (Library loading)
- All of it is skipped when system animations are off (`rememberRxReduceMotion`).

## Where it shows up
Tabs slide/fade by direction · nav icons pop on selection · mini player expands, full player slides with emphasized easing ·
Home blocks cascade in, cards press-scale · Library sections cross-fade, rows animate on filter/sort (`animateItem`),
selection highlight + check animate · album grid/list items animate · drilling into an album slides in/out.

## Schedule screen (redesign)
Large header with live summary · "Next up" gradient hero with countdown ("in 5 h 12 min", refreshes every 30 s) ·
cards with big time (12/24-hour aware), weekly M-T-W-T-F-S-S strip, option pills, last-run status dot ·
Upcoming / Later / Paused sections · swipe left to delete with Undo · animated dimming for paused ·
collapsing "New schedule" FAB · exact-alarm banner · friendly empty state.

Assumptions (I could not see your current schedule files): `ScheduleViewModel` exposes
`items, exactAllowed, refreshPermission(), exactSettingsIntent(), save(), setEnabled(), delete()`;
`ScheduleItem(entity, next, lastLog)`; `ScheduleEditorSheet(initial, onDismiss, onSave)`;
`ScheduleEntity` has playlistId/shufflePlaylist. If any differ, the compiler will point at the exact line.

## Not included
Settings redesign — your Settings screen/SettingsStore weren't in the files I received. Send
`feature/settings/*`, `core/util/SettingsStore.kt` and `core/designsystem/*` and I'll redesign it against the real code.
