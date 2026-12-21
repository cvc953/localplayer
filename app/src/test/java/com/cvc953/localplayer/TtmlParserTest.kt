package com.cvc953.localplayer

import android.content.Context
import com.cvc953.localplayer.model.TtmlAlignment
import com.cvc953.localplayer.model.TtmlLine
import com.cvc953.localplayer.model.TtmlLyrics
import com.cvc953.localplayer.model.TtmlMetadata
import com.cvc953.localplayer.model.TtmlSyllable
import com.cvc953.localplayer.util.TtmlCache
import com.cvc953.localplayer.util.TtmlParser
import io.mockk.every
import io.mockk.mockk
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @Test
    fun testSourceMetadataTransliterationsMappedByKeyWithNestedSpans() {
        // Estructura real (Red Velvet - Cosmic.ttml): <sourceMetadata> del namespace LRC
        // contiene <translations>, <songwriters> y <transliterations>. El texto de la
        // transliteración vive dentro de <span> anidados, así que hay que leerlo con
        // readElementText (depth-aware); nextText() lanzaría excepción con spans anidados.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:lrc="http://lrc.red/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                xml:lang="ko"
                lrc:timing="Word">
              <head>
                <metadata>
                  <sourceMetadata xmlns="http://lrc.red/lyric-ttml-internal" leadingSilence="0.180">
                    <translations>
                      <translation type="subtitle" xml:lang="en-US">
                        <text for="L1">Isolated star, that funny story (It's electric)</text>
                        <text for="L2">That noisy landing</text>
                      </translation>
                    </translations>
                    <songwriters>
                      <songwriter>Adrian McKinnon</songwriter>
                    </songwriters>
                    <transliterations>
                      <transliteration automaticallyCreated="true" xml:lang="ko-Latn">
                        <text for="L1"><span begin="00:08.04" end="00:08.60">oe ttan </span> <span begin="00:08.60" end="00:08.97">byeol </span> <span begin="00:08.97" end="00:10.02">geu </span><span begin="00:10.02" end="00:12.21">Funny story </span><span ttm:role="x-bg"><span begin="00:11.23" end="00:11.43">(It's </span> <span begin="00:11.43" end="00:12.21">electric)</span></span></text>
                        <text for="L2"><span begin="00:12.45" end="00:12.63">geu </span> <span begin="00:12.63" end="00:13.70">so ran seu reon </span><span>Landing</span></text>
                      </transliteration>
                    </transliterations>
                  </sourceMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="00:08.04" end="00:12.21" lrc:key="L1">
                    <span begin="00:08.04" end="00:12.21">외딴 별 그 Funny story(It's electric)</span>
                  </p>
                  <p begin="00:12.45" end="00:14.54">
                    <span begin="00:12.45" end="00:14.54">그 소란스러운 Landing</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "en-US")

        assertEquals(2, result.lines.size)
        val keyed = result.lines[0]
        assertEquals("Isolated star, that funny story (It's electric)", keyed.translation)
        // Espacios internos de los spans preservados (colapsados a uno solo), extremos recortados
        assertEquals("oe ttan byeol geu Funny story (It's electric)", keyed.transliteration)

        // Sin lrc:key no hay traducción ni transliteración
        val unkeyed = result.lines[1]
        assertNull(unkeyed.translation)
        assertNull(unkeyed.transliteration)
    }

    @Test
    fun testTransliterationPrefersSongBaseLanguageOverFirstAvailable() {
        // El primer transliteration del documento no es necesariamente el correcto:
        // con la canción en "ko", ko-Latn debe ganar aunque ja-Latn venga primero.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:lrc="http://lrc.red/lyric-ttml-internal"
                xml:lang="ko"
                lrc:timing="Word">
              <head>
                <metadata>
                  <sourceMetadata xmlns="http://lrc.red/lyric-ttml-internal">
                    <transliterations>
                      <transliteration xml:lang="ja-Latn">
                        <text for="L1"><span>kyosei hoshi no monogatari</span></text>
                      </transliteration>
                      <transliteration xml:lang="ko-Latn">
                        <text for="L1"><span>oe ttan byeol geu monogatari</span></text>
                      </transliteration>
                    </transliterations>
                  </sourceMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="1.000" end="2.000" lrc:key="L1">
                    <span begin="1.000" end="2.000">외딴 별 그 이야기</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "en-US")

        assertEquals("oe ttan byeol geu monogatari", result.lines[0].transliteration)
    }

    @Test
    fun testTtmlCacheRoundTripPreservesTransliteration() {
        // La caché en disco ya sabe leer/escribir "transliteration": este test la
        // protege para que un schema bump futuro nunca rompa el round-trip.
        val tempDir = Files.createTempDirectory("ttml-cache-test").toFile()
        val context = mockk<Context>(relaxed = true)
        every { context.cacheDir } returns tempDir

        val lyrics =
            TtmlLyrics(
                type = "Word",
                metadata = TtmlMetadata(language = "ko"),
                lines =
                    listOf(
                        TtmlLine(
                            timeMs = 8040L,
                            durationMs = 560L,
                            text = "외딴 별 그 Funny story(It's electric)",
                            translation = "Isolated star, that funny story (It's electric)",
                            transliteration = "oe ttan byeol geu Funny story (It's electric)",
                        ),
                    ),
            )

        TtmlCache.saveCached(context, "roundtrip.json", lyrics)
        val loaded = TtmlCache.loadCached(context, "roundtrip.json")

        assertNotNull(loaded)
        assertEquals("oe ttan byeol geu Funny story (It's electric)", loaded!!.lines[0].transliteration)
        assertEquals("Isolated star, that funny story (It's electric)", loaded.lines[0].translation)
    }

    @Test
    fun testTransliterationTimedSpansProduceSyllabusWithBackground() {
        // Estructura real (Red Velvet - Cosmic.ttml): los <span begin/end> del
        // <text> de transliteración espejan los tiempos de la línea original,
        // y un wrapper <span ttm:role="x-bg"> marca sus spans internos como
        // background. Los nodos whitespace entre spans no generan sílaba.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:lrc="http://lrc.red/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                xml:lang="ko"
                lrc:timing="Word">
              <head>
                <metadata>
                  <sourceMetadata xmlns="http://lrc.red/lyric-ttml-internal" leadingSilence="0.180">
                    <translations>
                      <translation type="subtitle" xml:lang="en-US">
                        <text for="L1">Isolated star, that funny story (It's electric)</text>
                      </translation>
                    </translations>
                    <transliterations>
                      <transliteration automaticallyCreated="true" xml:lang="ko-Latn">
                        <text for="L1"><span begin="00:08.04" end="00:08.60">oe ttan </span> <span begin="00:08.60" end="00:08.97">byeol </span> <span begin="00:08.97" end="00:10.02">geu </span><span begin="00:10.02" end="00:12.21">Funny story </span><span ttm:role="x-bg"><span begin="00:11.23" end="00:11.43">(It's </span> <span begin="00:11.43" end="00:12.21">electric)</span></span></text>
                      </transliteration>
                    </transliterations>
                  </sourceMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="00:08.04" end="00:12.21" lrc:key="L1">
                    <span begin="00:08.04" end="00:12.21">외딴 별 그 Funny story(It's electric)</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "en-US")

        assertEquals(1, result.lines.size)
        val keyed = result.lines[0]
        // El string estático sigue poblado (fallback + texto de referencia)
        assertEquals("oe ttan byeol geu Funny story (It's electric)", keyed.transliteration)
        assertEquals("Isolated star, that funny story (It's electric)", keyed.translation)

        val syllabus = keyed.transliterationSyllabus
        assertEquals(6, syllabus.size)

        assertEquals("oe ttan ", syllabus[0].text)
        assertEquals(8040L, syllabus[0].timeMs)
        assertEquals(560L, syllabus[0].durationMs)
        assertFalse(syllabus[0].isBackground)

        assertEquals("byeol ", syllabus[1].text)
        assertEquals(8600L, syllabus[1].timeMs)
        assertEquals(370L, syllabus[1].durationMs)
        assertFalse(syllabus[1].isBackground)

        assertEquals("geu ", syllabus[2].text)
        assertEquals(8970L, syllabus[2].timeMs)
        assertEquals(1050L, syllabus[2].durationMs)

        assertEquals("Funny story ", syllabus[3].text)
        assertEquals(10020L, syllabus[3].timeMs)
        assertEquals(2190L, syllabus[3].durationMs)

        // Spans bajo el wrapper x-bg → isBackground = true
        assertEquals("(It's ", syllabus[4].text)
        assertEquals(11230L, syllabus[4].timeMs)
        assertEquals(200L, syllabus[4].durationMs)
        assertTrue(syllabus[4].isBackground)

        assertEquals("electric)", syllabus[5].text)
        assertEquals(11430L, syllabus[5].timeMs)
        assertEquals(780L, syllabus[5].durationMs)
        assertTrue(syllabus[5].isBackground)
    }

    @Test
    fun testTransliterationWithoutTimedSpansLeavesSyllabusEmpty() {
        // Fallback estático: <text> sin spans begin/end → syllabus vacío y el
        // string de transliteración queda poblado para el Text de respaldo.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:lrc="http://lrc.red/lyric-ttml-internal"
                xml:lang="ko"
                lrc:timing="Word">
              <head>
                <metadata>
                  <sourceMetadata xmlns="http://lrc.red/lyric-ttml-internal">
                    <transliterations>
                      <transliteration xml:lang="ko-Latn">
                        <text for="L1"><span>oe ttan byeol geu monogatari</span></text>
                      </transliteration>
                    </transliterations>
                  </sourceMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="1.000" end="2.000" lrc:key="L1">
                    <span begin="1.000" end="2.000">외딴 별 그 이야기</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "en-US")

        assertEquals(1, result.lines.size)
        val line = result.lines[0]
        assertEquals("oe ttan byeol geu monogatari", line.transliteration)
        assertTrue(line.transliterationSyllabus.isEmpty())
    }

    @Test
    fun testTtmlCacheRoundTripPreservesTransliterationSyllabus() {
        // La caché en disco debe reconstruir la sílaba temporizada de la
        // transliteración sin pérdida (incluido isBackground).
        val tempDir = Files.createTempDirectory("ttml-cache-test").toFile()
        val context = mockk<Context>(relaxed = true)
        every { context.cacheDir } returns tempDir

        val lyrics =
            TtmlLyrics(
                type = "Word",
                metadata = TtmlMetadata(language = "ko"),
                lines =
                    listOf(
                        TtmlLine(
                            timeMs = 8040L,
                            durationMs = 4170L,
                            text = "외딴 별 그 Funny story(It's electric)",
                            transliteration = "oe ttan byeol geu Funny story (It's electric)",
                            transliterationSyllabus =
                                listOf(
                                    TtmlSyllable(text = "oe ttan ", timeMs = 8040L, durationMs = 560L),
                                    TtmlSyllable(text = "byeol ", timeMs = 8600L, durationMs = 370L),
                                    TtmlSyllable(
                                        text = "(It's ",
                                        timeMs = 11230L,
                                        durationMs = 200L,
                                        isBackground = true,
                                    ),
                                    TtmlSyllable(
                                        text = "electric)",
                                        timeMs = 11430L,
                                        durationMs = 780L,
                                        isBackground = true,
                                    ),
                                ),
                        ),
                    ),
            )

        TtmlCache.saveCached(context, "roundtrip-transliteration-syllabus.json", lyrics)
        val loaded = TtmlCache.loadCached(context, "roundtrip-transliteration-syllabus.json")

        assertNotNull(loaded)
        assertEquals(4, loaded!!.lines[0].transliterationSyllabus.size)
        assertEquals(lyrics.lines[0].transliterationSyllabus, loaded.lines[0].transliterationSyllabus)
    }

    @Test
    fun testRedundantTransliterationEqualToOriginalIsSuppressed() {
        // Ejemplo real "Thunder!": la transliteración dice exactamente lo mismo
        // que el original. Aunque difieran en casing y espacios (original
        // "1!2!3!  THUNDER!" con doble espacio vs transliteración
        // "1!2!3! thunder!"), la normalización debe igualarlas y descartar
        // la pronunciación para no mostrar dos veces la misma letra.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:lrc="http://lrc.red/lyric-ttml-internal"
                xmlns:ttm="http://www.w3.org/ns/ttml#metadata"
                xml:lang="en"
                lrc:timing="Word">
              <head>
                <metadata>
                  <sourceMetadata xmlns="http://lrc.red/lyric-ttml-internal">
                    <translations>
                      <translation type="subtitle" xml:lang="es">
                        <text for="L1">1!2!3! trueno</text>
                      </translation>
                    </translations>
                    <transliterations>
                      <transliteration automaticallyCreated="true" xml:lang="en-Latn">
                        <text for="L1"><span begin="00:01.00" end="00:01.50">1!2!3! </span><span begin="00:01.50" end="00:02.00">thunder!</span></text>
                      </transliteration>
                    </transliterations>
                  </sourceMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="00:01.00" end="00:02.00" lrc:key="L1">
                    <span begin="00:01.00" end="00:02.00">1!2!3!  THUNDER!</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "en-US")

        assertEquals(1, result.lines.size)
        val line = result.lines[0]
        assertEquals("1!2!3! THUNDER!", line.text)
        // La traducción no se ve afectada por la supresión
        assertEquals("1!2!3! trueno", line.translation)
        // La transliteración idéntica al original se descarta (string y sílabas)
        assertNull(line.transliteration)
        assertTrue(line.transliterationSyllabus.isEmpty())
    }

    @Test
    fun testDistinctTransliterationKeepsStringAndSyllabus() {
        // Contador ejemplo: original en japonés vs romanización distinta
        // ("bari san boku wa bari san") → la pronunciación se conserva
        // con su string y sus sílabas temporizadas intactos.
        val ttml =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <tt xmlns="http://www.w3.org/ns/ttml"
                xmlns:lrc="http://lrc.red/lyric-ttml-internal"
                xml:lang="ja"
                lrc:timing="Word">
              <head>
                <metadata>
                  <sourceMetadata xmlns="http://lrc.red/lyric-ttml-internal">
                    <transliterations>
                      <transliteration xml:lang="ja-Latn">
                        <text for="L1"><span begin="00:01.00" end="00:01.50">bari san </span><span begin="00:01.50" end="00:02.00">boku wa </span><span begin="00:02.00" end="00:02.50">bari san</span></text>
                      </transliteration>
                    </transliterations>
                  </sourceMetadata>
                </metadata>
              </head>
              <body>
                <div>
                  <p begin="00:01.00" end="00:02.50" lrc:key="L1">
                    <span begin="00:01.00" end="00:02.50">バリ3 僕はバリ3</span>
                  </p>
                </div>
              </body>
            </tt>
            """.trimIndent()

        val result = TtmlParser.parseTtml(ttml, preferredLocaleTag = "en-US")

        assertEquals(1, result.lines.size)
        val line = result.lines[0]
        assertEquals("バリ3 僕はバリ3", line.text)
        assertEquals("bari san boku wa bari san", line.transliteration)

        val syllabus = line.transliterationSyllabus
        assertEquals(3, syllabus.size)
        assertEquals("bari san ", syllabus[0].text)
        assertEquals(1000L, syllabus[0].timeMs)
        assertEquals(500L, syllabus[0].durationMs)
    }
}
