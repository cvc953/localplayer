# Album track order

## Objective

Album song lists must follow the track/disc metadata of each song: track 1 first, then 2,
3, ... per disc, and files without track metadata last instead of jumping ahead of track 1.

## Problem

User report: `localplayer` shows songs in an album out of track order; a song tagged track 1
can appear third in the album.

Exploration found that every album surface does sort with
`compareBy<Song>({ it.discNumber }, { it.trackNumber })` (for example
`AlbumDetailScreen.kt:98`, `AlbumHeader.kt:92`, `AlbumsScreen.kt:364`, `PlaybackViewModel.kt:421`),
yet the order is still wrong. The defect is in the sort keys, not in the comparator call sites:

1. `LibraryDataSource.kt:395` reads `MediaStore.Audio.Media.CD_TRACK_NUMBER` with
   `Cursor.getInt`. That column (`MediaColumns.CD_TRACK_NUMBER`, value `"cd_track_number"`) is
   `Cursor.FIELD_TYPE_STRING` and holds the raw retriever value, typically `"8/12"`. Android's
   `CursorWindow.nativeGetLong` converts text with `strtoll(value, NULL, 0)` (base 0). Base-0
   parsing treats a leading zero as octal: `"08/12"` and `"09/12"` parse to `0`, `"10/12"`
   parses to `8`, `"11/12"` to `9`, etc. Zero-padded tracks therefore collapse to `0` (which
   sorts before track 1) or land on the wrong number.
2. `LibraryDataSource.kt:396` reads `DISC_NUMBER` (also `FIELD_TYPE_STRING`, e.g. `"1/2"`)
   with the same `getInt` path, and the untouched `MediaStore.Audio.AudioColumns.TRACK`
   column is never read. AOSP `ModernMediaScanner.parseOptionalTrack` already encodes the
   canonical integer as `disc * 1000 + track` and parses the numerator with
   `Integer.parseInt` (base 10), so `"10/12"` is stored as `10`, not `8`.
3. Both sort fields treat `0` ("unknown") as the smallest value. Any file missing its track
   tag (`trackNumber == 0`) or its disc tag (`discNumber == 0` while the rest carry disc 1)
   is moved ahead of track 1, which is exactly the reported "track 1 appears third".

The library is cached as JSON (`LibrarySync.SongsCacheCodec`, `SCHEMA = 2`), so songs already
scanned keep the mis-parsed numbers until the cache is invalidated.

## Why

Track order is the only meaningful order of an album; showing it wrong makes the album view
look arbitrary. The fix belongs in the metadata reading (canonical integer column + base-10
text fallback) and in the comparison semantics (unknown sorts last, unknown disc means disc 1),
not in a per-screen workaround.

## Scope

- Read `MediaStore.Audio.AudioColumns.TRACK` as the primary source, fall back to parsing the
  text numerator of `cd_track_number` / `disc_number` in base 10.
- Centralize album ordering in one comparator and use it in every screen/queue that orders
  album songs.
- Bump the cache schema so previously cached wrong values are re-read from MediaStore.
- Unit tests over the JVM with a fake cursor and over the comparator.
- Out of scope: editing track tags, playlist ordering, the raw songs list sort mode.

## Constraints

- No behavior change to unrelated sorts (title/artist/date, album lists, playlists).
- `Song` keeps `trackNumber: Int` and `discNumber: Int`; no DB exists.
- Existing test suite must stay green: `./gradlew testDebugUnitTest`.
- Working tree has unrelated local edits (`.gitignore`, `.settings/*`); never stage them.

## Acceptance criteria

- A cursor row with `cd_track_number = "08/12"` yields `trackNumber = 8`; `"10/12"` -> `10`;
  `"1/12"` -> `1`; `null`/empty -> `0`.
- A row with canonical `track = 1003` yields `discNumber = 1`, `trackNumber = 3`; `track = 7`
  yields `trackNumber = 7` and disc from `disc_number` (default `0`).
- Song with `trackNumber = 0` sorts after every numbered track on the same disc; a song with
  `discNumber = 0` sorts with disc 1, not before it.
- Album lists in album detail, album header, albums/artists/genre screens and playback queue
  all use the shared comparator.
- Cache schema bumped; old cache is discarded and rebuilt from MediaStore.

## Tasks

- [x] T1 Tests (RED): add `app/src/test/java/com/cvc953/localplayer/model/AlbumTrackOrderTest.kt`
      covering the text numerator parser, canonical `track` decoding, and comparator semantics
      (unknown track last, disc 0 as disc 1); extend `MediaStoreCursorTest` rows to carry
      realistic string `cd_track_number`/`disc_number` values and a canonical `track` column.
      Observe RED before implementing.
- [x] T2 Fix (`model/LibraryDataSource.kt`, `model/LibrarySync.kt`): project
      `MediaStore.Audio.AudioColumns.TRACK`; shared internal reader that prefers the encoded
      integer (`>= 1000` -> disc = value / 1000, track = value % 1000) and falls back to a
      base-10 numerator parse of the text columns; bump `SongsCacheCodec.SCHEMA` to 3. GREEN.
