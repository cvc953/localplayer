package com.cvc953.localplayer

import com.cvc953.localplayer.model.TtmlAlignment
import com.cvc953.localplayer.util.TtmlCache
import com.cvc953.localplayer.util.TtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class TtmlParserTest {
    @Test
    fun testParseSimpleTtml() {
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml" 
                xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                itunes:timing="Word">
              <body>
                <div>
                  <p begin="00:00:10.000" end="00:00:14.000">
                    <span begin="00:00:10.000" end="00:00:10.500">Hello </span>
                    <span begin="00:00:10.500" end="00:00:11.000">world</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml)

        assertNotNull(result)
        assertEquals("Word", result.type)
        assertEquals(1, result.lines.size)

        val line = result.lines[0]
        assertEquals(10000L, line.timeMs)
        assertEquals(4000L, line.durationMs)
        assertEquals("Hello world", line.text)
        assertEquals(2, line.syllabus.size)

        val syllable1 = line.syllabus[0]
        assertEquals("Hello ", syllable1.text)
        assertEquals(10000L, syllable1.timeMs)
        assertEquals(500L, syllable1.durationMs)

        val syllable2 = line.syllabus[1]
        assertEquals("world", syllable2.text)
        assertEquals(10500L, syllable2.timeMs)
        assertEquals(500L, syllable2.durationMs)
    }

    @Test
    fun testParseEmptyTtml() {
        val result = TtmlParser.parseTtml("")

        assertNotNull(result)
        assertEquals(0, result.lines.size)
    }

    @Test
    fun testParseTimeFormats() {
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml">
              <body>
                <div>
                  <p begin="01:30:45.500" end="01:30:50.000">
                    <span begin="01:30:45.500" end="01:30:46.000">Test</span>
                  </p>
                  <p begin="05:30.250" end="05:35.000">
                    <span begin="05:30.250" end="05:31.000">Test2</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml)

        assertEquals(2, result.lines.size)

        // Las líneas se devuelven ordenadas cronológicamente, así que 5:30.250
        // (MM:SS.mmm, 330250 ms) queda antes que 1:30:45.500 (HH:MM:SS.mmm, 5445500 ms).
        assertEquals(
            listOf(330250L, 5445500L),
            result.lines.map { it.timeMs },
        )
    }

    @Test
    fun testAgentAlignment() {
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml" 
                xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                itunes:timing="Word">
              <body>
                <div>
                  <p begin="00:00:10.000" end="00:00:14.000" ttm:agent="v1">
                    <span begin="00:00:10.000" end="00:00:14.000">Line 1</span>
                  </p>
                  <p begin="00:00:15.000" end="00:00:19.000" ttm:agent="v2">
                    <span begin="00:00:15.000" end="00:00:19.000">Line 2</span>
                  </p>
                  <p begin="00:00:20.000" end="00:00:24.000" ttm:agent="v3">
                    <span begin="00:00:20.000" end="00:00:24.000">Line 3</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml)

        assertNotNull(result)
        assertEquals(3, result.lines.size)

        // v1 -> LEFT
        assertEquals("v1", result.lines[0].agent)
        assertEquals(TtmlAlignment.LEFT, result.lines[0].alignment)

        // v2 -> RIGHT
        assertEquals("v2", result.lines[1].agent)
        assertEquals(TtmlAlignment.RIGHT, result.lines[1].alignment)

        // v3 -> LEFT
        assertEquals("v3", result.lines[2].agent)
        assertEquals(TtmlAlignment.LEFT, result.lines[2].alignment)
    }

    @Test
    fun testAppleBareSecondTimestamps() {
        // Apple Music emite los tiempos anteriores al primer minuto como segundos
        // sin métrica ("20.333") y, a partir del minuto, como MM:SS.mmm ("1:04.896").
        // Ambos formatos deben resolverse a milisegundos absolutos.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                itunes:timing="Word">
              <body dur="3:51.000">
                <div begin="20.333" end="49.692" itunes:songPart="Verse">
                  <p begin="20.333" end="21.719" itunes:key="L1" ttm:agent="v1" xml:space="preserve">
                    <span begin="20.333" end="21.719" xml:space="preserve">Midnight</span>
                  </p>
                  <p begin="59.818" end="1:04.896" itunes:key="L10" ttm:agent="v1" xml:space="preserve">
                    <span begin="59.818" end="1:00.182" xml:space="preserve">You </span><span begin="1:00.182" end="1:00.433" xml:space="preserve">got </span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml)

        assertEquals(2, result.lines.size)

        // Segundos sin métrica: 20.333 s = 20333 ms (redondeado, no truncado)
        assertEquals(20333L, result.lines[0].timeMs)
        assertEquals(1386L, result.lines[0].durationMs)

        // Línea que cruza el minuto: inicio en segundos, fin en MM:SS.mmm
        assertEquals(59818L, result.lines[1].timeMs)
        assertEquals(5078L, result.lines[1].durationMs)

        val syllables = result.lines[1].syllabus
        assertEquals(2, syllables.size)
        assertEquals(59818L, syllables[0].timeMs)
        assertEquals(364L, syllables[0].durationMs)
        assertEquals(60182L, syllables[1].timeMs)
        assertEquals(251L, syllables[1].durationMs)
    }

    @Test
    fun testLinesAreSortedChronologicallyAcrossDivs() {
        // Apple TTML puede traer un <div> por voz, cada uno con su propia
        // timeline. Si el documento no viene en orden cronológico, las líneas
        // deben quedar ordenadas por tiempo para que la línea activa
        // (indexOfLast { timeMs <= currentPosition }) sea siempre la correcta.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                itunes:timing="Word">
              <body>
                <div>
                  <p begin="5.000" end="6.000" ttm:agent="v2">
                    <span begin="5.000" end="6.000">Second voice</span>
                  </p>
                </div>
                <div>
                  <p begin="2.000" end="3.000" ttm:agent="v1">
                    <span begin="2.000" end="3.000">First voice</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml)

        assertEquals(2, result.lines.size)
        assertEquals(2000L, result.lines[0].timeMs)
        assertEquals("First voice", result.lines[0].text)
        assertEquals(5000L, result.lines[1].timeMs)
        assertEquals("Second voice", result.lines[1].text)
    }

    @Test
    fun testNoAgentAlignment() {
        // TTML sin ttm:agent debe tener alineación LEFT (por defecto)
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml" 
                xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                itunes:timing="Word">
              <body>
                <div>
                  <p begin="00:00:10.000" end="00:00:14.000">
                    <span begin="00:00:10.000" end="00:00:14.000">Line sin agente</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml)

        assertNotNull(result)
        assertEquals(1, result.lines.size)

        // Sin agente -> LEFT
        assertNull(result.lines[0].agent)
        assertEquals(TtmlAlignment.LEFT, result.lines[0].alignment)
    }

    @Test
    fun testAppleMusicTranslationsMappedByKeyAndExactLocale() {
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                xml:lang="en"
                itunes:timing="Word">
              <head>
                <metadata>
                  <iTunesMetadata xmlns="http://music.apple.com/lyric-ttml-internal">
                    <translations>
                      <translation type="subtitle" xml:lang="es-419">
                        <text for="L1">Hola mundo</text>
                        <text for="L2">Buenas noches</text>
                      </translation>
                      <translation type="subtitle" xml:lang="es-MX">
                        <text for="L1">Qué onda mundo</text>
                        <text for="L2">Buenas noches</text>
                      </translation>
                      <translation type="subtitle" xml:lang="es">
                        <text for="L1">Hola a todos</text>
                        <text for="L2">Buenas noches</text>
                      </translation>
                    </translations>
                  </iTunesMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="00:00:01.000" end="00:00:03.000" itunes:key="L1">
                    <span begin="00:00:01.000" end="00:00:02.000">Hello </span>
                    <span begin="00:00:02.000" end="00:00:03.000">world</span>
                  </p>
                  <p begin="00:00:04.000" end="00:00:06.000" itunes:key="L2">
                    <span begin="00:00:04.000" end="00:00:06.000">Good night</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val exactMatch = TtmlParser.parseTtml(ttml, preferredLocaleTag = "es-MX")
        assertEquals("en", exactMatch.metadata.language)
        assertEquals("Qué onda mundo", exactMatch.lines[0].translation)
        assertEquals("Buenas noches", exactMatch.lines[1].translation)

        val baseMatchPreferringExactBase = TtmlParser.parseTtml(ttml, preferredLocaleTag = "es-AR")
        assertEquals("Hola a todos", baseMatchPreferringExactBase.lines[0].translation)

        val regionalOnlyTtml =
            ttml.replace(
                Regex("""<translation type="subtitle" xml:lang="es">.*?</translation>""", RegexOption.DOT_MATCHES_ALL),
                "",
            )
        val regionalMatch = TtmlParser.parseTtml(regionalOnlyTtml, preferredLocaleTag = "es")
        assertEquals("Hola mundo", regionalMatch.lines[0].translation)
    }

    @Test
    fun testTranslationFallbackOrderAndSkippingSongLanguage() {
        fun buildTtml(songLang: String, translations: List<Pair<String, String>>): String {
            val translationBlocks =
                translations.joinToString("\n") { (lang, text) ->
                    """<translation xml:lang="$lang"><text for="L1">$text</text></translation>"""
                }
            return """
                <?xml version="1.0" encoding="UTF-8"?>
                <tt xmlns="http://www.w3.org/ns/ttml"
                    xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                    xml:lang="$songLang"
                    itunes:timing="Word">
                  <head>
                    <metadata>
                      <iTunesMetadata xmlns="http://music.apple.com/lyric-ttml-internal">
                        <translations>
                          $translationBlocks
                        </translations>
                      </iTunesMetadata>
                    </metadata>
                  </head>
                  <body>
                    <div>
                      <p begin="1.000" end="2.000" itunes:key="L1">
                        <span begin="1.000" end="2.000">Lyric</span>
                      </p>
                    </div>
                  </body>
                </tt>
                """.trimIndent().trim()
        }

        // Locale fr-FR absent: prefers en over es and de
        val enPreferred =
            TtmlParser.parseTtml(
                buildTtml("ko", listOf("de" to "Deutsch", "es" to "Español", "en" to "English")),
                preferredLocaleTag = "fr-FR",
            )
        assertEquals("English", enPreferred.lines[0].translation)

        // Locale fr-FR and en absent: prefers es over de
        val esPreferred =
            TtmlParser.parseTtml(
                buildTtml("ko", listOf("de" to "Deutsch", "es" to "Español")),
                preferredLocaleTag = "fr-FR",
            )
        assertEquals("Español", esPreferred.lines[0].translation)

        // Locale fr-FR, en, es absent: picks first available in document order
        val firstAvailable =
            TtmlParser.parseTtml(
                buildTtml("ko", listOf("de" to "Deutsch", "ja" to "日本語")),
                preferredLocaleTag = "fr-FR",
            )
        assertEquals("Deutsch", firstAvailable.lines[0].translation)

        // Song language is en, translations are [en, es], locale fr-FR -> skips en and picks es
        val skipSongLang =
            TtmlParser.parseTtml(
                buildTtml("en", listOf("en" to "English", "es" to "Español")),
                preferredLocaleTag = "fr-FR",
            )
        assertEquals("Español", skipSongLang.lines[0].translation)
    }

    @Test
    fun testNestedBackgroundSpanInsideTranslationText() {
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:itunes="http://music.apple.com/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                xml:lang="en">
              <head>
                <metadata>
                  <iTunesMetadata xmlns="http://music.apple.com/lyric-ttml-internal">
                    <translations>
                      <translation xml:lang="es">
                        <text for="L1">Te quiero<span ttm:role="x-bg">(sí, sí)</span></text>
                        <text for="L2">Nunca me dejes <span ttm:role="x-bg">(oh no)</span> sola</text>
                      </translation>
                    </translations>
                  </iTunesMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="1.000" end="2.000" itunes:key="L1">
                    <span begin="1.000" end="2.000">I love you</span>
                  </p>
                  <p begin="3.000" end="4.000" itunes:key="L2">
                    <span begin="3.000" end="4.000">Never leave me</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "es")
        assertEquals("Te quiero (sí, sí)", result.lines[0].translation)
        assertEquals("Nunca me dejes (oh no) sola", result.lines[1].translation)
    }

    @Test
    fun testAlternateItunesExtensionsNamespaceForKey() {
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:itunes="http://itunes.apple.com/lyric-ttml-extensions"
                xml:lang="en">
              <head>
                <metadata>
                  <iTunesMetadata xmlns="http://itunes.apple.com/lyric-ttml-extensions">
                    <translations>
                      <translation xml:lang="es">
                        <text for="L1">Luz de luna</text>
                      </translation>
                    </translations>
                  </iTunesMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="1.000" end="2.000" itunes:key="L1">
                    <span begin="1.000" end="2.000">Moonlight</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "es-ES")
        assertEquals("Luz de luna", result.lines[0].translation)
    }

    @Test
    fun testInlineTranslationFallbackDoesNotPolluteLineOrSyllabus() {
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                xml:lang="en">
              <body>
                <div>
                  <p begin="1.000" end="3.000">
                    <span begin="1.000" end="1.500">Hello </span>
                    <span ttm:role="x-translation">Hola <span ttm:role="x-bg">(ey)</span></span>
                    <span begin="1.500" end="2.000">world</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "es")
        assertEquals(1, result.lines.size)
        val line = result.lines[0]
        assertEquals("Hello world", line.text)
        assertEquals(2, line.syllabus.size)
        assertEquals("Hola (ey)", line.translation)
    }

    @Test
    fun testTtmlCacheKeyDiffersAcrossLocales() {
        val keyEn = TtmlCache.keyForFile("/music/song.ttml", 123456L, "en-US")
        val keyEs = TtmlCache.keyForFile("/music/song.ttml", 123456L, "es-MX")
        val keyEsNormalized = TtmlCache.keyForFile("/music/song.ttml", 123456L, "ES_mx")

        assertNotEquals(keyEn, keyEs)
        assertEquals(keyEs, keyEsNormalized)
    }
}
