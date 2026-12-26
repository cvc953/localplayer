package com.cvc953.localplayer.util

import org.junit.Assert.assertEquals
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
    fun popScaleIsOneBeforeSyllableStarts() {
        assertEquals(1f, syllablePopScale(currentPosition = 9_999L, timeMs = 10_000L), 0.0001f)
    }

    @Test
    fun popScalePeaksAtHalfPopDuration() {
        assertEquals(1.08f, syllablePopScale(currentPosition = 10_090L, timeMs = 10_000L), 0.0001f)
    }

    @Test
    fun popScaleReturnsToOneAtEndAndAfter() {
        assertEquals(1f, syllablePopScale(currentPosition = 10_180L, timeMs = 10_000L), 0.0001f)
        assertEquals(1f, syllablePopScale(currentPosition = 12_000L, timeMs = 10_000L), 0.0001f)
    }

    @Test
    fun popScaleWithZeroDurationIsOne() {
        assertEquals(1f, syllablePopScale(currentPosition = 10_050L, timeMs = 10_000L, popDurationMs = 0L), 0.0001f)
    }

    @Test
    fun popScaleNeverExceedsPeak() {
        for (elapsed in 0L..200L step 5L) {
            val pop = syllablePopScale(currentPosition = 10_000L + elapsed, timeMs = 10_000L)
            assertTrue(pop <= 1.08f + 0.0001f)
            assertTrue(pop >= 1f - 0.0001f)
        }
    }

    @Test
    fun fillMaskStopsIsNullAtZeroAndFull() {
        assertNull(fillMaskStops(progress = 0f, feather = 0.1f))
        assertNull(fillMaskStops(progress = 1f, feather = 0.1f))
    }

    @Test
    fun fillMaskStopsMidProgressHasFeatheredEdge() {
        assertStops(
            expected = listOf(0f to 1f, 0.4f to 1f, 0.55f to 0f, 1f to 0f),
            actual = fillMaskStops(progress = 0.5f, feather = 0.1f),
        )
    }

    @Test
    fun fillMaskStopsSmallProgressSkipsZeroSolidStop() {
        assertStops(
            expected = listOf(0f to 1f, 0.1f to 0f, 1f to 0f),
            actual = fillMaskStops(progress = 0.05f, feather = 0.1f),
        )
    }

    @Test
    fun fillMaskStopsNearEndSkipsDuplicateEndStop() {
        assertStops(
            expected = listOf(0f to 1f, 0.85f to 1f, 1f to 0f),
            actual = fillMaskStops(progress = 0.95f, feather = 0.1f),
        )
    }

    @Test
    fun fillMaskStopsPositionsAreStrictlyAscending() {
        val cases = listOf(0.01f, 0.05f, 0.2f, 0.5f, 0.8f, 0.95f, 0.99f)
        val feathers = listOf(0.01f, 0.1f, 0.5f)
        for (progress in cases) {
            for (feather in feathers) {
                val stops = fillMaskStops(progress, feather) ?: continue
                assertTrue(stops.size >= 2)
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
