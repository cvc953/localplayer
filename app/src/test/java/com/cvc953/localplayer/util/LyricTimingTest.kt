package com.cvc953.localplayer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * El relleno de una sílaba depende solo de su tiempo absoluto, no de si la
 * línea que la contiene es la "activa". Eso permite que dos voces que cantan
 * a la vez se resalten cada una en su momento.
 */
class LyricTimingTest {
    @Test
    fun notStartedYetIsEmpty() {
        assertEquals(0f, syllableFillProgress(currentPosition = 9_999L, timeMs = 10_000L, durationMs = 500L), 0.0001f)
    }

    @Test
    fun halfwayThroughIsHalf() {
        assertEquals(0.5f, syllableFillProgress(currentPosition = 10_250L, timeMs = 10_000L, durationMs = 500L), 0.0001f)
    }

    @Test
    fun afterTheEndIsFull() {
        assertEquals(1f, syllableFillProgress(currentPosition = 12_000L, timeMs = 10_000L, durationMs = 500L), 0.0001f)
    }

    @Test
    fun progressIsClampedNotExtrapolated() {
        // 10s después del inicio no debe superar 1 (el clip se rompería).
        assertEquals(1f, syllableFillProgress(currentPosition = 20_000L, timeMs = 10_000L, durationMs = 500L), 0.0001f)
    }

    @Test
    fun zeroDurationFillsExactlyOnArrival() {
        assertEquals(0f, syllableFillProgress(currentPosition = 9_999L, timeMs = 10_000L, durationMs = 0L), 0.0001f)
        assertEquals(1f, syllableFillProgress(currentPosition = 10_000L, timeMs = 10_000L, durationMs = 0L), 0.0001f)
    }

    @Test
    fun emphasisSpringIsZeroAtOrBeforeZero() {
        assertEquals(0f, emphasisSpring(tSec = 0f, responseSec = 1f), 0.0001f)
        assertEquals(0f, emphasisSpring(tSec = -0.5f, responseSec = 1f), 0.0001f)
    }

    @Test
    fun emphasisSpringIsPositiveAndBelowOne() {
        val spring = emphasisSpring(tSec = 0.2f, responseSec = 1f)
        assertTrue(spring > 0f)
        assertTrue(spring < 1f)
        assertEquals(0.3577f, spring, 0.001f)
    }

    @Test
    fun emphasisSpringApproachesOne() {
        assertEquals(1f, emphasisSpring(tSec = 10f, responseSec = 1f), 0.001f)
    }

    @Test
    fun wordEmphasisHasNoEffectBeforeWordStart() {
        val sample = wordEmphasisSample(9_999L, wordStartMs = 10_000L, wordDurationMs = 1_500L, charIndex = 0, charCount = 4)
        assertEquals(0f, sample.liftEm, 0.0001f)
        assertEquals(0f, sample.riseEm, 0.0001f)
        assertEquals(1f, sample.scale, 0.0001f)
        assertEquals(0f, sample.shiftEm, 0.0001f)
    }

    @Test
    fun wordEmphasisSettlesToLiftOnlyAfterSpan() {
        val sample = wordEmphasisSample(30_000L, wordStartMs = 10_000L, wordDurationMs = 1_500L, charIndex = 0, charCount = 4)
        assertEquals(0.05f, sample.liftEm, 0.0001f)
        assertEquals(0f, sample.riseEm, 0.0001f)
        assertEquals(1f, sample.scale, 0.0001f)
        assertEquals(0f, sample.shiftEm, 0.0001f)
    }

    @Test
    fun wordEmphasisMidWordLiftsRisesAndScales() {
        val sample = wordEmphasisSample(10_600L, wordStartMs = 10_000L, wordDurationMs = 1_500L, charIndex = 0, charCount = 4)
        assertTrue(sample.liftEm > 0f)
        assertTrue(sample.riseEm > 0f)
        assertTrue(sample.scale > 1f)
        assertTrue(sample.scale <= 1.1f)
    }

    @Test
    fun wordEmphasisDurationOneSecondHasNoRiseOrScale() {
        val sample = wordEmphasisSample(10_500L, wordStartMs = 10_000L, wordDurationMs = 1_000L, charIndex = 0, charCount = 4)
        assertTrue(sample.liftEm > 0f)
        assertEquals(0f, sample.riseEm, 0.0001f)
        assertEquals(1f, sample.scale, 0.0001f)
    }

    @Test
    fun wordEmphasisDuration1500PeaksAround105() {
        var peak = 0f
        for (position in 10_000L..18_000L step 10L) {
            val sample = wordEmphasisSample(position, wordStartMs = 10_000L, wordDurationMs = 1_500L, charIndex = 0, charCount = 1)
            if (sample.scale > peak) peak = sample.scale
            assertTrue(sample.scale <= 1.05f + 0.0001f)
        }
        assertTrue(peak > 1f)
        assertEquals(1.05f, peak, 0.001f)
    }

