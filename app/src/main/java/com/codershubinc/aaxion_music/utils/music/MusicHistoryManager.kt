package com.codershubinc.aaxion_music.utils.music

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class MusicHistoryManager private constructor(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        "aaxion_music_recent_history",
        Context.MODE_PRIVATE
    )
    private val _savedQueueSession = MutableStateFlow(loadSession())
    val savedQueueSession: StateFlow<SavedAudioQueueSession?> = _savedQueueSession.asStateFlow()

    fun saveQueueProgress(
        items: List<SavedAudioQueueTrack>,
        currentIndex: Int,
        positionMs: Long,
        durationMs: Long,
        queueLabel: String
    ) {
        if (items.isEmpty() || currentIndex !in items.indices) return
        val session = SavedAudioQueueSession(
            items = items,
            currentIndex = currentIndex,
            positionMs = positionMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(0L),
            queueLabel = queueLabel.ifBlank { "Music Queue" },
            updatedAtMs = System.currentTimeMillis()
        )
        _savedQueueSession.value = session
        persistSession(session)
    }

    fun clearSession() {
        _savedQueueSession.value = null
        prefs.edit().remove("saved_queue_json").apply()
    }

    private fun loadSession(): SavedAudioQueueSession? {
        val raw = prefs.getString("saved_queue_json", null) ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val itemsArr = obj.optJSONArray("items") ?: return null
            val items = buildList {
                for (i in 0 until itemsArr.length()) {
                    val t = itemsArr.optJSONObject(i) ?: continue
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
            if (items.isEmpty()) return null
            val idx = obj.optInt("currentIndex", 0).coerceIn(0, items.lastIndex)
            SavedAudioQueueSession(
                items = items,
                currentIndex = idx,
                positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                queueLabel = obj.optString("queueLabel", "Music Queue"),
                updatedAtMs = obj.optLong("updatedAtMs", 0L)
            )
        }.getOrNull()
    }

    private fun persistSession(session: SavedAudioQueueSession) {
        val arr = JSONArray()
        session.items.forEach { t ->
            arr.put(JSONObject().apply {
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
        val root = JSONObject().apply {
            put("items", arr)
            put("currentIndex", session.currentIndex)
            put("positionMs", session.positionMs)
            put("durationMs", session.durationMs)
            put("queueLabel", session.queueLabel)
            put("updatedAtMs", session.updatedAtMs)
        }
        prefs.edit().putString("saved_queue_json", root.toString()).apply()
    }

    companion object {
        @Volatile
        private var instance: MusicHistoryManager? = null

        fun getInstance(context: Context): MusicHistoryManager {
            return instance ?: synchronized(this) {
                instance ?: MusicHistoryManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
