package com.cvc953.localplayer.util

import kotlin.math.PI
import kotlin.math.exp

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
 * Resorte críticamente amortiguado de MetroList/Apple: 1 - (1 + i) * e^-i,
 * con i = 2π t / response. 0 en t <= 0, tiende a 1.
 */
fun emphasisSpring(tSec: Float, responseSec: Float): Float {
    if (tSec <= 0f) return 0f
    val i = 2f * PI.toFloat() * tSec / maxOf(0.001f, responseSec)
    return 1f - (1f + i) * exp(-i)
}

data class WordEmphasisSample(
    val liftEm: Float,
    val riseEm: Float,
    val scale: Float,
    val shiftEm: Float,
)

/**
 * Muestreo de la animación de énfasis de una palabra (estilo Apple Music / MetroList).
 * [charIndex] es el índice de grafema (0-based) del primer carácter de la sílaba dentro
 * de la palabra y [charCount] el total de grafemas de la palabra.
 * Devuelve desplazamientos en em (lift/rise hacia arriba, shift horizontal con signo),
 * escala y nada más; la UI multiplica por fontSizePx.
 */
fun wordEmphasisSample(
    currentPosition: Long,
    wordStartMs: Long,
    wordDurationMs: Long,
    charIndex: Int,
    charCount: Int,
): WordEmphasisSample {
    if (charCount <= 0) return WordEmphasisSample(0f, 0f, 1f, 0f)
    val e = maxOf(0.001f, wordDurationMs / 1000f)
    val responseSec = minOf(3f, maxOf(0.001f, e))
    val delaySec = minOf(e / charCount * 0.4f, 0.4f)
    val holdSec = 2f * e / charCount
    val charDelayMs = (charIndex + 1) * delaySec * 1000f
    val spanMs = maxOf(1f, holdSec * 1000f + responseSec * 2000f)
    val elapsed = currentPosition - wordStartMs - charDelayMs
    val fraction = (elapsed / spanMs).coerceIn(0f, 1f)
    val t = spanMs / 1000f * fraction
    val sp = emphasisSpring(t, responseSec)
    val pulse = sp * (1f - emphasisSpring(t - holdSec, responseSec))
    val intensity = (e - 1f).coerceIn(0f, 1f)
    val half = maxOf(1f, (charCount - 1) / 2f)
    val normX = (charIndex - (charCount - 1) / 2f) / half
    return WordEmphasisSample(
        liftEm = 0.05f * sp,
        riseEm = 0.035f * pulse * intensity,
        scale = 1f + 0.1f * pulse * intensity,
        shiftEm = normX * 0.05f * pulse * intensity,
    )
}

/** Cuenta grafemas (agrupa marcas combinantes y ZWJ) como MetroList. */
fun countGraphemes(text: String): Int {
    var count = 0
    var i = 0
    var prevZwj = false
    while (i < text.length) {
        val cp = text.codePointAt(i)
        val ch = if (cp <= 0xFFFF) cp.toChar() else null
        val attached = count > 0 && (prevZwj || (ch != null && isGraphemeAttached(ch)))
        if (!attached) count++
        prevZwj = cp == 0x200D
        i += if (cp > 0xFFFF) 2 else 1
    }
    return count
}

private fun isGraphemeAttached(ch: Char): Boolean {
    val category = ch.category
    if (category == CharCategory.NON_SPACING_MARK ||
        category == CharCategory.COMBINING_SPACING_MARK ||
        category == CharCategory.ENCLOSING_MARK
    ) {
        return true
    }
    val code = ch.code
    return code in 0x0300..0x036F ||
        code in 0x3099..0x309A ||
        code == 0x200D ||
        code == 0xFE0F ||
        code == 0xFE0E
}

/** true si el texto contiene caracteres de escrituras RTL (hebreo/árabe/siríaco/etc.). */
fun isRtlText(text: String): Boolean =
    text.any { it in '\u0590'..'\u08FF' || it in '\uFB1D'..'\uFDFF' || it in '\uFE70'..'\uFEFF' }

/**
 * Stops (posición 0..1 → alpha 0..1) de la máscara de relleno con banda de 1em
 * centrada en el frente de avance (wipe band de MetroList/Apple).
 * [progress] es crudo: puede superar 1 mientras la banda sale por el borde derecho.
 * Devuelve null si la banda quedó completamente fuera (nada o todo encendido).
 */
fun fillMaskStops(
    progress: Float,
    feather: Float,
): List<Pair<Float, Float>>? {
    val rampStart = progress - feather * 0.4f
    val rampEnd = progress + feather * 0.4f
    if (rampEnd <= 0f || rampStart >= 1f) return null

    fun alphaAt(x: Float): Float =
        when {
            x <= rampStart -> 1f
            x >= rampEnd -> 0f
            else -> ((rampEnd - x) / (rampEnd - rampStart)).coerceIn(0f, 1f)
        }

    return buildList {
        add(0f to alphaAt(0f))
        if (rampStart > 0f && rampStart < 1f) add(rampStart to 1f)
        if (rampEnd > 0f && rampEnd < 1f) add(rampEnd to 0f)
        add(1f to alphaAt(1f))
    }
}
