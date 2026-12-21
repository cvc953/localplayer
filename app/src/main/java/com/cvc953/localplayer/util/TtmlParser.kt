package com.cvc953.localplayer.util

import androidx.compose.ui.text.input.TransformedText
import com.cvc953.localplayer.model.TtmlLine
import com.cvc953.localplayer.model.TtmlLyrics
import com.cvc953.localplayer.model.TtmlMetadata
import com.cvc953.localplayer.model.TtmlSyllable
import com.cvc953.localplayer.model.alignmentFromAgent
import java.util.Locale
import kotlin.math.roundToLong
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

/**
 * Parser para archivos TTML (Timed Text Markup Language)
 * Basado en el formato de Apple Music
 */
object TtmlParser {
    private const val NS_ITUNES = "http://music.apple.com/lyric-ttml-internal"
    private const val NS_ITUNES_EXT = "http://itunes.apple.com/lyric-ttml-extensions"
    private const val NS_TTM = "http://www.w3.org/ns/ttml#metadata"
    private const val NS_XML = "http://www.w3.org/XML/1998/namespace"
    private const val NS_LRC = "http://lrc.red/lyric-ttml-internal"

    private data class ParsedLine(
        val line: TtmlLine,
        val itunesKey: String? = null,
        val lrcKey: String? = null,
        val inlineTranslation: String? = null,
    )

