package com.cvc953.localplayer.util

import kotlin.math.PI
import kotlin.math.sin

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

/**
 * Escala de "pop" de una sílaba al empezar a cantarse (estilo Apple Music).
 * 1f antes de [timeMs], sube hasta 1f + [amplitude] a mitad de [popDurationMs]
 * y vuelve a 1f al terminar. Sin estado: se evalúa por frame en la fase de dibujo.
 */
fun syllablePopScale(
    currentPosition: Long,
    timeMs: Long,
    popDurationMs: Long = 180L,
    amplitude: Float = 0.08f,
): Float {
    val elapsed = currentPosition - timeMs
    if (elapsed <= 0L || popDurationMs <= 0L) return 1f
    if (elapsed >= popDurationMs) return 1f
    val t = elapsed.toFloat() / popDurationMs.toFloat()
    return 1f + amplitude * sin(PI.toFloat() * t)
}

/**
 * Stops (posición 0..1 → alpha 0..1) de la máscara de relleno con borde difuminado.
 * Devuelve null si no hay nada que dibujar (progress <= 0) o si está completo (progress >= 1).
 */
fun fillMaskStops(
    progress: Float,
    feather: Float,
): List<Pair<Float, Float>>? {
    if (progress <= 0f || progress >= 1f) return null
    val f = feather.coerceIn(0.01f, 0.5f)
    val solidEnd = (progress - f).coerceAtLeast(0f)
    val fadeEnd = (progress + f * 0.5f).coerceAtMost(1f)
    return buildList {
        add(0f to 1f)
        if (solidEnd > 0f) add(solidEnd to 1f)
        add(fadeEnd to 0f)
        if (fadeEnd < 1f) add(1f to 0f)
    }
}
