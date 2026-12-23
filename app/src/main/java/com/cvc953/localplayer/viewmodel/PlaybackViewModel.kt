package com.cvc953.localplayer.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.cvc953.localplayer.controller.EqualizerController
import com.cvc953.localplayer.Services.MusicService
import com.cvc953.localplayer.controller.PlayerController
import com.cvc953.localplayer.model.Song
import com.cvc953.localplayer.model.SongAlbumThenTrackOrder
import com.cvc953.localplayer.model.SongAlbumTrackOrder
import com.cvc953.localplayer.ui.PlayerState
import com.cvc953.localplayer.ui.RepeatMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

class PlaybackViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val effectSettleDelayMs = 120L

    private val playerController = PlayerController.getInstance(getApplication(), viewModelScope)
    private val prefs =
        com.cvc953.localplayer.preferences
            .AppPrefs(getApplication())
    private val startupEqualizerController = EqualizerController(getApplication())
    private var startupLastEqSessionId: Int = 0
    val playerState: StateFlow<PlayerState> = playerController.state
    val sleepTimerRemainingMs: StateFlow<Long?> = playerController.sleepTimerRemainingMs
    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error
    private val _queue = MutableStateFlow<List<Song>>(emptyList())
    val queue: StateFlow<List<Song>> = _queue

    // backup of explicit order before enabling shuffle so we can restore it
    private var _originalQueueBeforeShuffle: List<Song>? = null

    private val _isShuffle = MutableStateFlow(false)
    val isShuffle: StateFlow<Boolean> = _isShuffle

    private val _isRepeat = MutableStateFlow(false)
    val isRepeat: StateFlow<Boolean> = _isRepeat

    private val _repeatMode = MutableStateFlow(RepeatMode.NONE)
    val repeatMode: StateFlow<RepeatMode> = _repeatMode

    // Expose current playback position as StateFlow for lyrics and progress UI
    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition

    // Track current album being played (album name and artist)
    private var currentAlbumName: String? = null
    private var currentAlbumArtist: String? = null
    private var _nextAlbumName: String? = null
    private var _nextAlbumArtist: String? = null

    // Track current artist being played
    private var currentArtistName: String? = null
    private var _nextArtistName: String? = null

    // Pending queue prepared by playAlbum()/playArtist(), consumed by updateDisplayOrder().
    private var _pendingFullQueue: List<Song>? = null

    // Callback to load next album
    private var onAlbumEndedCallback: ((String, String) -> Unit)? = null

    init {
        registerStartupEqualizerHook()

        // Restore persisted playback state (queue, shuffle, repeat, last position)
        try {
            val repo =
                com.cvc953.localplayer.model
                    .SongRepository.getInstance(getApplication())
            val allSongs = repo.loadSongs()

            // Restore next album info
            _nextAlbumName = prefs.loadNextAlbumName()
            _nextAlbumArtist = prefs.loadNextAlbumArtist()

            val queueUris = prefs.loadPlaybackQueue()
            if (queueUris.isNotEmpty()) {
                val restored =
                    queueUris.mapNotNull { uriStr ->
                        allSongs.find { it.uri.toString() == uriStr }
                    }
                if (restored.isNotEmpty()) {
                    var queueToUse = restored
                    // set shuffle/repeat flags
                    val shuffleEnabled = prefs.loadShuffleEnabled()
                    _isShuffle.value = shuffleEnabled
                    prefs.loadRepeatMode()?.let { modeStr ->
                        try {
                            _repeatMode.value =
                                com.cvc953.localplayer.ui.RepeatMode
                                    .valueOf(modeStr)
                            _isRepeat.value = _repeatMode.value != com.cvc953.localplayer.ui.RepeatMode.NONE
                            playerController.setRepeatMode(_repeatMode.value)
                        } catch (_: Exception) {
                        }
                    }

                    val lastUri = prefs.loadLastSongUri()
                    val startIndexOrig = if (lastUri != null) restored.indexOfFirst { it.uri.toString() == lastUri } else -1
                    var startIndex = startIndexOrig
                    if (shuffleEnabled && startIndexOrig >= 0) {
                        val currentSong = restored[startIndexOrig]
                        val rest = restored.filter { it != currentSong }.shuffled()
                        queueToUse = listOf(currentSong) + rest
                        startIndex = 0
                    }
                    val controllerAlive = playerController.state.value.currentSong != null
                    if (controllerAlive) {
                        // El proceso sigue vivo tras recrear la Activity y la música ya suena.
                        // Restaurar aquí sería contraproducente: playNow() re-mezclaría la cola
                        // (shuffle) y, al no coincidir el orden con el que ya se está reproduciendo,
                        // liberaría y recrearía el MediaPlayer activo, provocando un microcorte.
                        // Adoptamos el estado en vivo del controller en su lugar.
                        _queue.value = playerController.getQueueSnapshot()
                    } else {
                        _queue.value = queueToUse
                        if (startIndex >= 0) {
                            try {
                                val wasPlaying = prefs.loadIsPlaying()
                                val pos = prefs.loadPlaybackPosition()
                                if (wasPlaying) {
                                    playerController.playNow(
                                        queueToUse,
                                        startIndex,
                                        startPaused = false,
                                        seekToPosition = if (pos > 0L) pos else null,
                                        resumeAfterSeek = true,
                                    )
                                } else {
                                    // En reinicio en pausa, restaurar estado sin preparar MediaPlayer.
                                    playerController.restoreQueueState(
                                        queueToUse,
                                        startIndex,
                                        position = pos,
                                    )
                                }
                                _currentPosition.value = pos
                                // Lanzar MusicService para mostrar la notificación aunque esté en pausa
                                val song = queueToUse.getOrNull(startIndex)
                                if (song != null) {
                                    val intent =
                                        Intent(getApplication<Application>(), MusicService::class.java).apply {
                                            action = MusicService.ACTION_UPDATE_STATE
                                            putExtra("IS_PLAYING", wasPlaying)
                                            putExtra("POSITION", pos)
                                            putExtra("SONG_URI", song.uri.toString())
                                            putExtra("TITLE", song.title)
                                            putExtra("ARTIST", song.artist)
                                        }
                                    ContextCompat.startForegroundService(getApplication(), intent)
                                }
                            } catch (_: Exception) {
                            }
                        } else {
                            // no last song, keep controller queue in sync without starting playback
                            try {
                                playerController.queueEnd(queueToUse)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }
        } catch (e: Exception) {
        }

        // Keep the shared lyrics position in sync with the controller state.
        // This avoids a second 200ms polling loop that could add visible lag.
        viewModelScope.launch(Dispatchers.IO) {
            playerController.state.collect { state ->
                _currentPosition.value = state.position
            }
        }
    }

    private fun registerStartupEqualizerHook() {
        playerController.setOnReadyToAttachEffectsListener { sessionId, startPlayback ->
            viewModelScope.launch {
                try {
                    val savedLevels = prefs.getCustomBandLevels()
                    val isEnabled = prefs.isEqualizerEnabled()
                    val shouldReinitialize =
                        sessionId != startupLastEqSessionId || startupEqualizerController.getBandCount() == 0

                    if (shouldReinitialize) {
                        startupEqualizerController.initializeWithAudioSession(
                            sessionId = sessionId,
                            bandLevels = savedLevels.ifEmpty { null },
                            enabled = isEnabled,
                        )
                        startupLastEqSessionId = sessionId
                    } else {
                        startupEqualizerController.setEnabled(isEnabled)
                    }
                } catch (_: Exception) {
                } finally {
                    // Dar tiempo minimo a AudioEffect para estabilizarse antes del primer frame audible.
                    kotlinx.coroutines.delay(effectSettleDelayMs)
                    startPlayback()
                }
            }
        }
    }

    fun play(song: Song) {
        viewModelScope.launch(Dispatchers.IO) {
            _isLoading.value = true
            _error.value = null
            try {
                // Sync repeat mode with PlayerController before playing
                playerController.setRepeatMode(_repeatMode.value)

                // Si la canción no es la única en la cola, sincroniza la cola con la lista actual
                val queue = _queue.value
                val index = queue.indexOfFirst { it.id == song.id }
                if (queue.size > 1) {
                    if (_isShuffle.value) {
                        // Shuffle ON: reorganizá la queue — tema elegido primero, resto aleatorio
                        val rest = queue.filter { it.id != song.id }.shuffled()
                        val finalQueue = listOf(song) + rest
                        _queue.value = finalQueue
                        try {
                            prefs.savePlaybackQueue(finalQueue.map { it.uri.toString() })
                        } catch (_: Exception) {
                        }
                        playerController.playNow(finalQueue, 0)
                    } else {
                        // Shuffle OFF: reproducí desde la posición de la canción elegida
                        val indexToPlay = if (index >= 0) index else 0
                        playerController.playNow(queue, indexToPlay)
                    }
                } else if (queue.size == 1) {
                    // Si la cola tiene solo 1 canción, asegúrate de que sea la correcta
                    playerController.playNow(queue, 0)
                } else {
                    // Si no hay cola establecida, reproduce solo esta canción
                    playerController.playSong(song)
                }
                _currentPosition.value = 0L
                // Persistir estado de reproducción
                try {
                    prefs.saveLastSongUri(song.uri.toString())
                    prefs.savePlaybackPosition(0L)
                    prefs.saveIsPlaying(true)
                    prefs.savePlaybackQueue(_queue.value.map { it.uri.toString() })
                } catch (_: Exception) {
                }
                try {
                    val intent =
                        Intent(getApplication<Application>(), MusicService::class.java).apply {
                            putExtra("SONG_URI", song.uri.toString())
                            putExtra("TITLE", song.title)
                            putExtra("ARTIST", song.artist)
                            putExtra("IS_PLAYING", true)
                        }
                    ContextCompat.startForegroundService(getApplication(), intent)
                } catch (_: Exception) {
                }
            } catch (e: Exception) {
                _error.value = "Error al reproducir: ${e.message}"
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun playRandom() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val repo =
                    com.cvc953.localplayer.model
                        .SongRepository.getInstance(getApplication())
                val allSongs = repo.loadSongs()
                if (allSongs.isNotEmpty()) {
                    val shuffled = allSongs.shuffled()
                    _pendingFullQueue = null
                    _queue.value = shuffled
                    _isShuffle.value = true
                    try {
                        prefs.saveShuffleEnabled(true)
                        prefs.savePlaybackQueue(shuffled.map { it.uri.toString() })
                    } catch (_: Exception) {
                    }
                    play(shuffled.first())
                } else {
                    _error.value = "No hay canciones en la biblioteca"
                }
            } catch (e: Exception) {
                android.util.Log.e("PlaybackViewModel", "Error in playRandom", e)
                _error.value = "Error al reproducir aleatoriamente"
            }
        }
    }

    fun playAll() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val repo =
                    com.cvc953.localplayer.model
                        .SongRepository.getInstance(getApplication())
                val allSongs = repo.loadSongs()
                if (allSongs.isNotEmpty()) {
                    val sorted = allSongs.sortedBy { it.title.lowercase() }
                    _pendingFullQueue = null
                    _queue.value = sorted
                    _isShuffle.value = false
                    try {
                        prefs.saveShuffleEnabled(false)
                        prefs.savePlaybackQueue(sorted.map { it.uri.toString() })
                    } catch (_: Exception) {
                    }
                    play(sorted.first())
                } else {
                    _error.value = "No hay canciones en la biblioteca"
                }
            } catch (e: Exception) {
                android.util.Log.e("PlaybackViewModel", "Error in playAll", e)
                _error.value = "Error al reproducir"
            }
        }
    }

    fun pause() {
        playerController.pause()
        _currentPosition.value = playerController.getCurrentPosition()
        try {
            prefs.savePlaybackPosition(_currentPosition.value)
            prefs.saveIsPlaying(false)
        } catch (_: Exception) {
        }
        // Update service
        try {
            val intent =
                Intent(getApplication<Application>(), MusicService::class.java).apply {
                    action = MusicService.ACTION_UPDATE_STATE
                    putExtra("IS_PLAYING", false)
                    putExtra("POSITION", _currentPosition.value)
                }
            ContextCompat.startForegroundService(getApplication(), intent)
        } catch (_: Exception) {
        }
    }

    fun resume() {
        playerController.resume()
        _currentPosition.value = playerController.getCurrentPosition()
        try {
            prefs.savePlaybackPosition(_currentPosition.value)
            prefs.saveIsPlaying(true)
        } catch (_: Exception) {
        }
        try {
            val song = playerState.value.currentSong
            val intent =
                Intent(getApplication<Application>(), MusicService::class.java).apply {
                    action = MusicService.ACTION_UPDATE_STATE
                    putExtra("IS_PLAYING", true)
                    putExtra("POSITION", _currentPosition.value)
                    if (song != null) {
                        putExtra("SONG_URI", song.uri.toString())
                        putExtra("TITLE", song.title)
                        putExtra("ARTIST", song.artist)
                    }
                }
            ContextCompat.startForegroundService(getApplication(), intent)
        } catch (_: Exception) {
        }
    }

    fun startSleepTimer(durationMs: Long) {
        playerController.startSleepTimer(durationMs)
    }

    fun cancelSleepTimer() {
        playerController.cancelSleepTimer()
    }

    private fun prepareAlbumQueueFromSongs(
        allSongs: List<Song>,
        albumName: String,
        artistName: String,
    ): Pair<List<Song>, Pair<String, String>?> {
        val uniqueAlbums = mutableListOf<Pair<String, String>>()
        val seenKeys = mutableSetOf<String>()

        for (song in allSongs) {
            val albumKey = "${song.album.trim().lowercase()}|${song.artist.trim().lowercase()}"
            if (seenKeys.add(albumKey)) {
                uniqueAlbums.add(Pair(song.album.trim(), song.artist.trim()))
            }
        }

        val sortedAlbums = uniqueAlbums.sortedBy { it.first.lowercase() }
        val currentIndex =
            sortedAlbums.indexOfFirst { (name, artist) ->
                name.equals(albumName, ignoreCase = true) && artist.equals(artistName, ignoreCase = true)
            }

        if (currentIndex < 0) {
            return Pair(emptyList(), null)
        }

        val queueAlbums = sortedAlbums.drop(currentIndex) + sortedAlbums.take(currentIndex)
        val fullQueue = mutableListOf<Song>()
        for ((queuedAlbumName, queuedAlbumArtist) in queueAlbums) {
            val albumSongs =
                allSongs
                    .filter { song ->
                        song.album.trim().equals(queuedAlbumName, ignoreCase = true) &&
                            song.artist.trim().equals(queuedAlbumArtist, ignoreCase = true)
                    }.sortedWith(SongAlbumTrackOrder)
            fullQueue.addAll(albumSongs)
        }

        val nextAlbum = if (currentIndex < sortedAlbums.size - 1) sortedAlbums[currentIndex + 1] else null
        return Pair(fullQueue, nextAlbum)
    }

    fun playAlbum(
        albumName: String,
        artistName: String,
        songs: List<Song>,
        allSongsForQueue: List<Song>? = null,
    ) {
        currentAlbumName = albumName
        currentAlbumArtist = artistName

        // Fast path: build full queue immediately when caller already has the full library.
        if (allSongsForQueue != null && allSongsForQueue.isNotEmpty()) {
            try {
                val (fullQueue, nextAlbum) = prepareAlbumQueueFromSongs(allSongsForQueue, albumName, artistName)
                if (fullQueue.isNotEmpty()) {
                    _pendingFullQueue = fullQueue
                }

                if (nextAlbum != null) {
                    _nextAlbumName = nextAlbum.first
                    _nextAlbumArtist = nextAlbum.second
                    try {
                        prefs.saveNextAlbum(_nextAlbumName, _nextAlbumArtist)
                    } catch (_: Exception) {
                    }
                }
            } catch (e: Exception) {
                android.util.Log.e("PlaybackViewModel", "Error preparing immediate album queue", e)
            }
        } else {
            // Fallback path: load all songs asynchronously when caller only provides current album songs.
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val repo =
                        com.cvc953.localplayer.model
                            .SongRepository.getInstance(getApplication())
                    val allSongs = repo.loadSongs()
                    val (fullQueue, nextAlbum) = prepareAlbumQueueFromSongs(allSongs, albumName, artistName)

                    if (fullQueue.isNotEmpty()) {
                        _pendingFullQueue = fullQueue
                    }

                    if (nextAlbum != null) {
                        _nextAlbumName = nextAlbum.first
                        _nextAlbumArtist = nextAlbum.second
                        try {
                            prefs.saveNextAlbum(_nextAlbumName, _nextAlbumArtist)
                        } catch (_: Exception) {
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.e("PlaybackViewModel", "Error loading albums for queue", e)
                }
            }
        }

        // Configure listener for when the album ends naturally
        playerController.setOnQueueEndedListener {
            if (currentAlbumName == albumName && currentAlbumArtist == artistName) {
                if (_nextAlbumName != null && _nextAlbumArtist != null) {
                    loadNextAlbumAutomatically(_nextAlbumName!!, _nextAlbumArtist!!)
                }
            }
        }

        // Configure listener for when user skips to next at the end of album
        playerController.setOnNextAtEndListener {
            if (currentAlbumName == albumName && currentAlbumArtist == artistName) {
                if (_nextAlbumName != null && _nextAlbumArtist != null) {
                    loadNextAlbumAutomatically(_nextAlbumName!!, _nextAlbumArtist!!)
                }
            }
        }
    }

    private fun prepareArtistQueueFromSongs(
        allSongs: List<Song>,
        artistName: String,
    ): Pair<List<Song>, String?> {
        val uniqueArtists = mutableSetOf<String>()
        for (song in allSongs) {
            uniqueArtists.add(song.artist.trim())
        }

        val sortedArtists = uniqueArtists.sortedBy { it.lowercase() }
        val currentIndex = sortedArtists.indexOfFirst { it.equals(artistName, ignoreCase = true) }
        if (currentIndex < 0) {
            return Pair(emptyList(), null)
        }

        val queueArtists = sortedArtists.drop(currentIndex) + sortedArtists.take(currentIndex)
        val fullQueue = mutableListOf<Song>()
        for (queuedArtist in queueArtists) {
            val artistSongs =
                allSongs
                    .filter { song -> song.artist.trim().equals(queuedArtist, ignoreCase = true) }
                    .sortedWith(SongAlbumThenTrackOrder)
            fullQueue.addAll(artistSongs)
        }

        val nextArtist = if (currentIndex < sortedArtists.size - 1) sortedArtists[currentIndex + 1] else null
        return Pair(fullQueue, nextArtist)
    }

    fun playArtist(
        artistName: String,
        songs: List<Song>,
        allSongsForQueue: List<Song>? = null,
    ) {
        currentArtistName = artistName

        // Fast path: build full queue immediately when caller already has the full library.
        if (allSongsForQueue != null && allSongsForQueue.isNotEmpty()) {
            try {
                val (fullQueue, nextArtist) = prepareArtistQueueFromSongs(allSongsForQueue, artistName)
                if (fullQueue.isNotEmpty()) {
                    _pendingFullQueue = fullQueue
                }
                _nextArtistName = nextArtist
            } catch (e: Exception) {
                android.util.Log.e("PlaybackViewModel", "Error preparing immediate artists queue", e)
            }
        } else {
            // Fallback path: load all songs asynchronously when caller only provides current artist songs.
            viewModelScope.launch(Dispatchers.IO) {
                try {
                    val repo =
                        com.cvc953.localplayer.model
                            .SongRepository.getInstance(getApplication())
                    val allSongs = repo.loadSongs()
                    val sourceSongs = allSongs.ifEmpty { songs }
                    val (fullQueue, nextArtist) = prepareArtistQueueFromSongs(sourceSongs, artistName)
                    if (fullQueue.isNotEmpty()) {
                        _pendingFullQueue = fullQueue
                    }
                    _nextArtistName = nextArtist
                } catch (e: Exception) {
                    android.util.Log.e("PlaybackViewModel", "Error loading artists for queue", e)
                }
            }
        }
    }

    fun setNextAlbumCallback(callback: ((nextAlbumName: String, nextAlbumArtist: String) -> Unit)?) {
        onAlbumEndedCallback = callback
    }

    fun loadNextAlbumAutomatically(
        nextAlbumName: String,
        nextAlbumArtist: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val repo =
                    com.cvc953.localplayer.model
                        .SongRepository.getInstance(getApplication())
                val allSongs = repo.loadSongs()

                // Get all songs from the next album
                val nextAlbumSongs =
                    allSongs
                        .filter { song ->
                            song.album.trim().equals(nextAlbumName, ignoreCase = true) &&
                                song.artist.trim().equals(nextAlbumArtist, ignoreCase = true)
                        }.sortedWith(SongAlbumTrackOrder)

                if (nextAlbumSongs.isNotEmpty()) {
                    // Setup for the next album (this reconfigures listeners)
                    playAlbum(nextAlbumName, nextAlbumArtist, nextAlbumSongs, allSongs)
                    // Start playing the next album
                    updateDisplayOrder(nextAlbumSongs)
                    play(nextAlbumSongs.first())
                }
            } catch (e: Exception) {
                // Silently ignore errors
            }
        }
    }

    fun stop() {
        playerController.stop()
        _currentPosition.value = 0L
        try {
            prefs.savePlaybackPosition(0L)
            prefs.saveIsPlaying(false)
        } catch (_: Exception) {
        }
        try {
            val intent =
                Intent(getApplication<Application>(), MusicService::class.java).apply {
                    action = MusicService.ACTION_UPDATE_STATE
                    putExtra("IS_PLAYING", false)
                    putExtra("POSITION", 0L)
                }
            ContextCompat.startForegroundService(getApplication(), intent)
        } catch (_: Exception) {
        }
    }

    fun seekTo(position: Long) {
        playerController.seekTo(position)
        _currentPosition.value = position
        try {
            prefs.savePlaybackPosition(position)
        } catch (_: Exception) {
        }
    }

    fun updatePosition() {
        val pos = playerController.getCurrentPosition()
        _currentPosition.value = pos
    }

    fun getCurrentPosition(): Long = playerController.getCurrentPosition()

    fun addToQueueNext(song: Song) {
        val currentQueue = _queue.value.toMutableList()
        val currentIndex = playerState.value.currentSong?.let { currentQueue.indexOf(it) } ?: -1
        val insertIndex = if (currentIndex >= 0) currentIndex + 1 else 0
        currentQueue.add(insertIndex, song)
        _queue.value = currentQueue
        try {
            prefs.savePlaybackQueue(_queue.value.map { it.uri.toString() })
            playerController.replaceQueue(_queue.value, keepCurrentSong = true)
        } catch (
            _: Exception,
        ) {
        }
    }

    fun addToQueueEnd(song: Song) {
        val currentQueue = _queue.value.toMutableList()
        currentQueue.add(song)
        _queue.value = currentQueue
        try {
            prefs.savePlaybackQueue(_queue.value.map { it.uri.toString() })
            playerController.replaceQueue(_queue.value, keepCurrentSong = true)
        } catch (
            _: Exception,
        ) {
        }
    }

    fun addToQueueNextAll(songs: List<Song>) {
        if (songs.isEmpty()) return
        val currentQueue = _queue.value.toMutableList()
        val currentIndex = playerState.value.currentSong?.let { currentQueue.indexOf(it) } ?: -1
        val insertIndex = if (currentIndex >= 0) currentIndex + 1 else 0
        // Add ALL songs without filtering duplicates
        songs.reversed().forEach { song ->
            currentQueue.add(insertIndex, song)
        }
        _queue.value = currentQueue
        try {
            prefs.savePlaybackQueue(_queue.value.map { it.uri.toString() })
            playerController.replaceQueue(_queue.value, keepCurrentSong = true)
        } catch (_: Exception) {
        }
    }

    fun addToQueueEndAll(songs: List<Song>) {
        if (songs.isEmpty()) return
        val currentQueue = _queue.value.toMutableList()
        // Add ALL songs without filtering duplicates
        songs.forEach { song ->
            currentQueue.add(song)
        }
        _queue.value = currentQueue
        try {
            prefs.savePlaybackQueue(_queue.value.map { it.uri.toString() })
            playerController.replaceQueue(_queue.value, keepCurrentSong = true)
        } catch (_: Exception) {
        }
    }

    fun removeFromQueue(song: Song) {
        _queue.value = _queue.value.filterNot { it.id == song.id }
        try {
            prefs.savePlaybackQueue(_queue.value.map { it.uri.toString() })
            playerController.replaceQueue(_queue.value, keepCurrentSong = true)
        } catch (
            _: Exception,
        ) {
        }
    }

    fun clearQueue() {
        _queue.value = emptyList()
        try {
            prefs.savePlaybackQueue(emptyList())
            playerController.replaceQueue(emptyList(), keepCurrentSong = false)
        } catch (
            _: Exception,
        ) {
        }
    }

    fun updateDisplayOrder(songs: List<Song>) {
        // If playAlbum()/playArtist() prepared a full queue, use that and apply shuffle.
        // Otherwise, the caller (e.g. drag-to-reorder) provides the exact order — respect it.
        val finalQueue =
            if (_pendingFullQueue != null) {
                val fullQueue = _pendingFullQueue!!
                _pendingFullQueue = null
                if (_isShuffle.value) {
                    val current = playerState.value.currentSong
                    val rest = fullQueue.filter { it != current }.shuffled()
                    if (current != null && fullQueue.contains(current)) {
                        listOf(current) + rest
                    } else {
                        rest
                    }
                } else {
                    fullQueue
                }
            } else {
                songs
            }

        _queue.value = finalQueue
        try {
            prefs.savePlaybackQueue(_queue.value.map { it.uri.toString() })
        } catch (_: Exception) {
        }
    }

    /**
     * Sync the controller's internal queue with the ViewModel's queue.
     * Needed after drag-to-reorder (where play() is NOT called afterward).
     */
    fun syncControllerQueue() {
        try {
            playerController.replaceQueue(_queue.value, keepCurrentSong = true)
        } catch (_: Exception) {
        }
    }

    fun toggleShuffle() {
        _isShuffle.value = !_isShuffle.value
        val current = playerState.value.currentSong
        if (_isShuffle.value) {
            // enable shuffle: keep a backup so we can restore later
            if (_originalQueueBeforeShuffle == null) _originalQueueBeforeShuffle = _queue.value.toList()
            val rest = _queue.value.filter { it != current }.shuffled()
            val newQueue = if (current != null && _queue.value.contains(current)) listOf(current) + rest else rest
            _queue.value = newQueue
            try {
                playerController.replaceQueue(newQueue, keepCurrentSong = true)
            } catch (_: Exception) {
            }
        } else {
            // disable shuffle: sort the queue alphabetically by title then artist
            val sorted = _queue.value.sortedWith(compareBy({ it.title.lowercase() }, { it.artist.lowercase() }))
            _queue.value = sorted
            try {
                playerController.replaceQueue(sorted, keepCurrentSong = true)
            } catch (_: Exception) {
            }
            _originalQueueBeforeShuffle = null
        }
        try {
            prefs.saveShuffleEnabled(_isShuffle.value)
            // clear persisted explicit queue when user toggles shuffle to avoid restoring a stale order
            prefs.savePlaybackQueue(emptyList())
        } catch (_: Exception) {
        }
    }

    fun setShuffle(enabled: Boolean) {
        if (_isShuffle.value != enabled) {
            toggleShuffle()
        }
    }

    fun toggleRepeat() {
        // cycle through RepeatMode similar to previous MainViewModel behavior
        _repeatMode.value =
            when (_repeatMode.value) {
                RepeatMode.NONE -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.NONE
            }
        _isRepeat.value = _repeatMode.value != RepeatMode.NONE

        playerController.setRepeatMode(_repeatMode.value)
        try {
            prefs.saveRepeatMode(_repeatMode.value.name)
        } catch (_: Exception) {
        }
    }

    fun getUpcomingSongs(): List<Song> {
        val current = playerState.value.currentSong ?: return _queue.value
        val all = _queue.value
        if (all.isEmpty()) return emptyList()

        return when {
            _isShuffle.value -> {
                all.filter { it != current }.shuffled()
            }

            _repeatMode.value == RepeatMode.ALL -> {
                val idx = all.indexOf(current)
                if (idx == -1) all else all.drop(idx + 1) + all.take(idx)
            }

            else -> {
                val idx = all.indexOf(current)
                if (idx == -1) emptyList() else all.drop(idx + 1)
            }
        }
    }

    fun playNextSong() {
        playerController.next()
        syncAfterTrackChange()
    }

    fun playPreviousSong() {
        playerController.previous()
        syncAfterTrackChange()
    }

    /**
     * Persist state and update notification after a track change via next/previous.
     * Matches the side effects that notification buttons (using PlayerController directly) already handle.
     */
    private fun syncAfterTrackChange() {
        val song = playerState.value.currentSong ?: return
        try {
            prefs.saveLastSongUri(song.uri.toString())
            prefs.savePlaybackPosition(0L)
            prefs.saveIsPlaying(playerState.value.isPlaying)
        } catch (_: Exception) {
        }
    }

    fun togglePlayPause() {
        if (playerState.value.isPlaying) pause() else resume()
    }
}
