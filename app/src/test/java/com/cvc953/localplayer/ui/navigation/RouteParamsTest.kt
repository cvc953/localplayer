package com.cvc953.localplayer.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class RouteParamsTest {
    @Test
    fun `null decodes to empty string`() {
        assertEquals("", RouteParams.decode(null))
    }

    @Test
    fun `empty decodes to empty string`() {
        assertEquals("", RouteParams.decode(""))
    }

    @Test
    fun `plain text is unchanged`() {
        assertEquals("Hello", RouteParams.decode("Hello"))
    }

    @Test
    fun `plus becomes a space`() {
        assertEquals("Hello World", RouteParams.decode("Hello+World"))
    }

    @Test
    fun `percent escapes decode as utf-8`() {
        assertEquals("Señor Café", RouteParams.decode("Se%C3%B1or+Caf%C3%A9"))
    }

    @Test
    fun `escaped plus stays a plus`() {
        assertEquals("AC+DC", RouteParams.decode("AC%2BDC"))
    }

    @Test
    fun `escaped percent decodes`() {
        assertEquals("100%", RouteParams.decode("100%25"))
    }
}