- [x] T3 Comparator (`model/SongOrder.kt` + all call sites): single album-order comparator
      (unknown track -> `Int.MAX_VALUE`, unknown disc -> 1) and an album-prefixed variant;
      replace inline `compareBy(discNumber, trackNumber)` usages in
      `AlbumDetailScreen.kt`, `AlbumHeader.kt`, `AlbumsScreen.kt`, `ArtistsScreen.kt`,
      `ArtistDetailScreen.kt`, `ArtistSongsScreen.kt`, `GenreDetailScreen.kt`,
      `PlaybackViewModel.kt`.
- [x] T4 Verification: full `./gradlew testDebugUnitTest`, diff review, update this document
      and the Engram mirror, close work-unit commits.

## Authorized scope

- Source: `app/src/main/java/com/cvc953/localplayer/model/LibraryDataSource.kt`,
  `model/LibrarySync.kt`, new `model/SongOrder.kt`, `ui/screens/AlbumDetailScreen.kt`,
  `ui/headers/AlbumHeader.kt`, `ui/screens/AlbumsScreen.kt`, `ui/screens/ArtistsScreen.kt`,
  `ui/screens/ArtistDetailScreen.kt`, `ui/screens/ArtistSongsScreen.kt`,
  `ui/screens/GenreDetailScreen.kt`, `viewmodel/PlaybackViewModel.kt`.
- Tests: `app/src/test/java/com/cvc953/localplayer/model/AlbumTrackOrderTest.kt` (new),
  `MediaStoreCursorTest.kt`.
- Docs: this task file only.

## Checks

- `./gradlew testDebugUnitTest`
- Diff review of the metadata reader and every comparator call site.

## Delivery

Forecast: ~300 authored changed lines across 10 source files and 2 test files, under the
~400-line heuristic. One branch `fix/album-track-order`, one pull request. Route: delegated
writer (writer trigger: 2+ non-trivial files).

## Progress

Started 2026-12-23 on `fix/album-track-order` from `chore/release-1.1.7` (`d048210`).

Evidence:

- Comparator call sites already existed everywhere; defect is in the parsed values and the
  `0`-sorts-first semantics.
- `CursorWindow.nativeGetLong` (AOSP `android_database_CursorWindow.cpp`): text fields are
  read with `strtoll(value, NULL, 0)`.
- `ModernMediaScanner` (AOSP MediaProvider): `cd_track_number` stores the raw retriever
  string; `AudioColumns.TRACK` stores `disc * 1000 + track` parsed in base 10.

Implementation evidence (delegated writer, TDD):

- RED: `./gradlew testDebugUnitTest --tests "com.cvc953.localplayer.model.AlbumTrackOrderTest"`
  failed 7 of 10: `expected:<8> but was:<0>` (zero-padded text numerator), `expected:<1> but
  was:<0>` (canonical `track`), `expected:<[1, 2, 3, 5]> but was:<[2, 5, 1, 3]>` (disc 0
  interleaving), `expected:<[1, 2, 3, 0]> but was:<[0, 1, 2, 3]>` (unknown track last).
- GREEN: `AlbumTrackOrderTest` 10/10 passing.
- Full suite: `./gradlew testDebugUnitTest --rerun-tasks` -> 91 tests, 0 failures.
- Parent spot check: `./gradlew testDebugUnitTest --tests "com.cvc953.localplayer.model.AlbumTrackOrderTest"`
  re-run green on the committed tree.
- Work-unit commits: `d5c7929` (`fix(library): read canonical track metadata and invalidate
  song cache`), `87e1bb6` (`refactor(ui): centralize album track ordering comparator`).
- Engram mirror: pending — Engram cannot resolve the `localplayer` project from the session
  cwd (`ambiguous_project`, only `grub-silent` and `sddm-astronaut-theme` registered).
  Local document is the source of truth until the project is registered.

Independent verification: ACCEPT. Verifier inspected `git diff d048210..HEAD`, confirmed
the base-10 numerator parse, the `TRACK` encoding split, unknown-last/unknown-disc-as-1
comparator semantics, no remaining inline disc/track comparators in `app/src/main`, and that
`SCHEMA = 3` genuinely forces a MediaStore rescan via `SongRepository.readCache`. Reran
`AlbumTrackOrderTest` with `--rerun-tasks`: 10 tests, 0 failures. Nits only: comparator KDoc
does not mention relying on `sortedWith` stability; `AlbumController.getSongsForAlbum` and
`SongRepository.getSongsForGenre` still return unsorted lists (all display consumers sort).

Native review: consent envelope `gentle-ai.review-integration.consent/v3` was relayed for
target `sha256:67b39685...` (medium risk, 14 files, 626 lines); the user chose "Skip this
time" and the exact declined invocation returned `action: declined`,
`consent: declined_this_candidate`. Follow-up verification followed the RDD-off path.

Not proven on device: which tag shape the reporter's files have (zero-padded `TRCK`, mixed
`TPOS`, or missing track numbers). The fix covers all three shapes.
