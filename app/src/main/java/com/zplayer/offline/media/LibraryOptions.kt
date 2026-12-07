package com.zplayer.offline.media

import android.content.Context
import androidx.compose.runtime.*
import kotlin.reflect.KProperty

/** Each user preference updates Compose and its on-device value together. */
class LibraryOptions(context: Context) {
    private val disk = context.getSharedPreferences("library_options", Context.MODE_PRIVATE)
    private inner class Flag(val key: String, default: Boolean) {
        private var state by mutableStateOf(disk.getBoolean(key, default))
        operator fun getValue(owner: Any?, property: KProperty<*>) = state
        operator fun setValue(owner: Any?, property: KProperty<*>, value: Boolean) {
            state = value
            disk.edit().putBoolean(key, value).apply()
        }
    }
    private inner class Choice(val key: String, default: String) {
        private var state by mutableStateOf(disk.getString(key, default) ?: default)
        operator fun getValue(owner: Any?, property: KProperty<*>) = state
        operator fun setValue(owner: Any?, property: KProperty<*>, value: String) {
            state = value
            disk.edit().putString(key, value).apply()
        }
    }
    private var searchStorage by Choice("searches", "[]")
    val searches: List<String> get() {
        val values = runCatching { org.json.JSONArray(searchStorage) }.getOrNull() ?: return emptyList()
        return List(values.length()) { values.optString(it) }
    }
    fun recordSearch(query: String) {
        val term = query.trim().take(120)
        if (term.isNotEmpty()) searchStorage = org.json.JSONArray((listOf(term) + searches).distinct().take(8)).toString()
    }
    fun clearSearches() { searchStorage = "[]" }
    var grid by Flag("grid", false)
    var folderGrid by Flag("folderGrid", false)
    var followSystem by Flag("system", false)
    var accent by Choice("accent", "Blue")
    var thumbnail by Choice("thumbnail", "Medium")
    var fontSize by Choice("font", "Default")
    var extensions by Flag("extensions", true)
    var thumbnails by Flag("thumbnails", true)
    var showHidden by Flag("showHidden", false)
    var backgroundAudio by Flag("backgroundAudio", false)
    var saveHistory by Flag("history", true)
    var gestures by Flag("gestures", true)
    var leftSwipe by Choice("leftSwipe", "Volume")
    var rightSwipe by Choice("rightSwipe", "Brightness")
    var playlists by mutableStateOf(readPlaylists(disk.getString("playlists", null)))
        private set

    fun savePlaylist(list: VideoPlaylist) {
        val updated = if (playlists.any { it.id == list.id }) playlists.map { if (it.id == list.id) list else it }
            else playlists + list
        writePlaylists(updated)
    }

    fun replaceVideoUri(before: String, after: String) {
        if (before == after) return
        if (playlists.any { before in it.videos }) writePlaylists(playlists.map { list ->
            list.copy(videos = list.videos.map { if (it == before) after else it }.distinct())
        })
        if (before in favorites) { toggleFavorite(before); if (after !in favorites) toggleFavorite(after) }
        if (before in hidden) { toggleHidden(before); if (after !in hidden) toggleHidden(after) }
    }

    fun deletePlaylist(id: String) = writePlaylists(playlists.filterNot { it.id == id })

    private fun writePlaylists(updated: List<VideoPlaylist>) {
        disk.edit().putString("playlists", encodePlaylists(updated)).apply()
        playlists = updated
    }

    fun savedQueue(): List<String> {
        val array = org.json.JSONArray(disk.getString("queue", "[]") ?: "[]")
        return List(array.length()) { array.getString(it) }
    }
    fun saveQueue(ids: List<String>) { disk.edit().putString("queue", org.json.JSONArray(ids).toString()).apply() }
    fun clearQueue() { disk.edit().remove("queue").apply() }

    var keepAwake by Flag("awake", true)
    var nextVideo by Flag("next", false)
    var repeat by Flag("repeat", false)
    var subtitles by Flag("subtitles", true)
    var speed by Choice("speed", "1")
    var fit by Choice("fit", "Fit")
    var audioLanguage by Choice("audioLanguage", "System")
    var subtitleSize by Choice("subtitleSize", "Medium")
    var favorites by mutableStateOf(disk.getStringSet("favorites", emptySet()).orEmpty().toSet())
        private set
    var hidden by mutableStateOf(disk.getStringSet("hidden", emptySet()).orEmpty().toSet())
        private set
    fun toggleFavorite(id: String) {
        favorites = if (id in favorites) favorites - id else favorites + id
        disk.edit().putStringSet("favorites", favorites).apply()
    }
    fun toggleHidden(id: String) {
        hidden = if (id in hidden) hidden - id else hidden + id
        disk.edit().putStringSet("hidden", hidden).apply()
    }
}
val LocalOptions = staticCompositionLocalOf<LibraryOptions> { error("Missing library options") }
