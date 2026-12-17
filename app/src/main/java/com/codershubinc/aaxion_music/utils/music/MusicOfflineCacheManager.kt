package com.codershubinc.aaxion_music.utils.music

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import coil3.SingletonImageLoader
import coil3.annotation.ExperimentalCoilApi
import com.codershubinc.aaxion_music.utils.TokenManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

data class OfflineMusicRecord(
    val id: Long,
    val rawPath: String,
    val localFilePath: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Double,
    val imagePath: String,
    val subsPath: String = "",
    val ytUri: String = "",
    val size: Long,
    val downloadedAtTs: Long = System.currentTimeMillis()
) {
    fun toMusicTrack(): MusicTrack = MusicTrack(
        id = id,
        title = title,
        artist = artist,
        album = album,
        duration = durationSec,
        releaseYear = 0,
        filePath = rawPath,
        ytUri = ytUri,
        imagePath = imagePath,
        subsPath = subsPath,
        size = size,
        createdAt = ""
    )

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("rawPath", rawPath)
        put("localFilePath", localFilePath)
        put("title", title)
        put("artist", artist)
        put("album", album)
        put("durationSec", durationSec)
        put("imagePath", imagePath)
        put("subsPath", subsPath)
        put("ytUri", ytUri)
        put("size", size)
        put("downloadedAtTs", downloadedAtTs)
    }

    companion object {
        fun fromJson(json: JSONObject): OfflineMusicRecord? {
            val rawPath = json.optString("rawPath")
            val localPath = json.optString("localFilePath")
            if (rawPath.isBlank() || localPath.isBlank()) return null
            return OfflineMusicRecord(
                id = json.optLong("id", rawPath.hashCode().toLong()),
                rawPath = rawPath,
                localFilePath = localPath,
                title = json.optString("title", rawPath.substringAfterLast('/')),
                artist = json.optString("artist", ""),
                album = json.optString("album", ""),
                durationSec = json.optDouble("durationSec", 0.0),
                imagePath = json.optString("imagePath", ""),
                subsPath = json.optString("subsPath", ""),
                ytUri = json.optString("ytUri", ""),
                size = json.optLong("size", 0L),
                downloadedAtTs = json.optLong("downloadedAtTs", System.currentTimeMillis())
            )
        }
    }
}

internal fun computeMusicCacheBytes(directory: File): Long {
    if (!directory.exists()) return 0L
    return directory.walkTopDown()
        .filter { it.isFile && !it.name.endsWith(".tmp") }
        .sumOf { it.length().coerceAtLeast(0L) }
}

