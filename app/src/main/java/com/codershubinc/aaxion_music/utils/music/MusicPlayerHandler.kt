package com.codershubinc.aaxion_music.utils.music

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Application-scoped Music playback handler backed by Media3 [PlaybackService].
 * Owns queue management, offline fallback, persistent queue progress, and `isQueueVisible`.
 */
class MusicPlayerHandler private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val queueController = MusicQueueController()
    private val offlineCacheManager = MusicOfflineCacheManager.getInstance(appContext)
    private val historyManager = MusicHistoryManager.getInstance(appContext)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var progressJob: Job? = null

    private var activeBaseUrl: String = ""
    private var activeToken: String = ""
    private var activeQueueLabel: String = "Music Library"
    private var lastQueueProgressSyncAt: Long = 0L

    @Volatile
    private var seekGuardUntilElapsedMs: Long = 0L

    @Volatile
    private var seekGuardTargetMs: Long = -1L

    private val _state = MutableStateFlow(MusicPlayerState(isQueueVisible = readQueueVisiblePref()))
    val state: StateFlow<MusicPlayerState> = _state.asStateFlow()

    private val _queueItems = MutableStateFlow<List<MusicQueueEntry>>(emptyList())
    val queueItems: StateFlow<List<MusicQueueEntry>> = _queueItems.asStateFlow()

    init {
        connectController()
    }

    private fun connectController() {
        val sessionToken = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            val ctrl = runCatching { future.get() }.getOrNull() ?: return@addListener
            controller = ctrl
            ctrl.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _state.update { it.copy(isPlaying = isPlaying, isBuffering = false) }
                    if (isPlaying) startProgressTracker() else {
                        stopProgressTracker()
                        persistQueueProgressNow(force = true)
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val buffering = playbackState == Player.STATE_BUFFERING
                    val ctrlDur = ctrl.duration.takeIf { it > 0L } ?: 0L
                    _state.update { prev ->
                        prev.copy(
                            isBuffering = buffering,
                            durationMs = if (ctrlDur > 0L) ctrlDur else prev.durationMs
                        )
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    val ctrlIndex = ctrl.currentMediaItemIndex
                    if (ctrlIndex >= 0 && ctrlIndex < queueController.size) {
                        val selected = queueController.selectIndex(ctrlIndex)
                        if (selected != null) {
                            applyActiveTrackMetadata(selected)
                            publishQueueSnapshot()
                            persistQueueProgressNow(force = true)
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    _state.update {
                        it.copy(
                            isPlaying = false,
                            isBuffering = false,
                            errorMessage = "Playback failed (${error.errorCodeName})"
                        )
                    }
                }
            })

            // Sync if service already held an active session across activity restart
            val currentIdx = ctrl.currentMediaItemIndex
            if (currentIdx >= 0 && ctrl.mediaItemCount > 0 && queueController.size == 0) {
                val trackId = ctrl.currentMediaItem?.mediaId?.toLongOrNull()
                if (trackId != null) {
                    _state.update {
                        it.copy(
                            isPlaying = ctrl.isPlaying,
                            durationMs = ctrl.duration.coerceAtLeast(0L),
                            currentPositionMs = ctrl.currentPosition.coerceAtLeast(0L)
                        )
                    }
                }
            }
        }, MoreExecutors.directExecutor())
    }

    fun playMusicQueue(
        tracks: List<MusicTrack>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        token: String,
        baseUrl: String,
        queueLabel: String = "Music Library",
        initialPositionMs: Long = 0L
    ) {
        if (tracks.isEmpty()) return
        activeBaseUrl = baseUrl.trim().trimEnd('/')
        activeToken = token
        activeQueueLabel = queueLabel

        val idx = queueController.setQueue(tracks, startIndex, shuffle)
        publishQueueSnapshot()
        val track = queueController.getCurrentTrack() ?: return

        val ctrl = controller
        if (ctrl == null) {
            connectController()
            _state.update {
                it.copy(
                    currentTrack = track,
                    isVisible = true,
                    errorMessage = null
                )
            }
            return
        }

        val mediaItems = queueController.snapshotTracks().map { buildMediaItem(it) }
        ctrl.repeatMode = if (_state.value.isLooping) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        ctrl.playbackParameters = PlaybackParameters(_state.value.playbackSpeed)
        ctrl.setMediaItems(mediaItems, idx.coerceAtLeast(0), initialPositionMs.coerceAtLeast(0L))
        ctrl.prepare()
        ctrl.play()

        applyActiveTrackMetadata(track)
        _state.update {
            it.copy(
                currentPositionMs = initialPositionMs.coerceAtLeast(0L),
                isVisible = true,
                isShuffle = queueController.isShuffleEnabled,
                errorMessage = null
            )
        }
        startProgressTracker()
        persistQueueProgressNow(force = true)
    }

    fun resumeSavedQueue(
        session: SavedAudioQueueSession,
        token: String,
        baseUrl: String
    ) {
        val tracks = session.items.map { it.toMusicTrack() }
        if (tracks.isEmpty()) return
        playMusicQueue(
            tracks = tracks,
            startIndex = session.currentIndex.coerceIn(0, tracks.lastIndex),
            shuffle = false,
            token = token,
            baseUrl = baseUrl,
            queueLabel = session.queueLabel,
            initialPositionMs = session.positionMs
        )
    }

    fun playQueueAtIndex(index: Int) {
        val track = queueController.selectIndex(index) ?: return
        controller?.seekToDefaultPosition(index)
        controller?.play()
        applyActiveTrackMetadata(track)
        publishQueueSnapshot()
        persistQueueProgressNow(force = true)
    }

    fun toggleShuffle() {
        if (queueController.size <= 1) return
        val newShuffle = queueController.toggleShuffle()
        val currentIdx = queueController.currentIndex
        val pos = controller?.currentPosition ?: 0L
        val wasPlaying = _state.value.isPlaying
        controller?.let { ctrl ->
            val items = queueController.snapshotTracks().map { buildMediaItem(it) }
            ctrl.setMediaItems(items, currentIdx.coerceAtLeast(0), pos.coerceAtLeast(0L))
            ctrl.prepare()
            if (wasPlaying) ctrl.play()
        }
        _state.update { it.copy(isShuffle = newShuffle, queueIndex = currentIdx) }
        publishQueueSnapshot()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        if (!queueController.moveItem(fromIndex, toIndex)) return
        controller?.moveMediaItem(fromIndex, toIndex)
        publishQueueSnapshot()
        persistQueueProgressNow(force = true)
    }

    fun playQueueItemNext(index: Int) {
        val oldIdx = index
        if (!queueController.playItemNext(index)) return
        val destIdx = (queueController.currentIndex + 1).coerceIn(0, (queueController.size - 1).coerceAtLeast(0))
        controller?.moveMediaItem(oldIdx, if (oldIdx < destIdx) destIdx else destIdx)
        publishQueueSnapshot()
        persistQueueProgressNow(force = true)
    }

    fun removeQueueItem(index: Int) {
        when (queueController.removeItem(index)) {
            QueueRemoveOutcome.IGNORED -> Unit
            QueueRemoveOutcome.QUEUE_EMPTIED -> close()
            QueueRemoveOutcome.QUEUE_UPDATED -> {
                controller?.removeMediaItem(index)
                publishQueueSnapshot()
                persistQueueProgressNow(force = true)
            }
            QueueRemoveOutcome.ACTIVE_TRACK_CHANGED -> {
                controller?.removeMediaItem(index)
                queueController.getCurrentTrack()?.let { next ->
                    applyActiveTrackMetadata(next)
                    controller?.seekToDefaultPosition(queueController.currentIndex)
                    controller?.play()
                }
                publishQueueSnapshot()
                persistQueueProgressNow(force = true)
            }
        }
    }

    fun playNextInQueue(track: MusicTrack, token: String, baseUrl: String) {
        activeBaseUrl = baseUrl.trim().trimEnd('/')
        activeToken = token
        if (queueController.size == 0) {
            playMusicQueue(listOf(track), 0, false, token, baseUrl)
            return
        }
        val insertIdx = (queueController.currentIndex + 1).coerceIn(0, queueController.size)
        val existingIdx = queueController.snapshotTracks().indexOfFirst { it.filePath == track.filePath }
        if (existingIdx >= 0) {
            playQueueItemNext(existingIdx)
            return
        }
        if (queueController.insertNext(track)) {
            controller?.addMediaItem(insertIdx, buildMediaItem(track))
            publishQueueSnapshot()
            persistQueueProgressNow(force = true)
        }
    }

    fun addToQueue(track: MusicTrack, token: String, baseUrl: String) {
        activeBaseUrl = baseUrl.trim().trimEnd('/')
        activeToken = token
        if (queueController.size == 0) {
            playMusicQueue(listOf(track), 0, false, token, baseUrl)
            return
        }
        if (queueController.append(track)) {
            controller?.addMediaItem(buildMediaItem(track))
            publishQueueSnapshot()
            persistQueueProgressNow(force = true)
        }
    }

    fun playPlaylist(playlist: MusicPlaylist, token: String, baseUrl: String) {
        val tracks = playlist.items.map { it.toMusicTrack() }
        if (tracks.isEmpty()) return
        playMusicQueue(
            tracks = tracks,
            startIndex = 0,
            shuffle = false,
            token = token,
            baseUrl = baseUrl,
            queueLabel = playlist.name
        )
    }

    fun currentQueueForPlaylist(): List<SavedAudioQueueTrack> =
        queueController.snapshotTracks().map { SavedAudioQueueTrack.fromMusicTrack(it) }

    fun toggleCurrentTrackOffline() {
        val track = queueController.getCurrentTrack() ?: return
        offlineCacheManager.toggleOfflineTrack(track, activeBaseUrl, activeToken)
    }

    fun toggleQueueItemOffline(index: Int) {
        val track = queueController.snapshotTracks().getOrNull(index) ?: return
        offlineCacheManager.toggleOfflineTrack(track, activeBaseUrl, activeToken)
    }

    fun playNext() {
        val next = queueController.nextTrack(_state.value.isLooping) ?: return
        controller?.seekToNextMediaItem()
        applyActiveTrackMetadata(next)
        publishQueueSnapshot()
    }

    fun playPrevious() {
        val currentPos = controller?.currentPosition ?: _state.value.currentPositionMs
        if (currentPos > 3000L || !queueController.hasPrevious()) {
            seekTo(0L)
            return
        }
        val prev = queueController.previousTrack() ?: return
        controller?.seekToPreviousMediaItem()
        applyActiveTrackMetadata(prev)
        publishQueueSnapshot()
    }

    fun togglePlayPause() {
        if (_state.value.isPlaying) pause() else play()
    }

    fun play() {
        controller?.play()
    }

    fun pause() {
        controller?.pause()
    }

    fun seekTo(positionMs: Long) {
        val dur = _state.value.durationMs
        val clamped = if (dur > 0L) positionMs.coerceIn(0L, dur) else positionMs.coerceAtLeast(0L)
        seekGuardTargetMs = clamped
        seekGuardUntilElapsedMs = SystemClock.elapsedRealtime() + 650L
        controller?.seekTo(clamped)
        _state.update { it.copy(currentPositionMs = clamped) }
        persistQueueProgressNow(force = true)
    }

    fun seekRelative(offsetMs: Long) {
        seekTo(_state.value.currentPositionMs + offsetMs)
    }

    fun toggleLoop() {
        val nextLoop = !_state.value.isLooping
        controller?.repeatMode = if (nextLoop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        _state.update { it.copy(isLooping = nextLoop) }
    }

    fun setPlaybackSpeed(speed: Float) {
        controller?.playbackParameters = PlaybackParameters(speed)
        _state.update { it.copy(playbackSpeed = speed) }
    }

    fun setExpanded(expanded: Boolean) {
        _state.update { it.copy(isExpanded = expanded) }
    }

    fun setImmersiveQueueVisible(visible: Boolean) {
        writeQueueVisibleToPrefs(appContext, visible)
        _state.update { it.copy(isQueueVisible = visible) }
    }

    fun toggleImmersiveQueue() {
        setImmersiveQueueVisible(!_state.value.isQueueVisible)
    }

    fun updateTrackSubsPath(trackId: Long, subsPath: String) {
        if (subsPath.isBlank()) return
        queueController.updateTrackSubsPath(trackId, subsPath)
        _state.update { prev ->
            val curr = prev.currentTrack
            if (curr != null && curr.id == trackId && curr.subsPath != subsPath) {
                prev.copy(currentTrack = curr.copy(subsPath = subsPath))
            } else {
                prev
            }
        }
    }

    fun close() {
        persistQueueProgressNow(force = true)
        stopProgressTracker()
        controller?.stop()
        controller?.clearMediaItems()
        queueController.clear()
        _queueItems.value = emptyList()
        _state.update { MusicPlayerState(isQueueVisible = readQueueVisiblePref()) }
    }

    private fun buildMediaItem(track: MusicTrack): MediaItem {
        val remoteUrl = MusicUrlBuilder.buildMusicStreamUrl(activeBaseUrl, track.id, activeToken)
        val playableUri = offlineCacheManager.resolvePlayableUriOrRemote(track.filePath, remoteUrl)
        val artworkUrl = if (activeBaseUrl.isNotBlank() && track.imagePath.isNotBlank()) {
            MusicUrlBuilder.buildMusicArtworkUrl(activeBaseUrl, track.imagePath, activeToken)
        } else null
        val localArt = offlineCacheManager.getCachedArtworkFile(artworkUrl)

        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(playableUri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(track.cleanTitle)
                    .setArtist(track.displayArtist)
                    .setAlbumTitle(track.album)
                    .apply {
                        val artUriStr = localArt?.let { Uri.fromFile(it).toString() } ?: artworkUrl
                        if (!artUriStr.isNullOrBlank()) setArtworkUri(Uri.parse(artUriStr))
                    }
                    .build()
            )
            .build()
    }

    private fun applyActiveTrackMetadata(track: MusicTrack) {
        val streamUrl = MusicUrlBuilder.buildMusicStreamUrl(activeBaseUrl, track.id, activeToken)
        val artUrl = if (activeBaseUrl.isNotBlank() && track.imagePath.isNotBlank()) {
            MusicUrlBuilder.buildMusicArtworkUrl(activeBaseUrl, track.imagePath, activeToken)
        } else null
        val spec = formatAudioSpecLabel(codec = track.codecLabel)

        _state.update {
            it.copy(
                currentTrack = track,
                streamUrl = streamUrl,
                artworkUrl = artUrl,
                durationMs = track.durationMs,
                queueSize = queueController.size,
                queueIndex = queueController.currentIndex,
                audioSpecLabel = spec,
                errorMessage = null
            )
        }
    }

    private fun publishQueueSnapshot() {
        _queueItems.value = queueController.snapshotEntries(activeBaseUrl, activeToken)
        _state.update {
            it.copy(
                queueSize = queueController.size,
                queueIndex = queueController.currentIndex
            )
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val ctrl = controller
                if (ctrl != null && ctrl.isPlaying) {
                    val nowElapsed = SystemClock.elapsedRealtime()
                    val pos = ctrl.currentPosition.coerceAtLeast(0L)
                    val dur = ctrl.duration.takeIf { it > 0L } ?: _state.value.durationMs
                    val effectivePos = if (nowElapsed < seekGuardUntilElapsedMs && seekGuardTargetMs >= 0L) {
                        seekGuardTargetMs
                    } else {
                        pos
                    }
                    _state.update { prev ->
                        prev.copy(currentPositionMs = effectivePos, durationMs = dur)
                    }
                    persistQueueProgressNow(force = false)
                }
                delay(250L)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
    }

    private fun persistQueueProgressNow(force: Boolean) {
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastQueueProgressSyncAt < 2500L) return
        val tracks = queueController.snapshotTracks()
        val idx = queueController.currentIndex
        if (tracks.isEmpty() || idx !in tracks.indices) return
        lastQueueProgressSyncAt = now
        val snap = _state.value
        historyManager.saveQueueProgress(
            items = tracks.map { SavedAudioQueueTrack.fromMusicTrack(it) },
            currentIndex = idx,
            positionMs = snap.currentPositionMs,
            durationMs = snap.durationMs,
            queueLabel = activeQueueLabel
        )
    }

    private fun readQueueVisiblePref(): Boolean = readQueueVisibleFromPrefs(appContext)

    companion object {
        private const val PREFS_NAME = "aaxion_music_player_prefs"
        private const val KEY_IMMERSIVE_QUEUE_VISIBLE = "immersive_queue_visible"

        internal fun readQueueVisibleFromPrefs(context: Context): Boolean =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getBoolean(KEY_IMMERSIVE_QUEUE_VISIBLE, true)

        internal fun writeQueueVisibleToPrefs(context: Context, visible: Boolean) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_IMMERSIVE_QUEUE_VISIBLE, visible)
                .apply()
        }

        @Volatile
        private var instance: MusicPlayerHandler? = null

        fun getInstance(context: Context): MusicPlayerHandler {
            return instance ?: synchronized(this) {
                instance ?: MusicPlayerHandler(context.applicationContext).also { instance = it }
            }
        }
    }
}

val LocalMusicController = staticCompositionLocalOf<MusicPlayerHandler> {
    error("No MusicPlayerHandler provided")
}

@Composable
fun ProvideMusicController(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val handler = remember(context) { MusicPlayerHandler.getInstance(context) }
    CompositionLocalProvider(LocalMusicController provides handler) {
        content()
    }
}
