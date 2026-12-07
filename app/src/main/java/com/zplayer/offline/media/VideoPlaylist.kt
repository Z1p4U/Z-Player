package com.zplayer.offline.media

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class VideoPlaylist(val name: String, val videos: List<String>, val id: String = UUID.randomUUID().toString())

internal fun readPlaylists(raw: String?): List<VideoPlaylist> {
    val lists = raw?.let { runCatching { JSONArray(it) }.getOrNull() } ?: return emptyList()
    return buildList {
        for (index in 0 until lists.length()) {
            val list = lists.optJSONObject(index) ?: continue
            val items = list.optJSONArray("videos") ?: continue
            add(VideoPlaylist(list.getString("name"), List(items.length()) { items.getString(it) }, list.getString("id")))
        }
    }
}

internal fun encodePlaylists(lists: List<VideoPlaylist>) = JSONArray().apply {
    lists.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("videos", JSONArray(it.videos))) }
}.toString()