class MusicOfflineCacheManager private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val cacheDir = File(appContext.filesDir, MUSIC_CACHE_DIR_NAME).apply { mkdirs() }
    private val artworkDir = File(cacheDir, MusicArtworkCache.ARTWORK_SUBDIR).apply { mkdirs() }
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences("aaxion_offline_music_cache", Context.MODE_PRIVATE)

    private val activeDownloads = HashMap<String, Job>()
    private val inFlightArtwork = ConcurrentHashMap.newKeySet<String>()
    private val cachedArtworkNames = ConcurrentHashMap.newKeySet<String>()

    private val _offlineRecords = MutableStateFlow<Map<String, OfflineMusicRecord>>(emptyMap())
    val offlineRecords: StateFlow<Map<String, OfflineMusicRecord>> = _offlineRecords.asStateFlow()

    private val _downloadingProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val downloadingProgress: StateFlow<Map<String, Float>> = _downloadingProgress.asStateFlow()

    private val _cacheStorageBytes = MutableStateFlow(0L)
    val cacheStorageBytes: StateFlow<Long> = _cacheStorageBytes.asStateFlow()

    init {
        loadIndex()
    }

    private fun refreshStorageSize() {
        _cacheStorageBytes.value = computeMusicCacheBytes(cacheDir)
    }

    private fun indexCachedArtworkNames() {
        cachedArtworkNames.clear()
        artworkDir.listFiles()?.forEach { file ->
            if (file.isFile && file.length() > 0L && !file.name.endsWith(".tmp")) {
                cachedArtworkNames.add(file.name)
            }
        }
    }

    private fun loadIndex() {
        val raw = prefs.getString("offline_tracks_json", null)
        if (raw != null) {
            try {
                val arr = JSONArray(raw)
                val validMap = LinkedHashMap<String, OfflineMusicRecord>()
                var changed = false
                for (i in 0 until arr.length()) {
                    val parsed = OfflineMusicRecord.fromJson(arr.optJSONObject(i) ?: continue) ?: continue
                    val file = File(parsed.localFilePath)
                    if (file.exists() && file.length() > 0L) {
                        validMap[parsed.rawPath] = parsed
                    } else {
                        changed = true
                    }
                }
                _offlineRecords.value = validMap
                if (changed) persistIndex(validMap)
            } catch (_: Exception) {
            }
        }
        indexCachedArtworkNames()
        refreshStorageSize()
    }

    private fun persistIndex(map: Map<String, OfflineMusicRecord>) {
        val arr = JSONArray()
        map.values.forEach { arr.put(it.toJson()) }
        prefs.edit().putString("offline_tracks_json", arr.toString()).apply()
    }

    fun isCached(rawPath: String): Boolean {
        val rec = _offlineRecords.value[rawPath] ?: return false
        val file = File(rec.localFilePath)
        return file.exists() && file.length() > 0L
    }

    fun getOfflineMusicTracks(): List<MusicTrack> {
        return _offlineRecords.value.values
            .sortedByDescending { it.downloadedAtTs }
            .map { it.toMusicTrack() }
    }

    fun resolvePlayableUriOrRemote(rawPath: String, remoteStreamUrl: String): String {
        val rec = _offlineRecords.value[rawPath] ?: return remoteStreamUrl
        val file = File(rec.localFilePath)
        return if (file.exists() && file.length() > 0L) {
            Uri.fromFile(file).toString()
        } else {
            remoteStreamUrl
        }
    }

    fun toggleOfflineTrack(track: MusicTrack, baseUrl: String, token: String) {
        val key = track.filePath
        val existingJob = synchronized(activeDownloads) { activeDownloads[key] }
        if (existingJob != null) {
            existingJob.cancel()
            synchronized(activeDownloads) { activeDownloads.remove(key) }
            _downloadingProgress.update { it - key }
            return
        }

        if (isCached(key)) {
            removeOfflineTrack(key)
        } else {
            downloadTrackOffline(track, baseUrl, token)
        }
    }

    fun downloadTrackOffline(track: MusicTrack, baseUrl: String, token: String) {
        val key = track.filePath
        val effectiveBase = baseUrl.trim().trimEnd('/')
        if (effectiveBase.isBlank() || isCached(key)) return

        synchronized(activeDownloads) {
            if (activeDownloads.containsKey(key)) return
            val job = scope.launch {
                val streamUrl = MusicUrlBuilder.buildMusicStreamUrl(effectiveBase, track.id, token)
                val ext = track.filePath.substringAfterLast('.', "mp3").ifBlank { "mp3" }
                val destFile = File(cacheDir, "track_${track.id}_${key.hashCode().toUInt()}.$ext")
                val tmpFile = File(cacheDir, "${destFile.name}.tmp")

                _downloadingProgress.update { it + (key to 0.01f) }
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(streamUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10000
                        readTimeout = 30000
                        requestMethod = "GET"
                        if (token.isNotBlank()) {
                            val bearer = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
                            setRequestProperty("Authorization", bearer)
                        }
                    }
                    val code = conn.responseCode
                    if (code !in 200..299) throw IllegalStateException("HTTP $code")

                    val totalBytes = conn.contentLengthLong
                    var downloadedBytes = 0L
                    conn.inputStream.use { input ->
                        FileOutputStream(tmpFile).use { output ->
                            val buf = ByteArray(16 * 1024)
                            var read = input.read(buf)
                            var lastReported = 0f
                            while (read != -1 && isActive) {
                                output.write(buf, 0, read)
                                downloadedBytes += read
                                if (totalBytes > 0L) {
                                    val frac = (downloadedBytes.toFloat() / totalBytes).coerceIn(0.02f, 0.99f)
                                    if (frac - lastReported >= 0.05f) {
                                        lastReported = frac
                                        _downloadingProgress.update { it + (key to frac) }
                                    }
                                }
                                read = input.read(buf)
                            }
                        }
                    }
                    if (!isActive) {
                        tmpFile.delete()
                        return@launch
                    }

                    if (destFile.exists()) destFile.delete()
                    if (!tmpFile.renameTo(destFile)) {
                        tmpFile.copyTo(destFile, overwrite = true)
                        tmpFile.delete()
                    }

                    val record = OfflineMusicRecord(
                        id = track.id,
                        rawPath = track.filePath,
                        localFilePath = destFile.absolutePath,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        durationSec = track.duration,
                        imagePath = track.imagePath,
                        subsPath = track.subsPath,
                        ytUri = track.ytUri,
                        size = destFile.length()
                    )
                    _offlineRecords.update { current ->
                        val updated = LinkedHashMap(current)
                        updated[key] = record
                        persistIndex(updated)
                        updated
                    }
                    refreshStorageSize()

                    if (track.imagePath.isNotBlank()) {
                        val artUrl = MusicUrlBuilder.buildMusicArtworkUrl(effectiveBase, track.imagePath, token)
                        persistUsedArtworkBlocking(artUrl)
                    }
                } catch (_: Exception) {
                    tmpFile.delete()
                } finally {
                    conn?.disconnect()
                    synchronized(activeDownloads) { activeDownloads.remove(key) }
                    _downloadingProgress.update { it - key }
                }
            }
            activeDownloads[key] = job
        }
    }

    fun removeOfflineTrack(rawPath: String) {
        val removed = _offlineRecords.value[rawPath]
        _offlineRecords.update { current ->
            val updated = LinkedHashMap(current)
            updated.remove(rawPath)
            persistIndex(updated)
            updated
        }
        removed?.let { runCatching { File(it.localFilePath).delete() } }
        refreshStorageSize()
    }

    fun clearAll() {
        synchronized(activeDownloads) {
            activeDownloads.values.forEach { it.cancel() }
            activeDownloads.clear()
        }
        _downloadingProgress.value = emptyMap()
        runCatching {
            cacheDir.listFiles()?.forEach { child -> child.deleteRecursively() }
            artworkDir.mkdirs()
        }
        cachedArtworkNames.clear()
        _offlineRecords.value = emptyMap()
        prefs.edit().remove("offline_tracks_json").apply()
        refreshStorageSize()
    }

    fun getCachedArtworkFile(artworkUrlOrPath: String?): File? {
        if (artworkUrlOrPath.isNullOrBlank()) return null
        val fileName = MusicArtworkCache.fileNameFor(artworkUrlOrPath)
        if (fileName.isBlank()) return null
        if (cachedArtworkNames.isNotEmpty() && !cachedArtworkNames.contains(fileName)) {
            val probe = File(artworkDir, fileName)
            if (probe.exists() && probe.length() > 0L) {
                cachedArtworkNames.add(fileName)
                return probe
            }
            return null
        }
        val file = File(artworkDir, fileName)
        return if (file.exists() && file.length() > 0L) {
            cachedArtworkNames.add(fileName)
            file
        } else {
            cachedArtworkNames.remove(fileName)
            null
        }
    }

    fun persistUsedArtworkAsync(artworkUrl: String?) {
        if (artworkUrl.isNullOrBlank()) return
        val fileName = MusicArtworkCache.fileNameFor(artworkUrl)
        if (fileName.isBlank()) return
        if (cachedArtworkNames.contains(fileName)) return
        if (!inFlightArtwork.add(fileName)) return

        scope.launch {
            try {
                persistUsedArtworkBlocking(artworkUrl, skipInFlightCheck = true)
            } finally {
                inFlightArtwork.remove(fileName)
            }
        }
    }

    @OptIn(ExperimentalCoilApi::class)
    fun persistUsedArtworkBlocking(artworkUrl: String?, skipInFlightCheck: Boolean = false): File? {
        if (artworkUrl.isNullOrBlank()) return null
        val fileName = MusicArtworkCache.fileNameFor(artworkUrl)
        if (fileName.isBlank()) return null

        val destFile = File(artworkDir, fileName)
        if (destFile.exists() && destFile.length() > 0L) {
            cachedArtworkNames.add(fileName)
            return destFile
        }

        if (!skipInFlightCheck && !inFlightArtwork.add(fileName)) {
            return null
        }

        return try {
            artworkDir.mkdirs()
            val tmpFile = File(artworkDir, "$fileName.tmp")
            val diskKey = MusicArtworkCache.diskCacheKey(artworkUrl)

            val copiedFromCoil = runCatching {
                val snapshot = SingletonImageLoader.get(appContext).diskCache?.openSnapshot(diskKey)
                snapshot?.use { snap ->
                    val src = snap.data.toFile()
                    if (src.exists() && src.length() > 0L) {
                        src.copyTo(tmpFile, overwrite = true)
                        promoteTempArtworkFile(tmpFile, destFile, fileName)
                    } else false
                } ?: false
            }.getOrDefault(false)

            if (copiedFromCoil) return destFile

            if (artworkUrl.startsWith("http://", ignoreCase = true) ||
                artworkUrl.startsWith("https://", ignoreCase = true)
            ) {
                var conn: HttpURLConnection? = null
                try {
                    conn = (URL(artworkUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 8000
                        readTimeout = 15000
                        requestMethod = "GET"
                        val token = TokenManager.getInstance(appContext).getToken()
                        if (!token.isNullOrBlank()) {
                            val bearer = if (token.startsWith("Bearer ", ignoreCase = true)) token else "Bearer $token"
                            setRequestProperty("Authorization", bearer)
                        }
                    }
                    if (conn.responseCode in 200..299) {
                        conn.inputStream.use { input ->
                            FileOutputStream(tmpFile).use { output -> input.copyTo(output) }
                        }
                        if (promoteTempArtworkFile(tmpFile, destFile, fileName)) {
                            return destFile
                        }
                    }
                } finally {
                    conn?.disconnect()
                }
            }
            tmpFile.delete()
            null
        } catch (_: Exception) {
            runCatching { File(artworkDir, "$fileName.tmp").delete() }
            null
        } finally {
            if (!skipInFlightCheck) inFlightArtwork.remove(fileName)
        }
    }

    private fun promoteTempArtworkFile(tmpFile: File, destFile: File, fileName: String): Boolean {
        if (!tmpFile.exists() || tmpFile.length() <= 0L) {
            tmpFile.delete()
            return false
        }
        if (destFile.exists()) destFile.delete()
        val moved = tmpFile.renameTo(destFile) || runCatching {
            tmpFile.copyTo(destFile, overwrite = true)
            tmpFile.delete()
            true
        }.getOrDefault(false)
        if (moved && destFile.exists() && destFile.length() > 0L) {
            cachedArtworkNames.add(fileName)
            refreshStorageSize()
            return true
        }
        tmpFile.delete()
        return false
    }

    companion object {
        const val MUSIC_CACHE_DIR_NAME = "music"

        @Volatile
        private var instance: MusicOfflineCacheManager? = null

        fun getInstance(context: Context): MusicOfflineCacheManager {
            return instance ?: synchronized(this) {
                instance ?: MusicOfflineCacheManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
