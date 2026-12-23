package com.cvc953.localplayer.model

/**
 * Ordena canciones por disco y pista dentro de un álbum.
 *
 * Una pista desconocida (`trackNumber == 0`) ordena al final y un disco desconocido
 * (`discNumber == 0`) cuenta como disco 1.
 */
val SongAlbumTrackOrder: Comparator<Song> =
    compareBy<Song>(
        { it.discNumber.takeIf { d -> d > 0 } ?: 1 },
        { it.trackNumber.takeIf { t -> t > 0 } ?: Int.MAX_VALUE },
    )

/** Ordena por álbum y luego por disco/pista con [SongAlbumTrackOrder]. */
val SongAlbumThenTrackOrder: Comparator<Song> =
    compareBy<Song> { it.album }.then(SongAlbumTrackOrder)
