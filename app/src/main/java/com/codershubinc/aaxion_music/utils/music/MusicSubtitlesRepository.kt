package com.codershubinc.aaxion_music.utils.music

import android.content.Context
import com.codershubinc.aaxion_music.utils.HttpClient
import com.codershubinc.aaxion_music.utils.TokenManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class CachedMusicSubtitles(
    val trackKey: String,
    val cues: List<SubtitleCue>,
    val language: String,
    val format: String,
    val subsPath: String,
    val isAutoCaptions: Boolean
)

sealed interface MusicSubtitlesUiState {
    data object Idle : MusicSubtitlesUiState
    data class Loading(val trackKey: String, val tryingAutoCaptions: Boolean = false) : MusicSubtitlesUiState
    data class Ready(
        val trackKey: String,
        val cues: List<SubtitleCue>,
        val language: String,
        val format: String,
        val subsPath: String,
        val isAutoCaptions: Boolean
    ) : MusicSubtitlesUiState

    data class NotFound(
        val trackKey: String,
        val message: String,
        val canTryAutoCaptions: Boolean,
        val isUnsupportedTrack: Boolean = false
    ) : MusicSubtitlesUiState

    data class Error(
        val trackKey: String,
        val message: String,
        val canTryAutoCaptions: Boolean = true
    ) : MusicSubtitlesUiState
}

private data class NegativeSubtitleRecord(
    val manualNotFound: Boolean = false,
    val autoNotFound: Boolean = false
)

class MusicSubtitlesRepository private constructor() {

