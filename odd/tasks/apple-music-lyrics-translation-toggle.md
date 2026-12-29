# Feature: Apple Music-style translation and pronunciation menu (`apple-music-lyrics-translation-toggle`)

## Objective
Add Apple Music's Translation and Pronunciation button and popover menu to the lyrics view so the user can independently toggle translation, pronunciation, and hiding the original lyrics.

## Problem
`TtmlLyricsView.kt` always renders the original line, then pronunciation (`transliterationSyllabus` / `transliteration`), then `translation` whenever the song provides them. Apple Music instead shows a translate icon button near the bottom-left of the lyrics screen that opens a small checkmark menu with "Show Translation", "Show Pronunciation", and "Hide Original". The app therefore needs a matching control, per-song availability awareness, and persisted toggles.

## Scope
- In:
  - `LyricsVisibility.kt` pure helper + unit tests (`resolveLyricsVisibility`).
  - `AppPrefs.kt` preferences for show translation / show pronunciation / hide original.
  - `TtmlLyricsView.kt`: translate icon button (bottom-start overlay) + Apple-style popover menu (dark translucent, rounded, checkmarks) + conditional rendering of original/pronunciation/translation.
  - String resources in `values/strings.xml`, `values-en/strings.xml`, `values-it/strings.xml`.
- Out: TTML parser changes, fetching translations, LRC fallback view, animation mechanics, push/PR.

## Apple Music reference
- Button: plain translate glyph (`Icons.Filled.Translate`) near the bottom-left of the lyrics screen, only when the song has translation or pronunciation data.
- Menu: rounded dark translucent popover anchored to the button, rows with leading checkmark when active, toggling:
  - Show Translation (enabled only with translation data)
  - Show Pronunciation (enabled only with pronunciation data)
  - Hide Original (enabled only when translation or pronunciation is currently active)
- Defaults preserve current behavior: translation shown, pronunciation shown, original shown.

## Constraints
- Performance: no new per-frame work; toggles only change which Composable blocks render inside `itemsIndexed`.
- No per-frame recomposition changes to the word animation; `WordByWordLine`/`LyricLine` logic untouched.
- Fallback: if hiding original would leave no visible lyrics line, original remains visible (`resolveLyricsVisibility`).
- Prefs read once with `remember`; each toggle writes to `AppPrefs`.
- TDD: `LyricsVisibility` pure logic gets RED→GREEN unit tests. Compose UI has no deterministic test infra in this repo (stated exception, verified by compile + existing suite).

## Tasks
- [x] T1 (delegated): `LyricsVisibility.kt` pure helper + `LyricsVisibilityTest.kt` (RED→GREEN).
- [x] T2 (delegated): `AppPrefs.kt` getters/setters for the three toggles.
- [x] T3 (delegated): `TtmlLyricsView.kt` translate button + popover menu + conditional rendering; string resources in es/en/it.
- [ ] T4: verification (`./gradlew testDebugUnitTest`, `./gradlew :app:compileDebugKotlin`), parent spot check, work-unit commit, native assess.
- [x] T5 (delegated): user adjustment — remove "Hide Original" option (and its state/pref/helper fields/tests/string) since original is always shown; restyle button as accent-filled rounded square (`MaterialTheme.colorScheme.primary` background, `onPrimary` icon, 44dp, 12dp radius).

## Acceptance criteria
- Translate icon button appears at bottom-left of the TTML lyrics view only when the song has translation or pronunciation.
- Tapping it opens an Apple-style dark rounded checkmark menu with Show Translation, Show Pronunciation, Hide Original.
- Each toggle updates the view immediately and persists across app restarts.
- Hiding original while translation/pronunciation is active hides the original line; turning both off restores the original line.
- Unit tests pass; debug Kotlin compiles.

## Route declaration
- T1–T3: delegated direct (writer trigger: 2+ non-trivial files: `LyricsVisibility.kt`, `AppPrefs.kt`, `TtmlLyricsView.kt`, strings, tests).
- Forecast authored changed lines: ~200–300 (under ~400 → delivery strategy `ask-on-risk`; branch already `feat/apple-music-lyrics-animation`).

