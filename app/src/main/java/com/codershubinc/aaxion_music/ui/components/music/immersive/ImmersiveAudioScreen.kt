package com.codershubinc.aaxion_music.ui.components.music.immersive

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_music.ui.theme.AaxionBg
import com.codershubinc.aaxion_music.ui.theme.AccentEmerald
import com.codershubinc.aaxion_music.ui.theme.AccentViolet
import com.codershubinc.aaxion_music.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_music.utils.music.MusicOfflineCacheManager
import com.codershubinc.aaxion_music.utils.music.MusicPlayerHandler
import com.codershubinc.aaxion_music.utils.music.MusicPlayerState
import com.codershubinc.aaxion_music.utils.music.MusicPlaylistRepository
import com.codershubinc.aaxion_music.utils.music.MusicSubtitlesRepository
import com.codershubinc.aaxion_music.utils.music.parseEditorialMusicTitle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun ImmersiveAudioScreen(
    manager: MusicPlayerHandler,
    initialQueueVisible: Boolean = manager.state.value.isQueueVisible,
    onCollapse: () -> Unit
) {
    BackHandler(onBack = onCollapse)

    val initialMeta = remember(manager, initialQueueVisible) {
        manager.state.value.toImmersiveMeta(queueVisibleOverride = initialQueueVisible)
    }
    val meta by remember(manager) {
        manager.state.map { s -> s.toImmersiveMeta() }.distinctUntilChanged()
    }.collectAsState(initial = initialMeta)
    val uiAccent = LocalAccentColor.current

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offlineCacheManager = remember(context) { MusicOfflineCacheManager.getInstance(context) }
    val playlistRepository = remember(context) { MusicPlaylistRepository.getInstance(context) }
    val subtitlesRepository = remember { MusicSubtitlesRepository.getInstance() }
    val subsState by subtitlesRepository.uiState.collectAsState()

    val queueItems by manager.queueItems.collectAsState()
    val offlineRecords by offlineCacheManager.offlineRecords.collectAsState()
    val downloadingProgress by offlineCacheManager.downloadingProgress.collectAsState()
    val isOfflineCached = meta.rawPath.isNotBlank() && meta.rawPath in offlineRecords
    val downloadProgress = if (meta.rawPath.isNotBlank()) downloadingProgress[meta.rawPath] else null
    var showSavePlaylistDialog by rememberSaveable { mutableStateOf(false) }

    val defaultPalette = remember { ArtworkPaletteColors(primary = AccentEmerald, secondary = AccentViolet) }
    var palette by remember(meta.artworkUrl) {
        mutableStateOf(ArtworkColorExtractor.getCachedPalette(meta.artworkUrl) ?: defaultPalette)
    }

    val editorial = remember(meta.title, meta.artist, meta.album) {
        parseEditorialMusicTitle(rawTitle = meta.title, artist = meta.artist, album = meta.album)
    }

    var queueSearchQuery by rememberSaveable { mutableStateOf("") }
    var showLyrics by rememberSaveable { mutableStateOf(true) }
    var showPortraitQueueSheet by rememberSaveable { mutableStateOf(false) }

    val density = LocalDensity.current
    val dismissThresholdPx = remember(density) { with(density) { 96.dp.toPx() } }
    var dismissDragOffsetY by remember { mutableFloatStateOf(0f) }
    var isDismissDragging by remember { mutableStateOf(false) }
    val snappedOffsetY by animateFloatAsState(
        targetValue = if (isDismissDragging) dismissDragOffsetY else 0f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "immersive_swipe_down_y"
    )
    val effectiveDismissY = if (isDismissDragging) dismissDragOffsetY else snappedOffsetY

    val portraitScrollState = rememberScrollState()
    LaunchedEffect(portraitScrollState.isScrollInProgress) {
        if (!portraitScrollState.isScrollInProgress && isDismissDragging) {
            val shouldMinimize = dismissDragOffsetY >= dismissThresholdPx
            isDismissDragging = false
            dismissDragOffsetY = 0f
            if (shouldMinimize) onCollapse()
        }
    }
    val portraitPullDownConnection = remember(dismissThresholdPx, portraitScrollState) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dismissDragOffsetY > 0f && available.y < 0f && source == NestedScrollSource.UserInput) {
                    isDismissDragging = true
                    val next = (dismissDragOffsetY + available.y).coerceAtLeast(0f)
                    val consumedY = next - dismissDragOffsetY
                    dismissDragOffsetY = next
                    return Offset(0f, consumedY)
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && portraitScrollState.value == 0) {
                    isDismissDragging = true
                    dismissDragOffsetY = (dismissDragOffsetY + available.y).coerceAtLeast(0f)
                    return Offset(0f, available.y)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                val pulled = dismissDragOffsetY
                val shouldMinimize = pulled >= dismissThresholdPx || (pulled > 28f && available.y > 850f)
                isDismissDragging = false
                dismissDragOffsetY = 0f
                if (shouldMinimize) {
                    onCollapse()
                    return available
                }
                return Velocity.Zero
            }
        }
    }

    val auraHorizontalShift by animateFloatAsState(
        targetValue = if (meta.isQueueVisible) -0.06f else 0.0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "aura_center_shift"
    )

    val openExternalPlayer: () -> Unit = {
        val url = manager.state.value.streamUrl
        if (url.isNotBlank()) {
            runCatching {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(Uri.parse(url), "audio/*")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(Intent.createChooser(intent, "Open audio in"))
            }
        }
    }

    val triggerSubtitlesFetch: (Boolean, Boolean) -> Unit = { tryAuto, force ->
        scope.launch {
            subtitlesRepository.loadSubtitles(
                context = context,
                trackId = meta.musicTrackId,
                subsPath = meta.subsPath,
                ytUri = meta.ytUri,
                rawPath = meta.rawPath,
                tryAutoCaptions = tryAuto,
                forceRefresh = force,
                onSubsPathResolved = { resolvedId, resolvedPath ->
                    manager.updateTrackSubsPath(resolvedId, resolvedPath)
                }
            )
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                translationY = effectiveDismissY
                val maxH = size.height.coerceAtLeast(1f)
                alpha = (1f - (effectiveDismissY / (maxH * 0.65f))).coerceIn(0.45f, 1f)
            }
            .background(AaxionBg)
            .drawWithCache {
                val primary = palette.primary
                val secondary = palette.secondary
                val auraOneBrush = Brush.radialGradient(
                    colors = listOf(primary.copy(alpha = 0.26f), primary.copy(alpha = 0.08f), Color.Transparent),
                    center = Offset(size.width * 0.42f, size.height * 0.38f),
                    radius = (size.minDimension * 0.54f).coerceAtLeast(1f)
                )
                val auraTwoBrush = Brush.radialGradient(
                    colors = listOf(secondary.copy(alpha = 0.20f), secondary.copy(alpha = 0.06f), Color.Transparent),
                    center = Offset(size.width * 0.62f, size.height * 0.58f),
                    radius = (size.minDimension * 0.46f).coerceAtLeast(1f)
                )
                onDrawBehind {
                    val shiftPx = size.width * auraHorizontalShift
                    translate(left = shiftPx) {
                        drawRect(brush = auraOneBrush, blendMode = BlendMode.Screen)
                        drawRect(brush = auraTwoBrush, blendMode = BlendMode.Screen)
                    }
                }
            }
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        val stageMaxWidth = maxWidth
        val stageMaxHeight = maxHeight
        val isTabletLandscape = stageMaxWidth >= 600.dp && stageMaxWidth > stageMaxHeight

        LaunchedEffect(showLyrics, meta.musicTrackId, meta.rawPath, meta.ytUri) {
            if (showLyrics) {
                subtitlesRepository.loadSubtitles(
                    context = context,
                    trackId = meta.musicTrackId,
                    subsPath = meta.subsPath,
                    ytUri = meta.ytUri,
                    rawPath = meta.rawPath,
                    tryAutoCaptions = false,
                    forceRefresh = false,
                    onSubsPathResolved = { resolvedId, resolvedPath ->
                        manager.updateTrackSubsPath(resolvedId, resolvedPath)
                    }
                )
            }
        }

        val handleDragDelta: (Float) -> Unit = { dragAmount ->
            if (dragAmount > 0f || dismissDragOffsetY > 0f) {
                dismissDragOffsetY = (dismissDragOffsetY + dragAmount).coerceAtLeast(0f)
            }
        }
        val handleDragEnd: () -> Unit = {
            val shouldMinimize = dismissDragOffsetY >= dismissThresholdPx
            isDismissDragging = false
            dismissDragOffsetY = 0f
            if (shouldMinimize) onCollapse()
        }
        val handleDragCancel: () -> Unit = {
            isDismissDragging = false
            dismissDragOffsetY = 0f
        }

        if (isTabletLandscape) {
            TabletImmersiveStage(
                stageMaxWidth = stageMaxWidth,
                stageMaxHeight = stageMaxHeight,
                meta = meta,
                editorial = editorial,
                palette = palette,
                uiAccent = uiAccent,
                onPaletteExtracted = { extracted -> palette = extracted },
                queueItems = queueItems,
                showLandscapeQueue = meta.isQueueVisible,
                showLyrics = showLyrics,
                onToggleLandscapeQueue = { manager.toggleImmersiveQueue() },
                onToggleLyrics = { showLyrics = !showLyrics },
                subsState = subsState,
                onRetrySubtitles = { triggerSubtitlesFetch(false, true) },
                onForceRefreshSubtitles = { triggerSubtitlesFetch(false, true) },
                onTryAutoCaptions = { triggerSubtitlesFetch(true, false) },
                queueSearchQuery = queueSearchQuery,
                onQueueSearchQueryChange = { queueSearchQuery = it },
                offlinePaths = offlineRecords.keys,
                isOfflineCached = isOfflineCached,
                downloadProgress = downloadProgress,
                dismissThresholdPx = dismissThresholdPx,
                onDismissDragStart = { isDismissDragging = true },
                onDismissDragDelta = handleDragDelta,
                onDismissDragEnd = handleDragEnd,
                onDismissDragCancel = handleDragCancel,
                onShowSavePlaylistDialog = { showSavePlaylistDialog = true },
                onOpenExternal = openExternalPlayer,
                manager = manager,
                onCollapse = onCollapse
            )
        } else {
            PortraitImmersiveStage(
                stageMaxWidth = stageMaxWidth,
                stageMaxHeight = stageMaxHeight,
                meta = meta,
                editorial = editorial,
                palette = palette,
                uiAccent = uiAccent,
                onPaletteExtracted = { extracted -> palette = extracted },
                queueItems = queueItems,
                showPortraitLyrics = showLyrics,
                onTogglePortraitLyrics = { showLyrics = !showLyrics },
                subsState = subsState,
                onRetrySubtitles = { triggerSubtitlesFetch(false, true) },
                onForceRefreshSubtitles = { triggerSubtitlesFetch(false, true) },
                onTryAutoCaptions = { triggerSubtitlesFetch(true, false) },
                showPortraitQueueSheet = showPortraitQueueSheet,
                onSetPortraitQueueSheet = { showPortraitQueueSheet = it },
                queueSearchQuery = queueSearchQuery,
                onQueueSearchQueryChange = { queueSearchQuery = it },
                offlinePaths = offlineRecords.keys,
                isOfflineCached = isOfflineCached,
                downloadProgress = downloadProgress,
                portraitScrollState = portraitScrollState,
                portraitPullDownConnection = portraitPullDownConnection,
                dismissThresholdPx = dismissThresholdPx,
                dismissDragOffsetY = dismissDragOffsetY,
                onDismissDragStart = { isDismissDragging = true },
                onDismissDragDelta = handleDragDelta,
                onDismissDragEnd = handleDragEnd,
                onDismissDragCancel = handleDragCancel,
                onShowSavePlaylistDialog = { showSavePlaylistDialog = true },
                onOpenExternal = openExternalPlayer,
                manager = manager,
                onCollapse = onCollapse
            )
        }
    }

    if (showSavePlaylistDialog) {
        SavePlaylistDialog(
            suggestedName = editorial.headline.takeIf { it.isNotBlank() && it != "Untitled Track" }
                ?.let { "$it Mix" }
                ?: "My Mix (${queueItems.size})",
            trackCount = queueItems.size,
            accentColor = uiAccent,
            onDismiss = { showSavePlaylistDialog = false },
            onSave = { name ->
                playlistRepository.createPlaylist(name = name, initialItems = manager.currentQueueForPlaylist())
                showSavePlaylistDialog = false
            }
        )
    }
}

private fun MusicPlayerState.toImmersiveMeta(queueVisibleOverride: Boolean? = null): ImmersiveAudioMeta =
    ImmersiveAudioMeta(
        musicTrackId = currentTrack?.id,
        title = currentTrack?.cleanTitle ?: "Untitled Track",
        artist = currentTrack?.displayArtist,
        album = currentTrack?.album,
        rawPath = currentTrack?.filePath.orEmpty(),
        subsPath = currentTrack?.subsPath.orEmpty(),
        ytUri = currentTrack?.ytUri.orEmpty(),
        artworkUrl = artworkUrl,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        isShuffle = isShuffle,
        isLooping = isLooping,
        playbackSpeed = playbackSpeed,
        isQueueVisible = queueVisibleOverride ?: isQueueVisible,
        durationMs = durationMs,
        queueSize = queueSize,
        queueIndex = queueIndex,
        audioSpecLabel = audioSpecLabel,
        errorMessage = errorMessage
    )
