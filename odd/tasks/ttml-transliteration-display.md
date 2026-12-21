# Feature: TTML transliteration display + cache schema bump (`ttml-transliteration-display`)

## Objective
Show the romanization (pronunciation) line between the original lyric and its translation, and bump `CACHE_SCHEMA_VERSION` so stale caches can never mask parser changes again.

## Problem
1. Confirmed root cause of "translations not showing": intermediate build `2eb1863` (Dec 20 18:19) bumped schema 6→7 while its parse produced `translation=null` for LRC-namespace files; fix commits `9680357`/`f7aedb7` changed parser output WITHOUT bumping schema → poisoned schema-7 cache kept winning at `LyricsViewModel.kt:61`. Clearing app cache confirmed (user verified working). Durable fix: bump to 8.
2. `TtmlLine.transliteration` exists (model + TtmlCache read/write at `TtmlCache.kt:82,120`) but `TtmlParser` never populates it — zero references to `transliteration(s)` in the parser.
3. User wants per-line display order: **original → pronunciation (ko-Latn) → translation**, e.g.
   `외딴 별 그 Funny story(It's electric)` / `oe ttan byeol geu Funny story (It's electric)` / `Isolated star, that funny story (It's electric)`.

## Scope
- In: parse `<transliterations>` block; render transliteration line in `TtmlLyricsView`; `CACHE_SCHEMA_VERSION` 7→8; parser/cache tests.
- Out: language selector UI, push/PR (user decision), stale-clone branch cleanup (pending user OK).

## Constraints
- Reference structure (`Red Velvet - Cosmic.ttml`, lines 81–147 inside `<sourceMetadata>`): `<transliterations><transliteration automaticallyCreated="true" xml:lang="ko-Latn"><text for="L1"><span begin=…>oe ttan …</span>…</text>…</transliterations>`. Text lives INSIDE nested `<span>`s — must use `readElementText` (depth-aware), never `nextText()`.
- `parseSourceMetadata` currently only dispatches `translations` — needs a `transliterations` dispatch too (and must not swallow it as generic depth).
- Selection rule: prefer transliteration whose base language matches the song's base language (ko → ko-Latn); else first available. Key by `lrc:key` same as translations.
- Display order: original → transliteration → translation. Transliteration style: 14.sp, FontWeight.Normal, active/inactive alpha 0.55f, same Box/padding/alignment/maxWidthFraction structure as the translation block (`TtmlLyricsView.kt:250-274`).
- TDD: RED test first (fixture mirroring real nesting: translations + transliterations with nested spans inside sourceMetadata), observe failure, implement, GREEN.

