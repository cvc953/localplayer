package com.cvc953.localplayer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsVisibilityTest {
    private fun assertVisibility(
        expectedTranslation: Boolean,
        expectedPronunciation: Boolean,
        actual: LyricsVisibility,
    ) {
        assertEquals(expectedTranslation, actual.showTranslation)
        assertEquals(expectedPronunciation, actual.showPronunciation)
    }

    @Test
    fun translationEnabledWithDataShowsTranslation() {
        val result =
            resolveLyricsVisibility(
                showTranslation = true,
                showPronunciation = false,
                hasTranslation = true,
                hasPronunciation = false,
            )
        assertVisibility(true, false, result)
    }

    @Test
    fun pronunciationEnabledWithDataShowsPronunciation() {
        val result =
            resolveLyricsVisibility(
                showTranslation = false,
                showPronunciation = true,
                hasTranslation = false,
                hasPronunciation = true,
            )
        assertVisibility(false, true, result)
    }

    @Test
    fun bothEnabledWithDataShowsBoth() {
        val result =
            resolveLyricsVisibility(
                showTranslation = true,
                showPronunciation = true,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(true, true, result)
    }

    @Test
    fun enabledWithoutDataIsHidden() {
        val result =
            resolveLyricsVisibility(
                showTranslation = true,
                showPronunciation = true,
                hasTranslation = false,
                hasPronunciation = false,
            )
        assertVisibility(false, false, result)
    }

    @Test
    fun showTranslationWithoutTranslationDataIsHidden() {
        val result =
            resolveLyricsVisibility(
                showTranslation = true,
                showPronunciation = true,
                hasTranslation = false,
                hasPronunciation = true,
            )
        assertFalse(result.showTranslation)
        assertTrue(result.showPronunciation)
    }

    @Test
    fun showPronunciationWithoutPronunciationDataIsHidden() {
        val result =
            resolveLyricsVisibility(
                showTranslation = true,
                showPronunciation = true,
                hasTranslation = true,
                hasPronunciation = false,
            )
        assertTrue(result.showTranslation)
        assertFalse(result.showPronunciation)
    }

    @Test
    fun toggledOffWithDataAvailableIsHidden() {
        val result =
            resolveLyricsVisibility(
                showTranslation = false,
                showPronunciation = false,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(false, false, result)
    }

    @Test
    fun translationToggleDoesNotAffectPronunciationWithData() {
        val result =
            resolveLyricsVisibility(
                showTranslation = true,
                showPronunciation = false,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(true, false, result)
    }

    @Test
    fun pronunciationToggleDoesNotAffectTranslationWithData() {
        val result =
            resolveLyricsVisibility(
                showTranslation = false,
                showPronunciation = true,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(false, true, result)
    }
}
