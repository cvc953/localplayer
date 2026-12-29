package com.cvc953.localplayer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricsVisibilityTest {
    private fun assertVisibility(
        expectedOriginal: Boolean,
        expectedTranslation: Boolean,
        expectedPronunciation: Boolean,
        actual: LyricsVisibility,
    ) {
        assertEquals(expectedOriginal, actual.showOriginal)
        assertEquals(expectedTranslation, actual.showTranslation)
        assertEquals(expectedPronunciation, actual.showPronunciation)
    }

    @Test
    fun allShownWithDataKeepsAllVisible() {
        val result =
            resolveLyricsVisibility(
                showOriginal = true,
                showTranslation = true,
                showPronunciation = true,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(true, true, true, result)
    }

    @Test
    fun hideOriginalWithTranslationAvailableHidesOriginal() {
        val result =
            resolveLyricsVisibility(
                showOriginal = false,
                showTranslation = true,
                showPronunciation = false,
                hasTranslation = true,
                hasPronunciation = false,
            )
        assertVisibility(false, true, false, result)
    }

    @Test
    fun hideOriginalWithPronunciationOnlyHidesOriginal() {
        val result =
            resolveLyricsVisibility(
                showOriginal = false,
                showTranslation = false,
                showPronunciation = true,
                hasTranslation = false,
                hasPronunciation = true,
            )
        assertVisibility(false, false, true, result)
    }

    @Test
    fun hideOriginalWithBothEnabledHidesOriginal() {
        val result =
            resolveLyricsVisibility(
                showOriginal = false,
                showTranslation = true,
                showPronunciation = true,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(false, true, true, result)
    }

    @Test
    fun hideOriginalWithPreviewsToggledOffFallsBackToOriginal() {
        val result =
            resolveLyricsVisibility(
                showOriginal = false,
                showTranslation = false,
                showPronunciation = false,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(true, false, false, result)
    }

    @Test
    fun hideOriginalWithoutAnyDataFallsBackToOriginal() {
        val result =
            resolveLyricsVisibility(
                showOriginal = false,
                showTranslation = true,
                showPronunciation = true,
                hasTranslation = false,
                hasPronunciation = false,
            )
        assertVisibility(true, false, false, result)
    }

    @Test
    fun showTranslationWithoutTranslationDataIsHidden() {
        val result =
            resolveLyricsVisibility(
                showOriginal = true,
                showTranslation = true,
                showPronunciation = false,
                hasTranslation = false,
                hasPronunciation = true,
            )
        assertFalse(result.showTranslation)
        assertTrue(result.showOriginal)
    }

    @Test
    fun showPronunciationWithoutPronunciationDataIsHidden() {
        val result =
            resolveLyricsVisibility(
                showOriginal = true,
                showTranslation = false,
                showPronunciation = true,
                hasTranslation = true,
                hasPronunciation = false,
            )
        assertFalse(result.showPronunciation)
        assertTrue(result.showOriginal)
    }

    @Test
    fun toggledOffWithDataAvailableIsHidden() {
        val result =
            resolveLyricsVisibility(
                showOriginal = true,
                showTranslation = false,
                showPronunciation = false,
                hasTranslation = true,
                hasPronunciation = true,
            )
        assertVisibility(true, false, false, result)
    }

    @Test
    fun mixedTogglesKeepOriginalWhenNoPreviewIsActive() {
        val result =
            resolveLyricsVisibility(
                showOriginal = false,
                showTranslation = false,
                showPronunciation = true,
                hasTranslation = true,
                hasPronunciation = false,
            )
        assertVisibility(true, false, false, result)
    }
}