## Tasks
- [x] T1 (delegated): parse `<transliterations>` → `TtmlLine.transliteration` mapped by `lrc:key` (lang selection rule above); RED→GREEN tests.
- [x] T2 (delegated): render transliteration line between original and translation in `TtmlLyricsView`.
- [x] T3 (delegated): `CACHE_SCHEMA_VERSION` 7→8 in `TtmlCache.kt:15` + cache round-trip test for `transliteration`.
- [x] T4: verification — `./gradlew testDebugUnitTest` (76 tests, 0 failures) + `./gradlew :app:compileDebugKotlin` green; parent spot check reproduced green.
- [x] T5 (delegated): word-by-word synchronized pronunciation — parse transliteration `<span begin/end>` timing into `TtmlLine.transliterationSyllabus: List<TtmlSyllable>` (new model field, default empty; x-bg wrapper → `isBackground`; whitespace-only text nodes between spans ignored, mirroring original-line syllabus semantics).
- [x] T6 (delegated): render — when `transliterationSyllabus` non-empty, second `WordByWordLine` (same `positionState` as original → sync) in place of the static transliteration `Text`; static text stays as fallback for untimed files. Translation block unchanged (stays static).
- [x] T7 (delegated): `CACHE_SCHEMA_VERSION` 8→9 (output changed again — rule: any parse-output change bumps schema) + cache round-trip for `transliterationSyllabus` + parser tests with timed spans (incl. x-bg background syllable).
- [x] T8 (delegated): secondary-lyric styling — pronunciation must look SMALLER below the original (user: "sería una letra secundaria"). Add `fontSizeScale: Float = 1f` to `WordByWordLine`, thread into `SyllableLyric` (`baseFontSize = 30f` at `WordByWordLyrics.kt:52`) and `BackgroundSyllableLyric` (20f at :84) as `fontSizeSp` params with defaults preserving current behavior; pronunciation call uses `fontSizeScale = 0.55f` (≈16.5sp main / 11sp bg vs original 30sp). Display-only → NO cache schema bump.
- [x] T9 (delegated): drop redundant pronunciation — showing transliteration identical to the original prints the same words twice (user's Thunder! example: `1!2!3! … Thunder!` as BOTH original and pronunciation, while `バリ3 僕はバリ3` vs `bari san boku wa bari san` differ and must stay). At the parser attach site: when normalized(transliteration) == normalized(line.text) → set BOTH `transliteration` and `transliterationSyllabus` to null/empty. Normalization: trim + collapse whitespace runs to single spaces + case-insensitive (`lowercase(Locale.ROOT)`). View unchanged (null → block hidden). TDD: RED test first. Parser-output change → `schema_bump_needed: 9->10` (TtmlCache.kt outside writer surfaces).

## Acceptance criteria
- Parsing the reference file yields non-null `transliteration` on keyed lines (romanized text, spaces preserved).
- UI shows three stacked lines in order original → pronunciation → translation.
- Cache schema 8 forces fresh parse on next play after install.

## Route declaration
- T1–T3: delegated direct (writer trigger: 3 non-trivial files).

## Progress
- 2026-12-21: root cause of original bug confirmed by user (cache clear → translations visible); feature doc created.
- 2026-12-21: T1–T3 delegated and completed by writer: parser `<transliterations>` dispatch + `transliterationsByLang` + base-lang selection; transliteration block rendered between original and translation; `CACHE_SCHEMA_VERSION` 7→8. Tests RED→GREEN (2 new parser tests failed with `but was:<null>`, then passed; cache round-trip test was green from the start since `TtmlCache` already read/wrote the field).
- 2026-12-21: parent spot check `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL (consistent with writer run).
- 2026-12-21: work-unit commit `3c64306` `feat(ttml): display transliteration and bump cache schema` (5 files, +291/−13) on `chore/release-1.1.7`.
- 2026-12-21: native assess `--base-ref f7aedb7 --committed-only` → risk `medium`, `review_due=false`, `review_due_reason=under_budget` (304 < ~400). No review ceremony at this commit; stays pending in slice if it grows.
- 2026-12-21: T5–T7 delegated and completed by writer: `TtmlLine.transliterationSyllabus` (additive, default empty); parser captures timed `<span begin/end>` inside transliteration `<text>` (x-bg wrapper → `isBackground`, whitespace between spans ignored, untimed spans skipped — string fallback unchanged); `TtmlLyricsView` renders a second `WordByWordLine` with the same `positionState` when the syllabus is non-empty; `CACHE_SCHEMA_VERSION` 8→9 + `transliterationSyllabus` JSON read/write. Tests RED→GREEN (RED: `testTransliterationTimedSpansProduceSyllabusWithBackground` failed `expected:<6> but was:<0>`, `testTtmlCacheRoundTripPreservesTransliterationSyllabus` failed `expected:<4> but was:<0>`; then GREEN: 19 TtmlParserTest tests, 0 failures).

## Verification evidence
- `./gradlew testDebugUnitTest`: BUILD SUCCESSFUL (TtmlParserTest: 16 tests, 0 failures — includes `testSourceMetadataTransliterationsMappedByKeyWithNestedSpans`, `testTransliterationPrefersSongBaseLanguageOverFirstAvailable`, `testTtmlCacheRoundTripPreservesTransliteration`); suite total 76 tests, 0 failures.
- `./gradlew :app:compileDebugKotlin`: BUILD SUCCESSFUL
- Temp check against `/home/christian/Descargas/Red Velvet - Cosmic.ttml` (test added, run, then removed): L1 @8040ms → transliteration `oe ttan byeol geu Funny story (It's electric)`, translation `Isolated star, that funny story (It's electric)` ✓
- Native review: assess medium / `under_budget` (no review due at `3c64306`).
- T5–T7 (2026-12-21): `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL (suite 79 tests, 0 failures — incl. `testTransliterationTimedSpansProduceSyllabusWithBackground`, `testTransliterationWithoutTimedSpansLeavesSyllabusEmpty`, `testTtmlCacheRoundTripPreservesTransliterationSyllabus`).
- T5–T7 (2026-12-21): `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL.
- T5–T7 (2026-12-21): temp probe against `/home/christian/Descargas/Red Velvet - Cosmic.ttml` (test added, run, then removed): L1 transliterationSyllabus size=8, first syllable `oe ttan ` @8040ms/560ms, x-bg syllables `(It's ` @11230 and `electric) ` @11430 with `isBackground=true` ✓
- T5–T7 (2026-12-21): parent spot check `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL (consistent with writer run).
- T8 (2026-12-21): `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL (suite totals 79 tests, 0 failures, 0 errors — unchanged).
- T8 (2026-12-21): `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL.
- T8 (2026-12-21): diff read-back — `fontSizeScale = 0.55f` only on the pronunciation call; static-text fallback, translation block, and the original line's `WordByWordLine` (no scale → defaults to 1f) untouched; no cache/schema changes.
- T9 (2026-12-21): `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL (suite totals 81 tests, 0 failures, 0 errors — 79 existing + 2 new).
- T9 (2026-12-21): `./gradlew :app:compileDebugKotlin` → BUILD SUCCESSFUL.
- T9 (2026-12-21): diff read-back — suppression only at the parser attach site (original `line.text` as the comparison basis, including background text); view, cache, and schema untouched by writer; `schema_bump_needed: 9->10` reported to orchestrator.
- T5–T7 (2026-12-21): work-unit commit `a9ce3db` `feat(ttml): synchronize pronunciation word-by-word` (6 files, +357/−23) on `chore/release-1.1.7`. Native assess `--base-ref 286d812 --committed-only` → risk `medium`, `review_due=false`, `review_due_reason=under_budget` (380 < ~400 — next commit likely reaches `slice_budget_reached` and triggers review).
- 2026-12-21: T8 delegated and completed by writer (user feedback: pronunciation must read as secondary lyric): `WordByWordLine.fontSizeScale` (default 1f) threaded into `SyllableLyric.fontSizeSp` (default 30f) and `BackgroundSyllableLyric.fontSizeSp` (default 20f); pronunciation call uses `fontSizeScale = 0.55f` → ≈16.5sp/11sp. Defaults preserve existing rendering exactly (`30f * 1f == 30f`). Display-only, no schema bump, no new tests (Compose font sizes have no deterministic test infra in this repo — stated TDD exception).

## Next step
- User: install build `a9ce3db` (schema 9 → fresh parse → three lines with word-synced pronunciation) and confirm on device; decide push/PR and stale-clone branch cleanup.
- T8 (2026-12-21): parent spot check `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL; work-unit commit `5b422d8` `style(ttml): render pronunciation as secondary lyric` (2 files, 24 lines). Native assess `--base-ref 845903a --committed-only` → risk `medium`, `review_due=false`, `review_due_reason=under_budget`.
- 2026-12-21: T9 delegated and completed by writer: parser-side suppression of redundant pronunciation — `normalizeForComparison` (trim + collapse whitespace + `lowercase(Locale.ROOT)`) at the T5 attach site; when transliteration equals the original line text → `transliteration = null` + `transliterationSyllabus = emptyList()` (translation untouched). Tests RED→GREEN (RED: `testRedundantTransliterationEqualToOriginalIsSuppressed` failed `expected null, but was:<1!2!3! thunder!>`; then GREEN: 81 tests, 0 failures). **`schema_bump_needed: 9->10`** (parser output changed — transliteration may now be null; `TtmlCache.kt` NOT touched by writer, bump left to orchestrator).
- T9 (2026-12-21): parent spot check `./gradlew testDebugUnitTest` → BUILD SUCCESSFUL after orchestrator applied `CACHE_SCHEMA_VERSION` 9→10 in `TtmlCache.kt:15` (writer report: `schema_bump_needed`).
- T9 (2026-12-21): work-unit commit `04e83f1` `fix(ttml): suppress transliteration identical to original line` (4 files, 147 lines) on `chore/release-1.1.7`. Native assess `--base-ref 8094982 --committed-only` → risk `medium`, `review_due=false`, `review_due_reason=under_budget`.
