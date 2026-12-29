package com.cvc953.localplayer.preferences

import android.content.Context
import com.cvc953.localplayer.model.LibraryPreferences

class AppPrefs(
    context: Context,
) : LibraryPreferences {
    // Playlist order preference (per playlist)
    fun getPlaylistOrder(playlistName: String): String = prefs.getString("playlist_order_$playlistName", "PLAYLIST") ?: "PLAYLIST"

    fun setPlaylistOrder(
        playlistName: String,
        order: String,
    ) {
        prefs.edit().putString("playlist_order_$playlistName", order).apply()
    }

    private val prefs =
        context.getSharedPreferences(
            "localplayer_prefs",
            Context.MODE_PRIVATE,
        )

    override fun isFirstScanDone(): Boolean = prefs.getBoolean("first_scan_done", false)

    override fun setFirstScanDone() {
        prefs.edit().putBoolean("first_scan_done", true).apply()
    }

    override fun getLibrarySignature(): String? = prefs.getString("library_signature", null)

    override fun setLibrarySignature(raw: String?) {
        prefs.edit().apply {
            if (raw == null) remove("library_signature") else putString("library_signature", raw)
            apply()
        }
    }

    fun getMusicFolderUri(): String? = prefs.getString("music_folder_uri", null)

    fun setMusicFolderUri(uri: String) {
        prefs.edit().putString("music_folder_uri", uri).apply()
        // keep single-value compatibility: also store in list
        val list = getMusicFolderUris().toMutableList()
        if (!list.contains(uri)) {
            list.add(0, uri)
            prefs.edit().putString("music_folder_uris", org.json.JSONArray(list).toString()).apply()
        }
    }

    fun hasMusicFolderUri(): Boolean = getMusicFolderUri() != null

    override fun getMusicFolderUris(): List<String> {
        val raw = prefs.getString("music_folder_uris", null) ?: return getMusicFolderUri()?.let { listOf(it) } ?: emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            list
        } catch (_: Exception) {
            getMusicFolderUri()?.let { listOf(it) } ?: emptyList()
        }
    }

    fun addMusicFolder(uri: String) {
        val list = getMusicFolderUris().toMutableList()
        if (!list.contains(uri)) {
            list.add(uri)
            prefs.edit().putString("music_folder_uris", org.json.JSONArray(list).toString()).apply()
        }
        // keep single-value compatibility
        if (getMusicFolderUri() == null) prefs.edit().putString("music_folder_uri", uri).apply()
    }

    fun removeMusicFolder(uri: String) {
        val list = getMusicFolderUris().toMutableList()
        if (list.remove(uri)) {
            prefs.edit().putString("music_folder_uris", org.json.JSONArray(list).toString()).apply()
        }
        // if removed was the single value, clear it
        if (getMusicFolderUri() == uri) prefs.edit().remove("music_folder_uri").apply()
    }

    // Equalizer preferences
    fun isEqualizerEnabled(): Boolean = prefs.getBoolean("equalizer_enabled", false)

    fun setEqualizerEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("equalizer_enabled", enabled).apply()
    }

    fun getEqualizerPresetIndex(): Int = prefs.getInt("equalizer_preset_index", -1)

    fun setEqualizerPresetIndex(index: Int) {
        prefs.edit().putInt("equalizer_preset_index", index).apply()
    }

    fun getCustomBandLevels(): List<Int> {
        val raw = prefs.getString("equalizer_custom_levels", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val list = mutableListOf<Int>()
            for (i in 0 until arr.length()) list.add(arr.optInt(i))
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setCustomBandLevels(levels: List<Int>) {
        prefs.edit().putString("equalizer_custom_levels", org.json.JSONArray(levels).toString()).apply()
    }

    // User-defined presets stored as array of objects {name: string, levels: [int...]}
    fun getUserPresets(): List<Pair<String, List<Int>>> {
        val raw = prefs.getString("equalizer_user_presets", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val list = mutableListOf<Pair<String, List<Int>>>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "")
                val levelsArr = obj.optJSONArray("levels")
                val levels = mutableListOf<Int>()
                if (levelsArr != null) for (j in 0 until levelsArr.length()) levels.add(levelsArr.optInt(j))
                if (name.isNotEmpty()) list.add(Pair(name, levels))
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun setUserPresets(presets: List<Pair<String, List<Int>>>) {
        try {
            val arr = org.json.JSONArray()
            presets.forEach { (name, levels) ->
                val obj = org.json.JSONObject()
                obj.put("name", name)
                obj.put("levels", org.json.JSONArray(levels))
                arr.put(obj)
            }
            prefs.edit().putString("equalizer_user_presets", arr.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun addUserPreset(
        name: String,
        levels: List<Int>,
    ) {
        val list = getUserPresets().toMutableList()
        list.add(Pair(name, levels))
        setUserPresets(list)
    }

    fun removeUserPreset(name: String) {
        val list = getUserPresets().filterNot { it.first == name }
        setUserPresets(list)
    }

    // Auto-scan preference: whether app should scan automatically when folders change or on startup
    override fun isAutoScanEnabled(): Boolean = prefs.getBoolean("auto_scan_enabled", true)

    fun setAutoScanEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("auto_scan_enabled", enabled).apply()
    }

    // Theme preference: "system", "light", or "dark"
    fun getThemeMode(): String = prefs.getString("theme_mode", "sistema") ?: "sistema"

    fun setThemeMode(mode: String) {
        if (mode != "sistema" && mode != "claro" && mode != "oscuro") return
        prefs.edit().putString("theme_mode", mode).apply()
    }

    // Dynamic color preference: whether to apply album art dominant color as background
    fun isDynamicColorEnabled(): Boolean = prefs.getBoolean("dynamic_color_enabled", true)

    fun setDynamicColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("dynamic_color_enabled", enabled).apply()
    }

    // Primary color preference: hex string for theme accent color (e.g. "#2196F3")
    fun getPrimaryColor(): String = prefs.getString("primary_color_hex", "#2196F3") ?: "#2196F3"

    fun setPrimaryColor(hex: String) {
        prefs.edit().putString("primary_color_hex", hex).apply()
    }

    // Player config individual options
    fun getAlbumArtShape(): String =
        prefs.getString("album_art_shape", "rounded_22") ?: "rounded_22"

    fun setAlbumArtShape(shape: String) {
        prefs.edit().putString("album_art_shape", shape).apply()
    }

    fun getProgressBarStyle(): String =
        prefs.getString("progress_bar_style", "squiggly") ?: "squiggly"

    fun setProgressBarStyle(style: String) {
        prefs.edit().putString("progress_bar_style", style).apply()
    }

    fun getTransportStyle(): String =
        prefs.getString("transport_style", "lune") ?: "lune"

    fun setTransportStyle(style: String) {
        prefs.edit().putString("transport_style", style).apply()
    }

    fun getPlayPauseStyle(): String =
        prefs.getString("playpause_style", "filled_circle") ?: "filled_circle"

    fun setPlayPauseStyle(style: String) {
        prefs.edit().putString("playpause_style", style).apply()
    }

    fun getShowAudioInfo(): Boolean =
        prefs.getBoolean("show_audio_info", true)

    fun setShowAudioInfo(show: Boolean) {
        prefs.edit().putBoolean("show_audio_info", show).apply()
    }

    fun getShowLyricsTranslation(): Boolean = prefs.getBoolean("lyrics_show_translation", true)

    fun setShowLyricsTranslation(show: Boolean) {
        prefs.edit().putBoolean("lyrics_show_translation", show).apply()
    }

    fun getShowLyricsPronunciation(): Boolean = prefs.getBoolean("lyrics_show_pronunciation", true)

    fun setShowLyricsPronunciation(show: Boolean) {
        prefs.edit().putBoolean("lyrics_show_pronunciation", show).apply()
    }

    fun isLyricsOriginalHidden(): Boolean = prefs.getBoolean("lyrics_hide_original", false)

    fun setLyricsOriginalHidden(hidden: Boolean) {
        prefs.edit().putBoolean("lyrics_hide_original", hidden).apply()
    }

    // Tab visibility in the bottom navigation
    fun isSongsTabEnabled(): Boolean =
        prefs.getBoolean("songs_tab_enabled", true)

    fun setSongsTabEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("songs_tab_enabled", enabled).apply()
    }

    fun isAlbumsTabEnabled(): Boolean =
        prefs.getBoolean("albums_tab_enabled", true)

    fun setAlbumsTabEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("albums_tab_enabled", enabled).apply()
    }

    fun isArtistsTabEnabled(): Boolean =
        prefs.getBoolean("artists_tab_enabled", true)

    fun setArtistsTabEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("artists_tab_enabled", enabled).apply()
    }

    fun isPlaylistsTabEnabled(): Boolean =
        prefs.getBoolean("playlists_tab_enabled", true)

    fun setPlaylistsTabEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("playlists_tab_enabled", enabled).apply()
    }

    fun isGenresTabEnabled(): Boolean =
        prefs.getBoolean("genres_tab_enabled", true)

    fun setGenresTabEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("genres_tab_enabled", enabled).apply()
    }

    // Tab order in bottom navigation
    fun getTabOrder(): List<String> {
        val allTabs = listOf("songs", "albums", "artists", "playlists", "genres")
        val raw = prefs.getString("tab_order", "songs,albums,artists,playlists,genres") ?: "songs,albums,artists,playlists,genres"
        val savedList = raw.split(",").map { it.trim() }.filter { it in allTabs }
        val missing = allTabs.filter { it !in savedList }
        return savedList + missing
    }

    fun setTabOrder(order: List<String>) {
        prefs.edit().putString("tab_order", order.joinToString(",")).apply()
    }

    // Default tab when opening app: "songs", "albums", "artists", "playlists", "genres"
    fun getDefaultStartTab(): String =
        prefs.getString("default_start_tab", "songs") ?: "songs"

    fun setDefaultStartTab(tab: String) {
        if (tab != "songs" && tab != "albums" && tab != "artists" && tab != "playlists" && tab != "genres") return
        prefs.edit().putString("default_start_tab", tab).apply()
    }

    // Playback state persistence (queue, current song, position, shuffle, repeat, playing)
    fun savePlaybackQueue(uris: List<String>) {
        prefs.edit().putString("playback_queue", org.json.JSONArray(uris).toString()).apply()
    }

    fun loadPlaybackQueue(): List<String> {
        val raw = prefs.getString("playback_queue", null) ?: return emptyList()
        return try {
            val arr = org.json.JSONArray(raw)
            val list = mutableListOf<String>()
            for (i in 0 until arr.length()) list.add(arr.getString(i))
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveLastSongUri(uri: String?) {
        if (uri == null) prefs.edit().remove("last_song_uri").apply() else prefs.edit().putString("last_song_uri", uri).apply()
    }

    fun loadLastSongUri(): String? = prefs.getString("last_song_uri", null)

    fun savePlaybackPosition(positionMs: Long) {
        prefs.edit().putLong("playback_position", positionMs).apply()
    }

    fun loadPlaybackPosition(): Long = prefs.getLong("playback_position", 0L)

    fun saveShuffleEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("playback_shuffle", enabled).apply()
    }

    fun loadShuffleEnabled(): Boolean = prefs.getBoolean("playback_shuffle", false)

    fun saveRepeatMode(mode: String) {
        prefs.edit().putString("playback_repeat", mode).apply()
    }

    fun loadRepeatMode(): String? = prefs.getString("playback_repeat", null)

    fun saveIsPlaying(isPlaying: Boolean) {
        prefs.edit().putBoolean("playback_is_playing", isPlaying).apply()
    }

    fun loadIsPlaying(): Boolean = prefs.getBoolean("playback_is_playing", false)

    fun saveDuration(durationMs: Long) {
        prefs.edit().putLong("playback_duration", durationMs).apply()
    }

    fun saveSleepTimerDeadline(deadlineEpochMs: Long?) {
        prefs.edit().apply {
            if (deadlineEpochMs == null) {
                remove("sleep_timer_deadline_epoch_ms")
            } else {
                putLong("sleep_timer_deadline_epoch_ms", deadlineEpochMs)
            }
            apply()
        }
    }

    fun loadSleepTimerDeadline(): Long? =
        if (prefs.contains("sleep_timer_deadline_epoch_ms")) {
            prefs.getLong("sleep_timer_deadline_epoch_ms", 0L)
        } else {
            null
        }

    fun loadDuration(): Long = prefs.getLong("playback_duration", 0L)

    fun saveTitle(title: String) {
        prefs.edit().putString("playback_title", title).apply()
    }

    fun loadTitle(): String = prefs.getString("playback_title", "Reproduciendo") ?: "Reproduciendo"

    fun saveArtist(artist: String) {
        prefs.edit().putString("playback_artist", artist).apply()
    }

    fun loadArtist(): String = prefs.getString("playback_artist", "") ?: ""

    fun saveNextAlbum(
        albumName: String?,
        artistName: String?,
    ) {
        prefs.edit().apply {
            putString("next_album_name", albumName)
            putString("next_album_artist", artistName)
            apply()
        }
    }

    fun loadNextAlbumName(): String? = prefs.getString("next_album_name", null)

    fun loadNextAlbumArtist(): String? = prefs.getString("next_album_artist", null)

    // Language preference: "sistema", "es", "en", "it"
    fun getLanguage(): String {
        val lang = prefs.getString("app_language", "sistema") ?: "sistema"
        return lang
    }

    fun setLanguage(language: String) {
        if (language != "sistema" && language != "es" && language != "en" && language != "it") {
            return
        }
        prefs.edit().putString("app_language", language).apply()
    }

    fun exportToJson(): String {
        val all = prefs.all
        val json = org.json.JSONObject()
        all.forEach { (key, value) ->
            try {
                when (value) {
                    is String -> json.put(key, value)
                    is Int -> json.put(key, value)
                    is Long -> json.put(key, value)
                    is Float -> json.put(key, value)
                    is Boolean -> json.put(key, value)
                    is Set<*> -> json.put(key, org.json.JSONArray(value.toList()))
                }
            } catch (_: Exception) {
            }
        }
        return json.toString()
    }

    fun importFromJson(json: String) {
        try {
            val obj = org.json.JSONObject(json)
            val editor = prefs.edit()
            obj.keys().forEach { key ->
                try {
                    val value = obj.get(key)
                    when (value) {
                        is String -> editor.putString(key, value)
                        is Int -> editor.putInt(key, value)
                        is Long -> editor.putLong(key, value)
                        is Float -> editor.putFloat(key, value)
                        is Double -> editor.putLong(key, value.toLong())
                        is Boolean -> editor.putBoolean(key, value)
                    }
                } catch (_: Exception) {
                }
            }
            editor.apply()
        } catch (_: Exception) {
        }
    }
}