## Progress
- 2026-12-29: feature doc created; task requested by user ("un boton para ver la traduccion, la pronunciacion o ambas como en apple music" — design same as Apple).
- 2026-12-29: T1–T3 implemented. `LyricsVisibility` helper + unit tests added (TDD RED→GREEN), `AppPrefs` toggles persisted, `TtmlLyricsView` translate button and Apple-style checkmark popover added with conditional rendering, strings added in es/en/it. Full unit suite and debug Kotlin compile both pass.
- 2026-12-29: T5 implemented (user adjustment). Removed "Hide Original" completely: `LyricsVisibility` now exposes only `showTranslation`/`showPronunciation` with a 4-arg `resolveLyricsVisibility`; `AppPrefs.isLyricsOriginalHidden`/`setLyricsOriginalHidden` removed; `lyrics_hide_original` removed from es/en/it strings; `TtmlLyricsView` no longer tracks `hideOriginal`, always renders the original line, and the menu keeps only Translation/Pronunciation with checkmarks and stays open. Translate button restyled as 44dp `RoundedCornerShape(12.dp)` filled with `MaterialTheme.colorScheme.primary` and `onPrimary` icon (22dp), overlay still anchored `Alignment.BottomStart`; `DropdownMenu` unchanged. Tests updated to the 4-arg signature and hide-original/fallback cases dropped (9 cases).

## TDD evidence
- T5 RED: `./gradlew testDebugUnitTest --tests "com.cvc953.localplayer.util.LyricsVisibilityTest"` failed in `:app:compileDebugUnitTestKotlin` with `No value passed for parameter 'showOriginal'` (tests updated to the 4-arg signature before helper).
- T5 GREEN: after updating `LyricsVisibility.kt` (and `TtmlLyricsView` caller), same focused command → `BUILD SUCCESSFUL in 22s` (9 `LyricsVisibilityTest` cases pass).
- T5 button/menu restyle exception: Compose UI has no deterministic test infrastructure in this repo; verified by `:app:compileDebugKotlin` and the existing unit suite.
- T1 RED: `./gradlew testDebugUnitTest --tests "com.cvc953.localplayer.util.LyricsVisibilityTest"` failed in `:app:compileDebugUnitTestKotlin` with `Unresolved reference 'LyricsVisibility'` and `Unresolved reference 'resolveLyricsVisibility'` (helper not yet created).
- T1 GREEN: same focused command after adding `LyricsVisibility.kt` → `BUILD SUCCESSFUL in 4s`.
- T3 exception: Compose UI has no deterministic test infrastructure in this repo; verified by `:app:compileDebugKotlin` and the existing unit suite (stated exception per Constraints).

## Verification evidence
- `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL in 9s (all unit tests pass, including 10 new `LyricsVisibilityTest` cases).
- `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL in 676ms (`:app:compileDebugKotlin UP-TO-DATE`).

## Verification evidence (T5)
- `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL in 4s (all unit tests pass; includes updated 9-case `LyricsVisibilityTest`).
- `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL in 583ms (`:app:compileDebugKotlin UP-TO-DATE`).
- Read-back: no occurrences of `hide_original`, `hideOriginal`, `LyricsOriginalHidden`, or `showOriginal` remain under `app/src/`; original lyrics block renders unconditionally; menu has only Show Translation/Show Pronunciation with checkmarks and no dismiss.

## Verification evidence (parent)
- `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL (up-to-date, consistent with writer run).
- `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL.
- Diff read-back: no changes to `WordByWordLine`, `LyricLine`, animation helpers, or `.gitignore`/`.settings`; `resolveLyricsVisibility` fallback covered; menu stays open on toggles; strings added in es/en/it.

- 2026-12-29: T5 work-unit commit `d334559` `feat(lyrics): restyle translation button and drop hide-original option` (8 files, +76/−117) on `feat/apple-music-lyrics-animation`.
- 2026-12-29: native assess `--base-ref 447616c --committed-only` → risk `medium`, `changed_lines=193`, `review_due=false`, `review_due_reason=under_budget`; no review ceremony at this commit (remains pending in slice if it grows).
- 2026-12-29: user adjustment — moved translate button up and right: overlay padding `start = 16.dp, bottom = 40.dp`.

## Next step
- Work-unit commit `9dfbc54` `feat(lyrics): add Apple-style translation and pronunciation menu` (8 files, +479/−82) on `feat/apple-music-lyrics-animation`.
- Native assess `--base-ref b93d233 --committed-only` → risk `medium`, `changed_lines=561`, `review_due=true`, `review_due_reason=slice_budget_reached`; preflight STATUS returned consent/v3 envelope; user chose "Omitir esta vez" (declined, candidate-scoped). Declined invocation validated (`action: declined`, `consent: declined_this_candidate`, target match); STATUS re-entered; RDD off path assess → `medium` → writer self-verification + parent spot check sufficient.
- User installs build `d334559` and confirms the accent rounded-square button and two-option menu on device; decide push/PR.
