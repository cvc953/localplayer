package com.cvc953.localplayer.util

import org.junit.Assert.assertEquals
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
}
