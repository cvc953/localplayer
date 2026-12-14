package com.cvc953.localplayer.util

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * El toque y el dibujo tienen que usar el mismo margen en las puntas: si el
 * thumb quedó dentro de la barra, la búsqueda tiene que caer ahí también.
 */
class ProgressGeometryTest {
    private val widthPx = 1000f
    private val strokeWidthPx = 10f // inset = 5px

    @Test
    fun theInsetEdgesMapToTheExtremes() {
        assertEquals(0f, progressFractionAt(x = 5f, widthPx = widthPx, strokeWidthPx = strokeWidthPx), 0.0001f)
        assertEquals(1f, progressFractionAt(x = 995f, widthPx = widthPx, strokeWidthPx = strokeWidthPx), 0.0001f)
    }

    @Test
    fun theCenterIsHalfway() {
        assertEquals(0.5f, progressFractionAt(x = 500f, widthPx = widthPx, strokeWidthPx = strokeWidthPx), 0.0001f)
    }

    @Test
    fun tapsOutsideTheTrackAreClamped() {
        assertEquals(0f, progressFractionAt(x = -40f, widthPx = widthPx, strokeWidthPx = strokeWidthPx), 0.0001f)
        assertEquals(1f, progressFractionAt(x = 1200f, widthPx = widthPx, strokeWidthPx = strokeWidthPx), 0.0001f)
    }

    @Test
    fun theInsetNeverEatsMoreThanHalfTheWidth() {
        // Barra más angosta que el propio trazo: el margen no puede invertir el recorrido.
        assertEquals(0f, progressFractionAt(x = 0f, widthPx = 2f, strokeWidthPx = 40f), 0.0001f)
        assertEquals(1f, progressFractionAt(x = 2f, widthPx = 2f, strokeWidthPx = 40f), 0.0001f)
    }
}
