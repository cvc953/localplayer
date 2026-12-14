package com.cvc953.localplayer.util

/**
 * Fracción (0..1) de una sílaba ya cantada en [currentPosition].
 *
 * Depende solo del tiempo absoluto de la sílaba: dos voces que cantan a la vez
 * se rellenan cada una en su momento, sin depender de cuál línea es la activa.
 * Duración 0 se considera completa exactamente al llegar a [timeMs].
 */
fun syllableFillProgress(
    currentPosition: Long,
    timeMs: Long,
    durationMs: Long,
): Float {
    if (currentPosition < timeMs) return 0f
    if (durationMs <= 0L) return 1f
    return ((currentPosition - timeMs).toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
}