    // Reuse factory to avoid expensive re-instantiation
    private val factory: XmlPullParserFactory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }

    // Simple in-memory cache keyed by locale and TTML content fingerprint
    private val cache = mutableMapOf<String, TtmlLyrics>()

    val dashChars = setOf('-', '\u2013', '\u2014', '\u2010')
    val spaceChars = setOf(' ', '\u0020', '\u3000')

    fun parseTtml(
        content: String,
        preferredLocaleTag: String = Locale.getDefault().toLanguageTag(),
    ): TtmlLyrics {
        val normalizedLocale = normalizeLanguageTag(preferredLocaleTag)
        // Include normalized locale in cache key so locale changes do not return stale translations
        val key = "$normalizedLocale|${content.hashCode()}|${content.length}"
        synchronized(cache) {
            cache[key]?.let { return it }
        }

        val parser = factory.newPullParser()
        parser.setInput(content.reader())

        val result = parseTtmlDocument(parser, normalizedLocale)

        synchronized(cache) {
            // keep cache bounded
            if (cache.size > 50) cache.clear()
            cache[key] = result
        }

        return result
    }

    private fun parseTtmlDocument(
        parser: XmlPullParser,
        normalizedLocale: String,
    ): TtmlLyrics {
        val metadata = TtmlMetadata()
        val parsedLines = mutableListOf<ParsedLine>()
        val translationsByLang = LinkedHashMap<String, MutableMap<String, String>>()
        val transliterationsByLang = LinkedHashMap<String, MutableMap<String, String>>()
        // Sílabas temporizadas de cada <text> de transliteración, por idioma y key
        val transliterationSyllabusByLang = LinkedHashMap<String, MutableMap<String, List<TtmlSyllable>>>()
        var timingMode = "Word"
        var rootLanguage = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "tt" -> {
                            // Get timing mode and optional root language from <tt>
                            timingMode = parser.getAttributeValue(NS_ITUNES, "timing") ?: "Word"
                            rootLanguage = getXmlLangAttribute(parser)?.trim().orEmpty()
                        }

                        "head" -> {
                            parseHead(parser, metadata, translationsByLang, transliterationsByLang, transliterationSyllabusByLang)
                        }

                        "div" -> {
                            // Parse lyrics lines within div
                            parsedLines.addAll(parseDiv(parser))
                        }
                    }
                }
            }
            eventType = parser.next()
        }

        if (metadata.language.isBlank() && rootLanguage.isNotEmpty()) {
            metadata.language = rootLanguage
        }

        val selectedTranslations =
            selectTranslationLanguage(
                translationsByLang = translationsByLang,
                preferredLocaleTag = normalizedLocale,
                songLanguageTag = metadata.language,
            )?.let { translationsByLang[it] }

        // Transliteración (romanización): preferir el idioma base de la canción
        // (ko → ko-Latn) y, si no hay coincidencia, el primero disponible.
        val selectedTransliterationLang =
            selectTransliterationLanguage(
                transliterationsByLang = transliterationsByLang,
                songLanguageTag = metadata.language,
            )
        val selectedTransliterations = selectedTransliterationLang?.let { transliterationsByLang[it] }
        // Sílabas temporizadas del mismo idioma seleccionado (misma key por línea)
        val selectedTransliterationSyllabus = selectedTransliterationLang?.let { transliterationSyllabusByLang[it] }

        val lines =
            parsedLines.map { parsed ->
                val translationKey = parsed.itunesKey ?: parsed.lrcKey
                val translation =
                    translationKey
                        ?.let { key -> selectedTranslations?.get(key) }
                        ?.trim()
                        ?.ifEmpty { null }
                        ?: parsed.inlineTranslation
                val transliteration =
                    translationKey
                        ?.let { key -> selectedTransliterations?.get(key) }
                        ?.trim()
                        ?.ifEmpty { null }
                // Pronunciación sincronizada: mismos tiempos que los spans del <text>
                val transliterationSyllabus =
                    translationKey
                        ?.let { key -> selectedTransliterationSyllabus?.get(key) }
                        ?: emptyList()
                // Pronunciación redundante: si la transliteración dice lo mismo
                // que el original (ignorando mayúsculas y espacios), se descarta
                // —string y sílabas— para no mostrar dos veces la misma letra.
                // Se resuelve en el parser (no en la vista) para que la caché no
                // guarde nada redundante y todos los consumidores se beneficien.
                val isRedundantTransliteration =
                    transliteration != null &&
                        normalizeForComparison(transliteration) == normalizeForComparison(parsed.line.text)
                val effectiveTransliteration = if (isRedundantTransliteration) null else transliteration
                val effectiveTransliterationSyllabus =
                    if (isRedundantTransliteration) emptyList() else transliterationSyllabus
                when {
                    translation != null && effectiveTransliteration != null ->
                        parsed.line.copy(
                            translation = translation,
                            transliteration = effectiveTransliteration,
                            transliterationSyllabus = effectiveTransliterationSyllabus,
                        )

                    translation != null ->
                        parsed.line.copy(
                            translation = translation,
                            transliterationSyllabus = effectiveTransliterationSyllabus,
                        )

                    effectiveTransliteration != null ->
                        parsed.line.copy(
                            transliteration = effectiveTransliteration,
                            transliterationSyllabus = effectiveTransliterationSyllabus,
                        )

                    else -> parsed.line
                }
            }

        // --- Ordenar cronológicamente ---
        // Un TTML puede traer un <div> por voz, cada uno con su propia timeline.
        // Sin ordenar, indexOfLast { timeMs <= currentPosition } en la vista
        // elige una línea del bloque equivocado y el resaltado salta o se atrasa.
        // sortedBy es estable: con tiempos iguales se respeta el orden del documento.
        val orderedLines = lines.sortedBy { it.timeMs }

        // --- Unir palabras entre líneas (palabras partidas) ---
        val joinedLines = orderedLines.toMutableList()
        for (i in 1 until joinedLines.size) {
            val prevLine = joinedLines[i - 1]
            val currLine = joinedLines[i]
            if (prevLine.syllabus.isNotEmpty() && currLine.syllabus.isNotEmpty()) {
                val lastPrev = prevLine.syllabus.last()
                val firstCurr = currLine.syllabus.first()

                // Si la última sílaba de la línea anterior y la primera de la actual no terminan ni empiezan con espacio, es una palabra partida
                if (!spaceChars.contains(lastPrev.text.lastOrNull()) && spaceChars.contains(firstCurr.text.firstOrNull()) &&
                    !dashChars.contains(lastPrev.text.lastOrNull())
                ) {
                    // Marcar la primera sílaba de la línea actual como continuación de palabra
                    val newFirst = firstCurr.copy(continuesWord = true)
                    val newSyllabus = currLine.syllabus.toMutableList()
                    newSyllabus[0] = newFirst
                    joinedLines[i] = currLine.copy(syllabus = newSyllabus)
                }
            }
        }

        return TtmlLyrics(
            type = timingMode,
            metadata = metadata,
            lines = joinedLines,
        )
    }

    private fun parseDiv(parser: XmlPullParser): List<ParsedLine> {
        val lines = mutableListOf<ParsedLine>()
        var depth = 1

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "p") {
                        parseParagraph(parser)?.let { lines.add(it) }
                    } else {
                        depth++
                    }
                }

                XmlPullParser.END_TAG -> {
                    if (parser.name == "div") {
                        depth--
                    }
                }
            }
        }
        return lines
    }

    /**
     * Parsea el <head> del TTML para extraer metadatos.
     */
    private fun parseHead(
        parser: XmlPullParser,
        metadata: TtmlMetadata,
        translationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        transliterationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        transliterationSyllabusByLang: LinkedHashMap<String, MutableMap<String, List<TtmlSyllable>>>,
    ) {
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "metadata") {
                parseMetadata(parser, metadata, translationsByLang, transliterationsByLang, transliterationSyllabusByLang)
            } else if (parser.eventType == XmlPullParser.END_TAG && parser.name == "head") {
                return
            }
        }
    }

    /**
     * Parsea los elementos dentro de <metadata> buscando etiquetas
     * en el namespace ttm (http://www.w3.org/ns/ttml#metadata):
     *   <ttm:title>, <ttm:artist>, <ttm:album>,
     *   <ttm:lang>, <ttm:source>
     * así como <songwriters> con múltiples <writer> hijos.
     */
    private fun parseMetadata(
        parser: XmlPullParser,
        metadata: TtmlMetadata,
        translationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        transliterationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        transliterationSyllabusByLang: LinkedHashMap<String, MutableMap<String, List<TtmlSyllable>>>,
    ) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "title" -> if (parser.namespace == NS_TTM) metadata.title = parser.nextText().trim() else depth++
                        "artist" -> if (parser.namespace == NS_TTM) metadata.artist = parser.nextText().trim() else depth++
                        "album" -> if (parser.namespace == NS_TTM) metadata.album = parser.nextText().trim() else depth++
                        "lang" -> if (parser.namespace == NS_TTM) metadata.language = parser.nextText().trim() else depth++
                        "source" -> if (parser.namespace == NS_TTM) metadata.source = parser.nextText().trim() else depth++
                        "songwriters" -> parseSongwriters(parser, metadata)
                        "iTunesMetadata" -> parseITunesMetadata(parser, metadata, translationsByLang)
                        "sourceMetadata" ->
                            parseSourceMetadata(
                                parser,
                                translationsByLang,
                                transliterationsByLang,
                                transliterationSyllabusByLang,
                            )

                        else -> depth++
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }
    }

    /**
     * Parses Apple Music <iTunesMetadata> regardless of namespace, extracting
     * <translations> and preserving nested <songwriters> metadata.
     */
    private fun parseITunesMetadata(
        parser: XmlPullParser,
        metadata: TtmlMetadata,
        translationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
    ) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "translations" -> parseTranslations(parser, translationsByLang)
                        "songwriters" -> parseSongwriters(parser, metadata)
                        else -> depth++
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }
    }

    /**
     * Parses <sourceMetadata> from the LRC namespace, extracting
     * <translations> and <transliteration> elements with xml:lang attributes.
     * This handles Apple Music-style TTML where translations and transliterations
     * are in <sourceMetadata xmlns="http://lrc.red/lyric-ttml-internal">
     */
    private fun parseSourceMetadata(
        parser: XmlPullParser,
        translationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        transliterationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        transliterationSyllabusByLang: LinkedHashMap<String, MutableMap<String, List<TtmlSyllable>>>,
    ) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "translations" -> parseTranslations(parser, translationsByLang)
                        "transliterations" ->
                            parseTransliterations(
                                parser,
                                transliterationsByLang,
                                transliterationSyllabusByLang,
                            )

                        else -> depth++
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "sourceMetadata") {
                        return
                    }
                    depth--
                }
            }
        }
    }

    private fun parseTranslations(
        parser: XmlPullParser,
        translationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
    ) {
        parseLangEntryBlock(parser, translationsByLang, "translation")
    }

    /**
     * Bloque <transliterations> de <sourceMetadata>: misma estructura que
     * <translations>, pero con entradas <transliteration xml:lang="ko-Latn">
     * cuyo <text for="..."> trae el texto romanizado dentro de <span> anidados.
     * Además se capturan los <span begin/end> como sílabas temporizadas.
     */
    private fun parseTransliterations(
        parser: XmlPullParser,
        transliterationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        transliterationSyllabusByLang: LinkedHashMap<String, MutableMap<String, List<TtmlSyllable>>>,
    ) {
        parseLangEntryBlock(parser, transliterationsByLang, "transliteration", transliterationSyllabusByLang)
    }

    /**
     * Recorre un bloque <translations>/<transliterations> y, por cada entrada
     * con xml:lang, agrupa sus <text for="..."> en el mapa por idioma.
     * [syllabusByLang] (solo transliteraciones) recoge, por la misma key, la
     * lista de sílabas temporizadas del <text>.
     */
    private fun parseLangEntryBlock(
        parser: XmlPullParser,
        byLang: LinkedHashMap<String, MutableMap<String, String>>,
        entryTag: String,
        syllabusByLang: LinkedHashMap<String, MutableMap<String, List<TtmlSyllable>>>? = null,
    ) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.START_TAG -> {
                    if (parser.name == entryTag) {
                        val langKey = getXmlLangAttribute(parser)?.let(::normalizeLanguageTag).orEmpty()
                        if (langKey.isNotEmpty()) {
                            val entries = byLang.getOrPut(langKey) { linkedMapOf() }
                            val syllabusEntries = syllabusByLang?.getOrPut(langKey) { linkedMapOf() }
                            parseTranslationEntries(parser, entries, syllabusEntries)
                        } else {
                            skipElement(parser)
                        }
                    } else {
                        depth++
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }
    }

    private fun parseTranslationEntries(
        parser: XmlPullParser,
        entries: MutableMap<String, String>,
        syllabusEntries: MutableMap<String, List<TtmlSyllable>>? = null,
    ) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.START_TAG -> {
                    if (parser.name == "text") {
                        val forKey = parser.getAttributeValue(null, "for")?.trim().orEmpty()
                        val (text, syllabus) = readElementTextWithSyllabus(parser)
                        if (forKey.isNotEmpty() && text.isNotEmpty()) {
                            entries[forKey] = text
                            // Solo los <text> con spans begin/end aportan sílabas;
                            // el resto (fallback estático) deja la lista vacía.
                            if (syllabusEntries != null && syllabus.isNotEmpty()) {
                                syllabusEntries[forKey] = syllabus
                            }
                        }
                    } else {
                        depth++
                    }
                }
                XmlPullParser.END_TAG -> {
                    depth--
                }
            }
        }
    }

    /**
     * Marco de un <span> durante la lectura de un <text>: acumula su texto
     * interno y conserva begin/end para emitir la sílaba al cerrar.
     */
    private class SpanFrame(
        val timeMs: Long?,
        val endMs: Long?,
        val isBackground: Boolean,
        val text: StringBuilder = StringBuilder(),
    )

    /**
     * Lee el texto de un elemento anidado (depth-aware) y, de paso, captura la
     * estructura de <span begin/end> como sílabas temporizadas:
     *  - Un <span ttm:role="x-bg"> marca sus spans internos como background.
     *  - Los nodos de texto (solo whitespace) entre spans se ignoran.
     *  - Los spans sin begin/end no generan sílaba (su texto sí va al string).
     * Devuelve (texto colapsado, sílabas).
     */
    private fun readElementTextWithSyllabus(parser: XmlPullParser): Pair<String, List<TtmlSyllable>> {
        val builder = StringBuilder()
        val bgSpanDepths = mutableListOf<Int>()
        val spanStack = ArrayDeque<SpanFrame>()
        val syllabus = mutableListOf<TtmlSyllable>()
        var depth = 1

        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> break
                XmlPullParser.START_TAG -> {
                    depth++
                    if (parser.name == "br") {
                        if (builder.isNotEmpty() && !builder.last().isWhitespace()) {
                            builder.append(' ')
                        }
                    } else if (parser.name == "span") {
                        val isBgWrapper = parser.getAttributeValue(NS_TTM, "role") == "x-bg"
                        val beginAttr = parser.getAttributeValue(null, "begin")
                        val endAttr = parser.getAttributeValue(null, "end")
                        spanStack.addLast(
                            SpanFrame(
                                timeMs = beginAttr?.let(::parseTime),
                                endMs = endAttr?.let(::parseTime),
                                // Los spans dentro de un wrapper x-bg heredan el fondo
                                isBackground = isBgWrapper || spanStack.lastOrNull()?.isBackground == true,
                            ),
                        )
                        if (isBgWrapper) {
                            if (builder.isNotEmpty() && !builder.last().isWhitespace()) {
                                builder.append(' ')
                            }
                            bgSpanDepths.add(depth)
                        }
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text
                    if (!text.isNullOrEmpty()) {
                        builder.append(text)
                        // El texto solo entra en la sílaba si está dentro de un span
                        spanStack.lastOrNull()?.text?.append(text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "span") {
                        val frame = spanStack.removeLastOrNull()
                        val beginMs = frame?.timeMs
                        val endMs = frame?.endMs
                        if (frame != null && beginMs != null && endMs != null) {
                            val spanText = frame.text.toString()
                            // Whitespace puro no es sílaba (se ignora, como en la línea original)
                            if (spanText.isNotBlank()) {
                                syllabus.add(
                                    TtmlSyllable(
                                        text = spanText,
                                        timeMs = beginMs,
                                        durationMs = endMs - beginMs,
                                        isBackground = frame.isBackground,
                                    ),
                                )
                            }
                        }
                    }
                    if (bgSpanDepths.lastOrNull() == depth) {
                        bgSpanDepths.removeAt(bgSpanDepths.lastIndex)
                        if (builder.isNotEmpty() && !builder.last().isWhitespace()) {
                            builder.append(' ')
                        }
                    }
                    depth--
                }
            }
        }

        return builder.toString().replace(Regex("\\s+"), " ").trim() to syllabus
    }

    /**
     * Reads text content across nested elements (e.g. <span ttm:role="x-bg">)
     * using explicit depth tracking instead of XmlPullParser.nextText().
     */
    private fun readElementText(parser: XmlPullParser): String = readElementTextWithSyllabus(parser).first

    private fun skipElement(parser: XmlPullParser) {
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.END_DOCUMENT -> return
                XmlPullParser.START_TAG -> depth++
                XmlPullParser.END_TAG -> depth--
            }
        }
    }

    private fun getXmlLangAttribute(parser: XmlPullParser): String? =
        parser.getAttributeValue(NS_XML, "lang")
            ?: parser.getAttributeValue(null, "xml:lang")

    private fun normalizeLanguageTag(tag: String): String =
        tag.trim().lowercase(Locale.ROOT).replace('_', '-')

    /**
     * Normaliza un texto para compararlo de forma tolerante: recorta los
     * extremos, colapsa cada corrida de espacios a un solo espacio y pasa a
     * minúsculas con Locale.ROOT (el resultado no depende del idioma del
     * dispositivo). Sirve para detectar transliteraciones idénticas al original.
     */
    private fun normalizeForComparison(text: String): String =
        text.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)

    private fun baseLanguage(normalizedTag: String): String =
        normalizedTag.substringBefore('-')

    private fun findByLanguage(
        candidates: List<String>,
        base: String,
    ): String? {
        if (base.isEmpty()) return null
        return candidates.firstOrNull { it == base }
            ?: candidates.firstOrNull { it.startsWith("$base-") }
    }

    private fun selectTranslationLanguage(
        translationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        preferredLocaleTag: String,
        songLanguageTag: String,
    ): String? {
        val candidates = translationsByLang.entries.filter { it.value.isNotEmpty() }.map { it.key }
        if (candidates.isEmpty()) return null

        val songBase = baseLanguage(normalizeLanguageTag(songLanguageTag))
        // Avoid duplicating the song's own language when another translation exists
        val pool =
            if (songBase.isNotEmpty()) {
                candidates.filter { baseLanguage(it) != songBase }.ifEmpty { candidates }
            } else {
                candidates
            }

        val normalizedPreferred = normalizeLanguageTag(preferredLocaleTag)
        val preferredBase = baseLanguage(normalizedPreferred)

        return pool.firstOrNull { it == normalizedPreferred }
            ?: findByLanguage(pool, preferredBase)
            ?: findByLanguage(pool, "en")
            ?: findByLanguage(pool, "es")
            ?: pool.firstOrNull()
    }

    /**
     * Selecciona el idioma de transliteración: prefiere el cuyo idioma base
     * coincida con el de la canción (ko → ko-Latn) y, si no hay coincidencia,
     * el primero disponible en el documento.
     */
    private fun selectTransliterationLanguage(
        transliterationsByLang: LinkedHashMap<String, MutableMap<String, String>>,
        songLanguageTag: String,
    ): String? {
        val candidates = transliterationsByLang.entries.filter { it.value.isNotEmpty() }.map { it.key }
        if (candidates.isEmpty()) return null

        val songBase = baseLanguage(normalizeLanguageTag(songLanguageTag))
        if (songBase.isNotEmpty()) {
            candidates.firstOrNull { baseLanguage(it) == songBase }?.let { return it }
        }
        return candidates.firstOrNull()
    }

    /**
     * Parsea <songwriters> con múltiples <writer> hijos.
     */
    private fun parseSongwriters(parser: XmlPullParser, metadata: TtmlMetadata) {
        val writers = mutableListOf<String>()
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    if (parser.name == "writer") {
                        val text = parser.nextText().trim()
                        if (text.isNotEmpty()) writers.add(text)
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "songwriters") {
                        if (writers.isNotEmpty()) metadata.songWriters = writers
                        return
                    }
                }
            }
        }
    }

    private fun parseParagraph(parser: XmlPullParser): ParsedLine? {
        val beginAttr = parser.getAttributeValue(null, "begin")
        val endAttr = parser.getAttributeValue(null, "end")

        if (beginAttr == null || endAttr == null) {
            // Consumir hasta el cierre del <p>
            var depth = 1
            while (depth > 0) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> depth++
                    XmlPullParser.END_TAG -> depth--
                }
            }
            return null
        }

        // Capturar el agente (artista) de la línea
        val agent = parser.getAttributeValue(NS_TTM, "agent")
        val alignment = alignmentFromAgent(agent)
        // Intentar obtener la key primero del namespace iTunes, luego del namespace LRC
        val itunesKey =
            (
                parser.getAttributeValue(NS_ITUNES, "key")
                    ?: parser.getAttributeValue(NS_ITUNES_EXT, "key")
            )?.trim()?.ifEmpty { null }
        val lrcKey: String? = parser.getAttributeValue(NS_LRC, "key")?.takeIf { it.trim().isNotEmpty() }?.trim()

        val timeMs = parseTime(beginAttr)
        val endMs = parseTime(endAttr)
        val durationMs = endMs - timeMs

        val syllabus = mutableListOf<TtmlSyllable>()
        val textBuilder = StringBuilder()
        var inlineTranslationText: String? = null
        var insideParenthesis = false
        var previousContinuesWord = false

        // Procesar contenido del <p>
        var depth = 1
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "span" -> {
                            val ttmRole = parser.getAttributeValue(NS_TTM, "role")
                            if (ttmRole == "x-translation") {
                                val inlineTranslation = readElementText(parser)
                                if (inlineTranslation.isNotEmpty()) {
                                    inlineTranslationText =
                                        if (inlineTranslationText == null) {
                                            inlineTranslation
                                        } else {
                                            "$inlineTranslationText $inlineTranslation"
                                        }
                                }
                            } else {
                                // Verificar si este span es un wrapper de background (ttm:role="x-bg")
                                val isBgWrapper = ttmRole == "x-bg"

                                // Parsear los spans internos con el flag de background
                                parseSpanWithChildren(parser, isBgWrapper).forEach { syllable ->
                                if (syllable != null) {
                                    // Detectar apertura de paréntesis para líneas sin wrapper
                                    if (syllable.text.startsWith("(")) {
                                        insideParenthesis = true
                                    }

                                    // Marcar como background si:
                                    // 1. El syllable ya tiene isBackground = true (de parseSpanWithChildren cuando es wrapper)
                                    // 2. Estamos dentro de paréntesis (sin wrapper)
                                    val updatedSyllable =
                                        if (syllable.isBackground || insideParenthesis) {
                                            syllable.copy(isBackground = true)
                                        } else {
                                            syllable
                                        }

                                    // Eliminar paréntesis
                                    var cleanedText = updatedSyllable.text.replace("(", "").replace(")", "")

                                    // Si la sílaba anterior continúa palabra, evitar espacios iniciales aquí
                                    if (previousContinuesWord) {
                                        cleanedText = cleanedText.trimStart()
                                    }

                                    // Si hay múltiples palabras en el span, dividirlas
                                    val words =
                                        cleanedText
                                            .split(
                                                "[\\s\\u00A0\\-\\u2013\\u2014\\u2010]+".toRegex(),
                                            ).filter { it.isNotEmpty() }

                                    if (words.size > 1) {
                                        // Múltiples palabras: distribuir tiempo proporcionalmente
                                        val timePerWord = updatedSyllable.durationMs / words.size
                                        words.forEachIndexed { idx, word ->
                                            val wordStartTime = updatedSyllable.timeMs + (idx * timePerWord)
                                            val wordContinuesWord = false

                                            val wordSyllable =
                                                updatedSyllable.copy(
                                                    text = word,
                                                    timeMs = wordStartTime,
                                                    durationMs = timePerWord,
                                                    continuesWord = wordContinuesWord,
                                                )

                                            syllabus.add(wordSyllable)
                                            textBuilder.append(word)
                                            if (idx < words.lastIndex) textBuilder.append(" ")
                                        }
                                        previousContinuesWord = false
                                    } else {
                                        // Una sola palabra: proceso normal
                                        // Detectar si continúa en la siguiente palabra (no termina con espacio)
                                        val continuesWord =
                                            cleanedText.isNotEmpty() && !cleanedText.endsWith(" ") &&
                                                !dashChars.contains(cleanedText.trimEnd().lastOrNull())

                                        // Si continúa la palabra, eliminar el espacio final
                                        val finalText =
                                            if (continuesWord) {
                                                cleanedText.trimEnd()
                                            } else {
                                                cleanedText
                                            }

                                        if (finalText.isNotEmpty()) {
                                            val cleanedSyllable =
                                                updatedSyllable.copy(
                                                    text = finalText,
                                                    continuesWord = continuesWord,
                                                )

                                            syllabus.add(cleanedSyllable)
                                            textBuilder.append(finalText)
                                        }

                                        previousContinuesWord = continuesWord
                                    }

                                    // Detectar cierre de paréntesis
                                    if (syllable.text.endsWith(")")) {
                                        insideParenthesis = false
                                    }
                                }
                            }
                            }
                        }

                        else -> {
                            depth++
                        }
                    }
                }

                XmlPullParser.TEXT -> {
                    val text = parser.text
                    if (!text.isNullOrBlank()) {
                        textBuilder.append(text)
                    }
                }

                XmlPullParser.END_TAG -> {
                    if (parser.name == "p") {
                        depth--
                    }
                }
            }
        }

        // Detectar sílabas sostenidas (gaps entre sílabas consecutivas)
        val syllabusWithSustain =
            syllabus.mapIndexed { i, syl ->
                if (i < syllabus.size - 1) {
                    val nextSyl = syllabus[i + 1]
                    val gap = nextSyl.timeMs - (syl.timeMs + syl.durationMs)
                    val isSustained = gap > 50 // Gap > 50ms indica sílaba sostenida
                    syl.copy(isSustained = isSustained)
                } else {
                    syl
                }
            }

        // Construir el texto de la línea a partir de las sílabas, respetando continuesWord
        val lineText =
            buildString {
                syllabusWithSustain.forEachIndexed { i, syl ->
                    if (i > 0 && !syl.continuesWord) append(" ")
                    append(syl.text)
                }
            }.trim()
        if (lineText.isEmpty() && syllabusWithSustain.isEmpty()) {
            return null
        }

        return ParsedLine(
            line =
                TtmlLine(
                    timeMs = timeMs,
                    durationMs = durationMs,
                    text = lineText,
                    syllabus = syllabusWithSustain,
                    agent = agent,
                    alignment = alignment,
                ),
            itunesKey = itunesKey,
            lrcKey = lrcKey,
            inlineTranslation = inlineTranslationText,
        )
    }

    /**
     * Parsea un span y sus hijos.
     * Si es un wrapper de background (ttm:role="x-bg"), procesa recursivamente los spans internos
     * y los marca como background.
     * Si no, usa el comportamiento normal de parseSpan.
     *
     * IMPORTANTE: El parser debe estar posicionado en el START_TAG del span cuando se llama.
     */
    private fun parseSpanWithChildren(
        parser: XmlPullParser,
        isBgWrapper: Boolean,
    ): List<TtmlSyllable?> {
        if (isBgWrapper) {
            // Wrapper de background: consumir el START_TAG wrapper y procesar los spans internos
            var depth = 1
            val syllables = mutableListOf<TtmlSyllable?>()

            while (depth > 0) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> {
                        if (parser.name == "span") {
                            // Los spans internos también pueden ser wrappers
                            val innerTtmRole = parser.getAttributeValue("http://www.w3.org/ns/ttml#metadata", "role")
                            val isInnerBgWrapper = innerTtmRole == "x-bg"
                            syllables.addAll(parseSpanWithChildren(parser, isInnerBgWrapper))
                        } else {
                            depth++
                        }
                    }

                    XmlPullParser.END_TAG -> {
                        if (parser.name == "span") {
                            depth--
                        }
                    }

                    XmlPullParser.TEXT -> {
                        // Ignorar texto directo dentro del wrapper
                    }
                }
            }
            // Marcar todos los syllables como background
            return syllables.map { it?.copy(isBackground = true) }
        } else {
            // No es wrapper: parsear normalmente con parseSpan
            // parseSpan espera estar en el START_TAG y consume hasta el END_TAG
            return listOf(parseSpan(parser, false))
        }
    }

    private fun parseSpan(
        parser: XmlPullParser,
        isBackground: Boolean = false,
    ): TtmlSyllable? {
        val beginAttr = parser.getAttributeValue(null, "begin")
        val endAttr = parser.getAttributeValue(null, "end")
        val durAttr = parser.getAttributeValue(null, "dur")

        if (beginAttr == null) {
            // Consumir hasta el cierre del <span>
            var depth = 1
            while (depth > 0) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> depth++
                    XmlPullParser.END_TAG -> depth--
                }
            }
            return null
        }

        val timeMs = parseTime(beginAttr)
        val endMs: Long
        val durationMs: Long

        // Soportar tanto 'end' como 'dur'
        if (endAttr != null) {
            endMs = parseTime(endAttr)
            durationMs = endMs - timeMs
        } else if (durAttr != null) {
            durationMs = parseDuration(durAttr)
            endMs = timeMs + durationMs
        } else {
            // Sin end ni dur, consumir y retornar null
            var depth = 1
            while (depth > 0) {
                when (parser.next()) {
                    XmlPullParser.START_TAG -> depth++
                    XmlPullParser.END_TAG -> depth--
                }
            }
            return null
        }

        val textBuilder = StringBuilder()
        var depth = 1

        // Procesar contenido del <span>
        while (depth > 0) {
            when (parser.next()) {
                XmlPullParser.TEXT -> {
                    val text = parser.text
                    if (!text.isNullOrBlank()) {
                        textBuilder.append(text)
                    }
                }

                XmlPullParser.START_TAG -> {
                    depth++
                }

                XmlPullParser.END_TAG -> {
                    if (parser.name == "span") {
                        depth--
                    }
                }
            }
        }

        val text = textBuilder.toString()
        if (text.isBlank()) return null

        return TtmlSyllable(
            text = text,
            timeMs = timeMs,
            durationMs = durationMs,
            isBackground = isBackground,
        )
    }

    /**
     * Convierte un tiempo TTML a milisegundos.
     *
     * Formatos aceptados:
     *  - HH:MM:SS.mmm
     *  - MM:SS.mmm
     *  - SS.mmm (segundos sin métrica: Apple Music los usa para todo tiempo
     *    anterior al primer minuto, p. ej. "20.333")
     */
    private fun parseTime(timeStr: String): Long {
        val parts = timeStr.trim().split(":")

        return when (parts.size) {
            3 -> {
                // HH:MM:SS.mmm
                val hours = parts[0].toLongOrNull() ?: 0
                val minutes = parts[1].toLongOrNull() ?: 0
                val seconds = parts[2].toDoubleOrNull() ?: 0.0

                (hours * 3600_000 + minutes * 60_000 + (seconds * 1000.0).roundToLong())
            }

            2 -> {
                // MM:SS.mmm
                val minutes = parts[0].toLongOrNull() ?: 0
                val seconds = parts[1].toDoubleOrNull() ?: 0.0

                (minutes * 60_000 + (seconds * 1000.0).roundToLong())
            }

            1 -> {
                // SS.mmm (segundos sin métrica)
                val seconds = parts[0].toDoubleOrNull() ?: 0.0

                (seconds * 1000.0).roundToLong()
            }

            else -> {
                0
            }
        }
    }

    /**
     * Parsea duraciones en formato "3.917s" o "3917ms"
     */
    private fun parseDuration(durStr: String): Long =
        when {
            durStr.endsWith("s") -> {
                // Formato: "3.917s"
                val seconds = durStr.removeSuffix("s").toDoubleOrNull() ?: 0.0
                (seconds * 1000).toLong()
            }

            durStr.endsWith("ms") -> {
                // Formato: "3917ms"
                durStr.removeSuffix("ms").toLongOrNull() ?: 0L
            }

            else -> {
                // Asumir milisegundos si no hay sufijo
                durStr.toLongOrNull() ?: 0L
            }
        }
}
