package com.cvc953.localplayer.util

data class LyricsVisibility(
    val showTranslation: Boolean,
    val showPronunciation: Boolean,
)

/**
 * Resuelve qué bloques adicionales de una línea se muestran según los toggles
 * y los datos disponibles en la canción.
 */
fun resolveLyricsVisibility(
    showTranslation: Boolean,
    showPronunciation: Boolean,
    hasTranslation: Boolean,
    hasPronunciation: Boolean,
): LyricsVisibility =
    LyricsVisibility(
        showTranslation = showTranslation && hasTranslation,
        showPronunciation = showPronunciation && hasPronunciation,
    )