    private val cacheLock = Any()
    private val parsedCache = object : LinkedHashMap<String, CachedMusicSubtitles>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CachedMusicSubtitles>?): Boolean {
            return size > 48
        }
    }
    private val negativeCache = LinkedHashMap<String, NegativeSubtitleRecord>(64, 0.75f, true)

    @Volatile
    private var latestRequestedTrackKey: String = ""

    private val _uiState = MutableStateFlow<MusicSubtitlesUiState>(MusicSubtitlesUiState.Idle)
    val uiState: StateFlow<MusicSubtitlesUiState> = _uiState.asStateFlow()

    companion object {
        @Volatile
        private var instance: MusicSubtitlesRepository? = null

        fun getInstance(): MusicSubtitlesRepository {
            return instance ?: synchronized(this) {
                instance ?: MusicSubtitlesRepository().also { instance = it }
            }
        }

        fun buildTrackKey(trackId: Long?, videoId: String?, rawPath: String = ""): String {
            return when {
                trackId != null -> "id:$trackId"
                !videoId.isNullOrBlank() -> "vid:$videoId"
                rawPath.isNotBlank() -> "path:$rawPath"
                else -> "unknown"
            }
        }
    }

    suspend fun loadSubtitles(
        context: Context,
        trackId: Long?,
        subsPath: String = "",
        ytUri: String = "",
        rawPath: String = "",
        baseUrl: String = "",
        tryAutoCaptions: Boolean = false,
        forceRefresh: Boolean = false,
        onSubsPathResolved: ((Long, String) -> Unit)? = null
    ) {
        val extractedVideoId = MusicSubtitleParser.extractYouTubeVideoId(ytUri, rawPath)
        val trackKey = buildTrackKey(trackId, extractedVideoId, rawPath)
        latestRequestedTrackKey = trackKey

        if (trackId == null && extractedVideoId.isNullOrBlank()) {
            emitIfCurrent(
                trackKey,
                MusicSubtitlesUiState.NotFound(
                    trackKey = trackKey,
                    message = "Subtitles are only available for library or YouTube-linked tracks.",
                    canTryAutoCaptions = false,
                    isUnsupportedTrack = true
                )
            )
            return
        }

        if (!forceRefresh && !tryAutoCaptions) {
            val cached = synchronized(cacheLock) { parsedCache[trackKey] }
            if (cached != null && cached.cues.isNotEmpty()) {
                emitIfCurrent(
                    trackKey,
                    MusicSubtitlesUiState.Ready(
                        trackKey = trackKey,
                        cues = cached.cues,
                        language = cached.language,
                        format = cached.format,
                        subsPath = cached.subsPath,
                        isAutoCaptions = cached.isAutoCaptions
                    )
                )
                return
            }
        }

        if (!forceRefresh) {
            val neg = synchronized(cacheLock) { negativeCache[trackKey] }
            if (neg != null) {
                if (tryAutoCaptions && neg.autoNotFound) {
                    emitIfCurrent(
                        trackKey,
                        MusicSubtitlesUiState.NotFound(
                            trackKey = trackKey,
                            message = "No subtitles or auto-captions found for this track.",
                            canTryAutoCaptions = false
                        )
                    )
                    return
                }
                if (!tryAutoCaptions && neg.manualNotFound) {
                    emitIfCurrent(
                        trackKey,
                        MusicSubtitlesUiState.NotFound(
                            trackKey = trackKey,
                            message = "No official subtitles found for this track.",
                            canTryAutoCaptions = !neg.autoNotFound
                        )
                    )
                    return
                }
            }
        }

        val tokenManager = TokenManager.getInstance(context)
        val effectiveBase = baseUrl.ifBlank { tokenManager.getLastActiveUrl().orEmpty() }.trim().trimEnd('/')
        if (effectiveBase.isBlank()) {
            emitIfCurrent(
                trackKey,
                MusicSubtitlesUiState.Error(
                    trackKey = trackKey,
                    message = "Server disconnected. Reconnect to load lyrics.",
                    canTryAutoCaptions = !tryAutoCaptions
                )
            )
            return
        }

        emitIfCurrent(
            trackKey,
            MusicSubtitlesUiState.Loading(trackKey = trackKey, tryingAutoCaptions = tryAutoCaptions)
        )

        val token = tokenManager.getToken().orEmpty()

        val result = withContext(Dispatchers.IO) {
            val resolvedTrackId = trackId ?: 0L
            // 1. Fast path when subsPath already populated
            if (subsPath.isNotBlank() && !forceRefresh && !tryAutoCaptions && trackId != null) {
                val streamUrl = MusicUrlBuilder.buildMusicSubsStreamUrl(effectiveBase, trackId, token)
                val streamRes = HttpClient.get(streamUrl, token, context)
                val body = streamRes.getOrNull()
                if (!body.isNullOrBlank()) {
                    val format = subsPath.substringAfterLast('.', "vtt")
                    val cues = MusicSubtitleParser.parse(body, format)
                    if (cues.isNotEmpty()) {
                        return@withContext CachedMusicSubtitles(
                            trackKey = trackKey,
                            cues = cues,
                            language = "en",
                            format = format,
                            subsPath = subsPath,
                            isAutoCaptions = false
                        ) to null
                    }
                }
            }

            // 2. Fetch or generate subtitles via POST /api/v1/music/subs
            if (trackId != null) {
                val subsUrl = MusicUrlBuilder.buildMusicSubsRequestUrl(
                    baseUrl = effectiveBase,
                    trackId = resolvedTrackId,
                    format = "vtt",
                    auto = tryAutoCaptions,
                    force = forceRefresh
                )
                val payload = JSONObject().apply {
                    put("id", resolvedTrackId)
                    put("format", "vtt")
                    if (tryAutoCaptions) put("auto", true)
                    if (forceRefresh) put("force", true)
                }
                val postRes = HttpClient.postJson(subsUrl, payload, token, context)
                if (postRes.isFailure) {
                    val msg = postRes.exceptionOrNull()?.message.orEmpty()
                    if (msg.startsWith("HTTP 404")) {
                        synchronized(cacheLock) {
                            val prev = negativeCache[trackKey] ?: NegativeSubtitleRecord()
                            negativeCache[trackKey] = if (tryAutoCaptions) {
                                prev.copy(manualNotFound = true, autoNotFound = true)
                            } else {
                                prev.copy(manualNotFound = true)
                            }
                        }
                        return@withContext null to MusicSubtitlesUiState.NotFound(
                            trackKey = trackKey,
                            message = if (tryAutoCaptions) {
                                "No subtitles or auto-captions found for this track."
                            } else {
                                "No subtitles available for this track."
                            },
                            canTryAutoCaptions = !tryAutoCaptions
                        )
                    }
                    return@withContext null to MusicSubtitlesUiState.Error(
                        trackKey = trackKey,
                        message = "Couldn't load subtitles.",
                        canTryAutoCaptions = !tryAutoCaptions
                    )
                }

                val metaJson = runCatching { JSONObject(postRes.getOrNull().orEmpty()) }.getOrNull()
                val resolvedPath = metaJson?.optString("subsPath", "").orEmpty()
                val resolvedLang = metaJson?.optString("language", "en").orEmpty().ifBlank { "en" }
                val resolvedFormat = metaJson?.optString("format", "vtt").orEmpty().ifBlank { "vtt" }
                if (resolvedPath.isNotBlank()) {
                    onSubsPathResolved?.invoke(resolvedTrackId, resolvedPath)
                }

                val streamUrl = MusicUrlBuilder.buildMusicSubsStreamUrl(effectiveBase, resolvedTrackId, token)
                val body = HttpClient.get(streamUrl, token, context).getOrNull().orEmpty()
                val cues = MusicSubtitleParser.parse(body, resolvedFormat)
                if (cues.isEmpty()) {
                    return@withContext null to MusicSubtitlesUiState.NotFound(
                        trackKey = trackKey,
                        message = "Subtitle file contained no timed lyrics.",
                        canTryAutoCaptions = !tryAutoCaptions
                    )
                }
                return@withContext CachedMusicSubtitles(
                    trackKey = trackKey,
                    cues = cues,
                    language = resolvedLang,
                    format = resolvedFormat,
                    subsPath = resolvedPath,
                    isAutoCaptions = tryAutoCaptions
                ) to null
            }

            null to MusicSubtitlesUiState.NotFound(
                trackKey = trackKey,
                message = "No subtitles available.",
                canTryAutoCaptions = false
            )
        }

        val (cachedReady, failureState) = result
        if (cachedReady != null) {
            synchronized(cacheLock) {
                negativeCache.remove(trackKey)
                parsedCache[trackKey] = cachedReady
            }
            emitIfCurrent(
                trackKey,
                MusicSubtitlesUiState.Ready(
                    trackKey = trackKey,
                    cues = cachedReady.cues,
                    language = cachedReady.language,
                    format = cachedReady.format,
                    subsPath = cachedReady.subsPath,
                    isAutoCaptions = cachedReady.isAutoCaptions
                )
            )
        } else if (failureState != null) {
            emitIfCurrent(trackKey, failureState)
        }
    }

    private fun emitIfCurrent(trackKey: String, state: MusicSubtitlesUiState) {
        if (latestRequestedTrackKey == trackKey) {
            _uiState.value = state
        }
    }
}
