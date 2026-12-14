package com.cvc953.localplayer.util

/**
 * Margen horizontal, en píxeles, que deja libre cada punta del recorrido.
 *
 * Es el radio de lo que sobresale del extremo: la punta redondeada del trazo o
 * la mitad de la diagonal del thumb, lo que sea mayor. Sin este margen el thumb
 * quedaría cortado contra los bordes en 0% y 100%.
 */
fun progressTrackInset(
    endRadiusPx: Float,
    widthPx: Float,
): Float = minOf(endRadiusPx, widthPx / 2f)

/**
 * Fracción (0..1) del recorrido para una [x] tocada o arrastrada.
 *
 * Usa el mismo margen que el dibujo, así el thumb cae exactamente donde el
 * dedo marcó y no hay corrimiento entre lo que se ve y lo que se busca.
 */
fun progressFractionAt(
    x: Float,
    widthPx: Float,
    endRadiusPx: Float,
): Float {
    val inset = progressTrackInset(endRadiusPx, widthPx)
    val trackWidth = (widthPx - inset * 2f).coerceAtLeast(1f)
    return ((x - inset) / trackWidth).coerceIn(0f, 1f)
}
