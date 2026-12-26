# Feature: Apple Music-style lyric fill animation (`apple-music-lyrics-animation`)

## Objective
Make the word-by-word lyric highlight feel like Apple Music: soft feathered fill edge, subtle glow on sung text, per-syllable pop, and depth on inactive lines — without losing frame-time performance.

## Problem
Current rendering (`WordByWordLyrics.kt:129-139`) fills each syllable with a hard `clipRect` edge, and the only emphasis is a line-level `scale 1.05` plus alpha-by-distance in `TtmlLyricsView.kt:184-197`. Apple Music instead has:
1. A soft, feathered leading edge on the fill (no hard vertical cut).
2. A soft bloom/glow around the filled text.
3. A quick per-word pop (scale up then settle) when a syllable starts.
4. Inactive lines slightly smaller/dimmer for depth.

## Scope
- In: `LyricTiming.kt` pure helpers + tests; `WordByWordLyrics.kt` fill mask, glow, per-syllable pop; `TtmlLyricsView.kt` distance-based scale for inactive lines.
- Out: TTML parser/timing changes, cache schema, full-screen blur/edge-fade mask, push/PR.

## Constraints (performance guardrails)
- No `RenderEffect`/`BlurEffect`, no full-screen offscreen layer, no per-frame recomposition.
- All per-frame reads of `positionState` stay inside `graphicsLayer` / `drawWithContent` lambdas.
- Offscreen compositing (`CompositingStrategy.Offscreen`) only for the syllable currently filling (`0 < progress < 1`); fully sung syllables draw normally, unsung draw nothing.
- Glow via `TextStyle(shadow = Shadow(...))` (Skia text shadow), not a blur layer.
- Per-syllable pop is a stateless time curve (`syllablePopScale`), applied via `graphicsLayer` scale.
- TDD: pure helpers get RED→GREEN unit tests; Compose rendering has no deterministic test infra in this repo (stated exception, verified by compile + existing suite).

## Tasks
- [x] T1 (delegated): pure helpers in `LyricTiming.kt` — `syllablePopScale(...)` and `fillMaskStops(progress, feather)` — with RED→GREEN tests in `LyricTimingTest.kt`.
- [x] T2 (delegated): `WordByWordLyrics.kt` — feathered fill mask (offscreen only while filling), text-shadow glow on active text, per-syllable pop scale in `SyllableLyric` and `BackgroundSyllableLyric`.
- [x] T3 (delegated): `TtmlLyricsView.kt` — distance-based scale for inactive lines (cheap depth), alignment-aware pivot.
- [x] T4: verification — `./gradlew testDebugUnitTest` + `./gradlew :app:compileDebugKotlin`; parent spot check; work-unit commit; native assess.

## Acceptance criteria
- Fill edge is a soft gradient ramp (~12dp feather) instead of a hard clip.
- Sung text has a subtle glow; active syllable pops ~8% over ~180ms and settles.
- Inactive lines scale down slightly by distance; active line unchanged.
- No per-frame recomposition; offscreen layer only for the currently filling syllable.
- Unit tests for new helpers pass; existing suite green; debug Kotlin compiles.

## Route declaration
- T1–T3: delegated direct (writer trigger: 4 non-trivial files: `LyricTiming.kt`, `LyricTimingTest.kt`, `WordByWordLyrics.kt`, `TtmlLyricsView.kt`).
- Forecast authored changed lines: ~180–260 (under ~400 → delivery strategy `ask-on-risk`, no chain needed).

## Progress
- 2026-12-26: feature doc created; branch `feat/apple-music-lyrics-animation` from `a029193`.
- 2026-12-26: T1–T3 delegated to one bounded writer (`gentle-ai-worker`) and completed: `syllablePopScale` + `fillMaskStops` helpers with 11 new tests; feathered `DstIn` mask with `CompositingStrategy.Offscreen` only while `0 < progress < 1`; `TextStyle` shadow glow on active text; per-syllable pop `graphicsLayer`; distance-based `itemScale` with alignment-aware pivot in `TtmlLyricsView`.
- 2026-12-26: T4 parent spot check `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL (up-to-date, consistent with writer run).

## Verification evidence
- T1 (2026-12-26): RED `./gradlew testDebugUnitTest --tests "com.cvc953.localplayer.util.LyricTimingTest"` → compile failure `Unresolved reference 'syllablePopScale'/'fillMaskStops'`; GREEN same command → BUILD SUCCESSFUL.
- T2/T3 (2026-12-26): Compose rendering has no deterministic test infra in this repo (stated TDD exception); verified by compile + suite.
- Writer: `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL; `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL.
- Parent spot check: `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL.
- Diff read-back: no `RenderEffect`/`BlurEffect`, no full-screen offscreen layer; per-frame `positionState.longValue` reads only inside `graphicsLayer`/`drawWithContent`; `.gitignore` and `.settings` pre-existing dirty files untouched.

- 2026-12-26: work-unit commit `694a679` `feat(lyrics): animate word fill like Apple Music` (5 files, +281/−8) on `feat/apple-music-lyrics-animation`.
- 2026-12-26: native assess `--base-ref a029193 --committed-only` → risk `medium`, `review_due=false`, `review_due_reason=under_budget` (289 < ~400). No review ceremony at this commit; stays pending in slice if it grows.

## Next step
- User installs build `694a679` and confirms the visual feel on device (glow, feather, pop); decide push/PR.
