package com.codershubinc.aaxion_music.utils.music

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class MusicPlaylistRepository private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "aaxion_music_playlists",
        Context.MODE_PRIVATE
    )
    private val _playlists = MutableStateFlow<List<MusicPlaylist>>(loadAll())
    val playlists: StateFlow<List<MusicPlaylist>> = _playlists.asStateFlow()

    fun createPlaylist(name: String, initialItems: List<SavedAudioQueueTrack> = emptyList()): MusicPlaylist {
        val cleanName = name.trim().ifBlank { "Untitled Playlist" }
        val deduped = initialItems.distinctBy { it.rawPath }
        val created = MusicPlaylist(
            id = UUID.randomUUID().toString(),
            name = cleanName,
            createdAtMs = System.currentTimeMillis(),
            items = deduped
        )
        updatePlaylists(listOf(created) + _playlists.value)
        return created
    }

    fun addTrackToPlaylist(playlistId: String, track: SavedAudioQueueTrack) {
        val updated = _playlists.value.map { playlist ->
            if (playlist.id != playlistId) return@map playlist
            if (playlist.items.any { it.rawPath == track.rawPath }) return@map playlist
            playlist.copy(items = playlist.items + track)
        }
        updatePlaylists(updated)
    }

    fun deletePlaylist(playlistId: String) {
        updatePlaylists(_playlists.value.filterNot { it.id == playlistId })
    }

    private fun updatePlaylists(next: List<MusicPlaylist>) {
        _playlists.value = next
        saveAll(next)
    }

    private fun loadAll(): List<MusicPlaylist> {
        val raw = prefs.getString("playlists_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val itemsArr = obj.optJSONArray("items") ?: JSONArray()
                    val items = buildList {
                        for (j in 0 until itemsArr.length()) {
                            val t = itemsArr.optJSONObject(j) ?: continue
                            add(
                                SavedAudioQueueTrack(
                                    id = t.optLong("id", 0L),
                                    rawPath = t.optString("rawPath", ""),
                                    title = t.optString("title", ""),
                                    artist = t.optString("artist", ""),
                                    album = t.optString("album", ""),
                                    durationSec = t.optDouble("durationSec", 0.0),
                                    releaseYear = t.optInt("releaseYear", 0),
                                    ytUri = t.optString("ytUri", ""),
                                    imagePath = t.optString("imagePath", ""),
                                    subsPath = t.optString("subsPath", ""),
                                    size = t.optLong("size", 0L),
                                    createdAt = t.optString("createdAt", "")
                                )
                            )
                        }
                    }
                    add(
                        MusicPlaylist(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            name = obj.optString("name", "Playlist"),
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            items = items
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveAll(list: List<MusicPlaylist>) {
        val arr = JSONArray()
        list.forEach { playlist ->
            val itemsArr = JSONArray()
            playlist.items.forEach { t ->
                itemsArr.put(JSONObject().apply {
                    put("id", t.id)
                    put("rawPath", t.rawPath)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("durationSec", t.durationSec)
                    put("releaseYear", t.releaseYear)
                    put("ytUri", t.ytUri)
                    put("imagePath", t.imagePath)
                    put("subsPath", t.subsPath)
                    put("size", t.size)
                    put("createdAt", t.createdAt)
                })
            }
            arr.put(JSONObject().apply {
                put("id", playlist.id)
                put("name", playlist.name)
                put("createdAtMs", playlist.createdAtMs)
                put("items", itemsArr)
            })
        }
        prefs.edit().putString("playlists_json", arr.toString()).apply()
    }

    companion object {
        @Volatile
        private var instance: MusicPlaylistRepository? = null

        fun getInstance(context: Context): MusicPlaylistRepository {
            return instance ?: synchronized(this) {
                instance ?: MusicPlaylistRepository(context.applicationContext).also { instance = it }
            }
        }
    }
}
