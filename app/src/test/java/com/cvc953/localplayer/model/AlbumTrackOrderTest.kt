package com.cvc953.localplayer.model

import android.database.Cursor
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkAll
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class AlbumTrackOrderTest {
    @Before
    fun setUp() {
        mockkStatic(Log::class)
        every { Log.w(any<String>(), any<String>()) } returns 0
        every { Log.w(any<String>(), any<String>(), any<Throwable>()) } returns 0
        mockkStatic(Uri::class)
        every { Uri.withAppendedPath(any(), any<String>()) } returns mockk(relaxed = true)
    }

    @After
    fun tearDown() {
        unmockkAll()
    }

    // -------------------------
    // Text track numerator
    // -------------------------

    @Test
    fun parseTrackNumeratorReadsBaseTenNumerator() {
        assertEquals(8, parseTrackNumerator("08/12"))
        assertEquals(9, parseTrackNumerator("09/12"))
        assertEquals(10, parseTrackNumerator("10/12"))
        assertEquals(1, parseTrackNumerator("1/12"))
        assertEquals(3, parseTrackNumerator("3"))
        assertEquals(2, parseTrackNumerator(" 2 / 10 "))
        assertEquals(0, parseTrackNumerator(""))
        assertEquals(0, parseTrackNumerator(null))
        assertEquals(0, parseTrackNumerator("0"))
        assertEquals(0, parseTrackNumerator("abc"))
        assertEquals(0, parseTrackNumerator("-1"))
    }

    // -------------------------
    // Comparator semantics
    // -------------------------

    @Test
    fun numberedTracksStayInOrder() {
        val songs =
            listOf(
                song(1L, track = 4),
                song(2L, track = 1),
                song(3L, track = 5),
                song(4L, track = 2),
                song(5L, track = 3),
            )

        val sorted = songs.sortedWith(SongAlbumTrackOrder)

        assertEquals(listOf(1, 2, 3, 4, 5), sorted.map { it.trackNumber })
    }

    @Test
    fun unknownTrackSortsAfterEveryNumberedTrack() {
        val songs =
            listOf(
                song(1L, track = 3),
                song(2L, track = 0),
                song(3L, track = 1),
                song(4L, track = 2),
            )

        val sorted = songs.sortedWith(SongAlbumTrackOrder)

        assertEquals(listOf(1, 2, 3, 0), sorted.map { it.trackNumber })
    }

    @Test
    fun unknownDiscCountsAsDiscOneAndInterleavesByTrack() {
        val songs =
            listOf(
                song(1L, disc = 0, track = 2),
                song(2L, disc = 0, track = 5),
                song(3L, disc = 1, track = 1),
                song(4L, disc = 1, track = 3),
            )

        val sorted = songs.sortedWith(SongAlbumTrackOrder)

        assertEquals(listOf(1, 2, 3, 5), sorted.map { it.trackNumber })
    }

    @Test
    fun discTwoComesAfterDiscOne() {
        val songs =
            listOf(
                song(1L, disc = 2, track = 1),
                song(2L, disc = 1, track = 5),
                song(3L, disc = 1, track = 1),
            )

        val sorted = songs.sortedWith(SongAlbumTrackOrder)

        assertEquals(listOf(1 to 1, 1 to 5, 2 to 1), sorted.map { it.discNumber to it.trackNumber })
    }

    @Test
    fun albumThenTrackOrderOrdersAlbumsBeforeDiscAndTrack() {
        val songs =
            listOf(
                song(1L, album = "Beta", track = 1),
                song(2L, album = "Alpha", track = 2),
                song(3L, album = "Alpha", disc = 0, track = 5),
                song(4L, album = "Alpha", track = 1),
            )

        val sorted = songs.sortedWith(SongAlbumThenTrackOrder)

        assertEquals(
            listOf("Alpha" to 1, "Alpha" to 2, "Alpha" to 5, "Beta" to 1),
            sorted.map { it.album to it.trackNumber },
        )
    }

    // -------------------------
    // Cursor mapping
    // -------------------------

    @Test
    fun textTrackFallbackParsesZeroPaddedNumerator() {
        val columns = baseColumns() - MediaStore.Audio.Media.TRACK
        val rows =
            listOf(
                baseRow(
                    id = 1L,
                    trackNumber = "08/12",
                    discNumber = "1/2",
                ),
            )

        val songs = readAll(columns, rows)

        assertEquals(1, songs.size)
        assertEquals(8, songs[0].trackNumber)
        assertEquals(1, songs[0].discNumber)
    }

    @Test
    fun canonicalTrackColumnDecodesDiscAndTrack() {
        val rows =
            listOf(
                baseRow(
                    id = 2L,
                    track = 1003,
                    trackNumber = "8/12",
                    discNumber = "2/2",
                ),
            )

        val songs = readAll(baseColumns(), rows)

        assertEquals(1, songs.size)
        assertEquals(1, songs[0].discNumber)
        assertEquals(3, songs[0].trackNumber)
    }

    @Test
    fun plainTrackColumnUsesDiscTextFallback() {
        val rows =
            listOf(
                baseRow(
                    id = 3L,
                    track = 7,
                    discNumber = "2/2",
                ),
            )

        val songs = readAll(baseColumns(), rows)

        assertEquals(1, songs.size)
        assertEquals(2, songs[0].discNumber)
        assertEquals(7, songs[0].trackNumber)
    }

    @Test
    fun nullTrackMetadataYieldsZeroes() {
        val rows =
            listOf(
                baseRow(
                    id = 4L,
                    track = null,
                    trackNumber = null,
                    discNumber = null,
                ),
            )

        val songs = readAll(baseColumns(), rows)

        assertEquals(1, songs.size)
        assertEquals(0, songs[0].discNumber)
        assertEquals(0, songs[0].trackNumber)
    }

    // -------------------------
    // Utilidades
    // -------------------------

    private fun song(
        id: Long,
        album: String = "Album",
        disc: Int = 1,
        track: Int = 1,
    ): Song =
        Song(
            id = id,
            title = "Song $id",
            artist = "Artist",
            album = album,
            year = 2000,
            uri = mockk(relaxed = true),
            duration = 180_000L,
            trackNumber = track,
            discNumber = disc,
        )

    private fun baseColumns(): List<String> =
        listOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.CD_TRACK_NUMBER,
            MediaStore.Audio.Media.DISC_NUMBER,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.GENRE,
        )

    private fun baseRow(
        id: Long,
        track: Any? = null,
        trackNumber: Any? = null,
        discNumber: Any? = null,
    ): Map<String, Any?> =
        mapOf(
            MediaStore.Audio.Media._ID to id,
            MediaStore.Audio.Media.TITLE to "Song $id",
            MediaStore.Audio.Media.ARTIST to "Artist",
            MediaStore.Audio.Media.ALBUM to "Album",
            MediaStore.Audio.Media.YEAR to 2000,
            MediaStore.Audio.Media.DURATION to 180_000L,
            MediaStore.Audio.Media.DATA to "/storage/emulated/0/Music/$id.mp3",
            MediaStore.Audio.Media.TRACK to track,
            MediaStore.Audio.Media.CD_TRACK_NUMBER to trackNumber,
            MediaStore.Audio.Media.DISC_NUMBER to discNumber,
            MediaStore.Audio.Media.MIME_TYPE to "audio/mpeg",
            MediaStore.Audio.Media.DATE_ADDED to 1_700_000_000L,
            MediaStore.Audio.Media.DATE_MODIFIED to 1_700_000_100L,
            MediaStore.Audio.Media.GENRE to "Rock",
        )

    private fun readAll(
        columns: List<String>,
        rows: List<Map<String, Any?>>,
    ): List<Song> {
        val out = mutableListOf<Song>()
        readSongsFromCursor(cursor(columns, rows), mockk(relaxed = true), out)
        return out
    }

    private fun cursor(
        columns: List<String>,
        rows: List<Map<String, Any?>>,
    ): Cursor {
        val cursor = mockk<Cursor>()
        val indexOf = columns.withIndex().associate { (position, name) -> name to position }
        var position = -1

        fun current(): Map<String, Any?> = rows[position]

        every { cursor.getColumnIndex(any<String>()) } answers { indexOf[firstArg<String>()] ?: -1 }
        every { cursor.getColumnIndexOrThrow(any<String>()) } answers {
            indexOf[firstArg<String>()] ?: throw IllegalArgumentException("columna inexistente: ${firstArg<String>()}")
        }
        every { cursor.count } returns rows.size
        every { cursor.moveToNext() } answers {
            position++
            position < rows.size
        }
        every { cursor.getLong(any<Int>()) } answers {
            (current()[columns[firstArg<Int>()]] as? Number)?.toLong() ?: 0L
        }
        every { cursor.getInt(any<Int>()) } answers {
            (current()[columns[firstArg<Int>()]] as? Number)?.toInt() ?: 0
        }
        every { cursor.getString(any<Int>()) } answers {
            current()[columns[firstArg<Int>()]] as? String
        }
        every { cursor.close() } just Runs
        return cursor
    }
}
