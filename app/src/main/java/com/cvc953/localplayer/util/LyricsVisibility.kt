package com.cvc953.localplayer.util

data class LyricsVisibility(
    val showOriginal: Boolean,
    val showTranslation: Boolean,
    val showPronunciation: Boolean,
)

/**
 * Resuelve qué bloques de una línea se muestran. Si al ocultar el original no
 * quedaría nada visible (sin traducción ni pronunciación activas), el original
 * se mantiene para no dejar la línea vacía.
 */
fun resolveLyricsVisibility(
    showOriginal: Boolean,
    showTranslation: Boolean,
    showPronunciation: Boolean,
    hasTranslation: Boolean,
    hasPronunciation: Boolean,
): LyricsVisibility {
    val translation = showTranslation && hasTranslation
    val pronunciation = showPronunciation && hasPronunciation
    return LyricsVisibility(
        showOriginal = showOriginal || (!translation && !pronunciation),
        showTranslation = translation,
        showPronunciation = pronunciation,
    )
}
