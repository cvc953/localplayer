package com.cvc953.localplayer.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regresión de d5d0778: el escaneo descartaba pistas cortas por debajo de 30 segundos,
 * ocultando jingles, interludios y clips legítimos.
 */
class PlayableMusicTest {
    @Test
    fun `short songs inside a music folder are playable`() {
        assertTrue(isPlayableMusic("/storage/emulated/0/Music/clip.flac"))
    }

    @Test
    fun `excluded folders stay out regardless of duration`() {
        assertFalse(isPlayableMusic("/storage/emulated/0/Ringtones/tone.mp3"))
    }

    @Test
    fun `notification sounds stay out`() {
        assertFalse(isPlayableMusic("/storage/emulated/0/Notifications/ping.ogg"))
    }
}
