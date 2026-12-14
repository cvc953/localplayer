package com.cvc953.localplayer.util

/**
 * Margen horizontal, en píxeles, que deja libre cada punta del recorrido.
 *
 * La barra dibuja el trazo con puntas redondeadas, así que cada extremo
 * sobresale media línea por fuera de la geometría. Sin este margen el thumb
 * quedaría cortado contra los bordes en 0% y 100%.
 */
fun progressTrackInset(
    strokeWidthPx: Float,
    widthPx: Float,
): Float = minOf(strokeWidthPx / 2f, widthPx / 2f)

/**
 * Fracción (0..1) del recorrido para una [x] tocada o arrastrada.
 *
 * Usa el mismo margen que el dibujo, así el thumb cae exactamente donde el
 * dedo marcó y no hay corrimiento entre lo que se ve y lo que se busca.
 */
fun progressFractionAt(
    x: Float,
    widthPx: Float,
    strokeWidthPx: Float,
): Float {
    val inset = progressTrackInset(strokeWidthPx, widthPx)
    val trackWidth = (widthPx - inset * 2f).coerceAtLeast(1f)
    return ((x - inset) / trackWidth).coerceIn(0f, 1f)
}