    @Test
    fun wordEmphasisShiftsOutwardFromCenter() {
        val first = wordEmphasisSample(10_600L, wordStartMs = 10_000L, wordDurationMs = 1_500L, charIndex = 0, charCount = 4)
        val last = wordEmphasisSample(11_050L, wordStartMs = 10_000L, wordDurationMs = 1_500L, charIndex = 3, charCount = 4)
        assertTrue(first.shiftEm < 0f)
        assertTrue(last.shiftEm > 0f)
        assertEquals(-first.shiftEm, last.shiftEm, 0.001f)
    }

    @Test
    fun wordEmphasisSingleCharacterHasNoShift() {
        val sample = wordEmphasisSample(10_600L, wordStartMs = 10_000L, wordDurationMs = 1_500L, charIndex = 0, charCount = 1)
        assertTrue(sample.scale > 1f)
        assertEquals(0f, sample.shiftEm, 0.0001f)
    }

    @Test
    fun countGraphemesPlainAscii() {
        assertEquals(0, countGraphemes(""))
        assertEquals(5, countGraphemes("hello"))
    }

    @Test
    fun countGraphemesAttachesCombiningMarks() {
        assertEquals(1, countGraphemes("e\u0301"))
        assertEquals(4, countGraphemes("cafe\u0301"))
    }

    @Test
    fun countGraphemesJoinsZwjEmojiSequences() {
        assertEquals(1, countGraphemes("\uD83D\uDC69\u200D\uD83D\uDC69\u200D\uD83D\uDC67"))
        assertEquals(1, countGraphemes("\u2764\uFE0F"))
        assertEquals(2, countGraphemes("\uD83D\uDE00\uD83D\uDE00"))
    }

    @Test
    fun isRtlTextDetectsArabicAndHebrew() {
        assertFalse(isRtlText("hello"))
        assertTrue(isRtlText("\u0645\u0631\u062D\u0628\u0627"))
        assertTrue(isRtlText("\u05E9\u05DC\u05D5\u05DD"))
        assertTrue(isRtlText("hello \u05E9\u05DC\u05D5\u05DD"))
    }

    @Test
    fun fillMaskStopsIsNullWhenBandFullyLeft() {
        assertNull(fillMaskStops(progress = -0.5f, feather = 1f))
        assertNull(fillMaskStops(progress = -0.4f, feather = 1f))
    }

    @Test
    fun fillMaskStopsIsNullWhenBandFullyRight() {
        assertNull(fillMaskStops(progress = 1.4f, feather = 1f))
        assertNull(fillMaskStops(progress = 1.5f, feather = 1f))
    }

    @Test
    fun fillMaskStopsMidProgressIsCenteredBand() {
        assertStops(
            expected = listOf(0f to 1f, 0.1f to 1f, 0.9f to 0f, 1f to 0f),
            actual = fillMaskStops(progress = 0.5f, feather = 1f),
        )
    }

    @Test
    fun fillMaskStopsBandOverlappingLeftEdgeHasPartialAlpha() {
        assertStops(
            expected = listOf(0f to 0.75f, 0.6f to 0f, 1f to 0f),
            actual = fillMaskStops(progress = 0.2f, feather = 1f),
        )
        assertStops(
            expected = listOf(0f to 0.625f, 1f to 0f),
            actual = fillMaskStops(progress = 0.2f, feather = 2f),
        )
    }

    @Test
    fun fillMaskStopsBandOverlappingRightEdgeHasPartialAlpha() {
        assertStops(
            expected = listOf(0f to 1f, 0.55f to 1f, 1f to 0.4375f),
            actual = fillMaskStops(progress = 0.95f, feather = 1f),
        )
    }

    @Test
    fun fillMaskStopsProgressBeyondOneLeavesTail() {
        assertStops(
            expected = listOf(0f to 1f, 0.9f to 1f, 1f to 0.875f),
            actual = fillMaskStops(progress = 1.3f, feather = 1f),
        )
    }

    @Test
    fun fillMaskStopsPositionsAreStrictlyAscending() {
        val cases = listOf(-0.3f, -0.1f, 0f, 0.05f, 0.2f, 0.5f, 0.8f, 0.95f, 1f, 1.2f, 1.5f)
        val feathers = listOf(0.05f, 0.5f, 1f, 2f)
        for (progress in cases) {
            for (feather in feathers) {
                val stops = fillMaskStops(progress, feather) ?: continue
                assertTrue(stops.size >= 2)
                for (i in stops.indices) {
                    assertTrue(stops[i].second >= 0f && stops[i].second <= 1f)
                }
                for (i in 1 until stops.size) {
                    assertTrue(stops[i].first > stops[i - 1].first)
                }
            }
        }
    }

    private fun assertStops(
        expected: List<Pair<Float, Float>>,
        actual: List<Pair<Float, Float>>?,
    ) {
        assertNotNull(actual)
        val stops = actual!!
        assertEquals(expected.size, stops.size)
        for (i in expected.indices) {
            assertEquals(expected[i].first, stops[i].first, 0.0001f)
            assertEquals(expected[i].second, stops[i].second, 0.0001f)
        }
    }
}
