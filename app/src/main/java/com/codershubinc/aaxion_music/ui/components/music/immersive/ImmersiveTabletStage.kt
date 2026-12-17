package com.codershubinc.aaxion_music.ui.components.music.immersive

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.codershubinc.aaxion_music.utils.music.MusicPlayerHandler
import com.codershubinc.aaxion_music.utils.music.MusicQueueEntry
import com.codershubinc.aaxion_music.utils.music.MusicSubtitlesUiState
import com.codershubinc.aaxion_music.utils.music.ParsedEditorialTitle

@Composable
internal fun TabletImmersiveStage(
    stageMaxWidth: Dp,
    stageMaxHeight: Dp,
    meta: ImmersiveAudioMeta,
    editorial: ParsedEditorialTitle,
    palette: ArtworkPaletteColors,
    uiAccent: Color,
    onPaletteExtracted: (ArtworkPaletteColors) -> Unit,
    queueItems: List<MusicQueueEntry>,
    showLandscapeQueue: Boolean,
    showLyrics: Boolean,
    onToggleLandscapeQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    subsState: MusicSubtitlesUiState,
    onRetrySubtitles: () -> Unit,
    onForceRefreshSubtitles: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    queueSearchQuery: String,
    onQueueSearchQueryChange: (String) -> Unit,
    offlinePaths: Set<String>,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    dismissThresholdPx: Float,
    onDismissDragStart: () -> Unit,
    onDismissDragDelta: (Float) -> Unit,
    onDismissDragEnd: () -> Unit,
    onDismissDragCancel: () -> Unit,
    onShowSavePlaylistDialog: () -> Unit,
    onOpenExternal: () -> Unit,
    manager: MusicPlayerHandler,
    onCollapse: () -> Unit
) {
    val heroArtTarget = if (showLandscapeQueue) {
        minOf(stageMaxHeight * 0.44f, 240.dp).coerceAtLeast(175.dp)
    } else {
        minOf(stageMaxHeight * 0.50f, 280.dp).coerceAtLeast(195.dp)
    }
    val animatedArtSize by animateDpAsState(
        targetValue = heroArtTarget,
        animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow),
        label = "hero_art_size"
    )
    val heroGap by animateDpAsState(
        targetValue = if (showLandscapeQueue) 20.dp else 28.dp,
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "hero_gap"
    )

    Row(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .pointerInput(dismissThresholdPx) {
                    detectVerticalDragGestures(
                        onDragStart = { onDismissDragStart() },
                        onVerticalDrag = { change, dragAmount ->
                            onDismissDragDelta(dragAmount)
                            if (dragAmount > 0f) change.consume()
                        },
                        onDragEnd = { onDismissDragEnd() },
                        onDragCancel = { onDismissDragCancel() }
                    )
                },
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 4.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.24f))
            )
            TabletImmersiveTopBar(
                queueCount = queueItems.size,
                isQueueOpen = showLandscapeQueue,
                isLyricsOpen = showLyrics,
                subsState = subsState,
                canToggleOffline = meta.musicTrackId != null,
                isOfflineCached = isOfflineCached,
                downloadProgress = downloadProgress,
                onToggleOffline = { manager.toggleCurrentTrackOffline() },
                onToggleQueue = onToggleLandscapeQueue,
                onToggleLyrics = onToggleLyrics,
                onTryAutoCaptions = onTryAutoCaptions,
                onForceRefreshSubtitles = onForceRefreshSubtitles,
                onCollapse = onCollapse
            )

            meta.errorMessage?.let { error ->
                PlaybackErrorBanner(message = error)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .offset(y = (-24).dp)
                        .widthIn(max = 860.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(heroGap, Alignment.CenterHorizontally)
                ) {
                    OrbitalVinylArtwork(
                        artworkUrl = meta.artworkUrl,
                        contentDescription = editorial.headline,
                        artSize = animatedArtSize,
                        primaryAccent = palette.primary,
                        isPlaying = meta.isPlaying,
                        onPaletteExtracted = onPaletteExtracted
                    )

                    if (meta.audioSpecLabel.isNotBlank()) {
                        VerticalTechnicalSpecRail(
                            specLabel = meta.audioSpecLabel,
                            accentColor = palette.primary
                        )
                    }

                    EditorialTrackTypographyStack(
                        editorial = editorial,
                        primaryAccent = palette.primary,
                        isCentered = false,
                        modifier = Modifier
                            .widthIn(min = 200.dp, max = 380.dp)
                            .weight(1f, fill = false)
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = showLyrics,
                    enter = fadeIn(animationSpec = tween(240)),
                    exit = fadeOut(animationSpec = tween(180)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .widthIn(max = 640.dp)
                        .padding(bottom = 4.dp)
                ) {
                    ImmersiveInlineLyricsStrip(
                        subsState = subsState,
                        manager = manager,
                        isCentered = true,
                        onRetry = onRetrySubtitles,
                        onTryAutoCaptions = onTryAutoCaptions
                    )
                }
            }

            val stageContentWidth = if (showLandscapeQueue) stageMaxWidth - 340.dp else stageMaxWidth - 40.dp
            Column(
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                DragSafeWaveformScrubber(
                    seedKey = "${meta.rawPath}_${meta.title}",
                    durationMs = meta.durationMs,
                    manager = manager,
                    primaryAccent = uiAccent
                )

                if (stageContentWidth >= 680.dp) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        AudioOutputDeviceBadge(
                            primaryAccent = uiAccent,
                            modifier = Modifier.align(Alignment.CenterStart)
                        )
                        ImmersiveTransportCluster(
                            isPlaying = meta.isPlaying,
                            isShuffle = meta.isShuffle,
                            isLooping = meta.isLooping,
                            primaryAccent = uiAccent,
                            fabSize = 54.dp,
                            onToggleShuffle = { manager.toggleShuffle() },
                            onPrevious = { manager.playPrevious() },
                            onReplay10 = { manager.seekRelative(-10_000L) },
                            onTogglePlayPause = { manager.togglePlayPause() },
                            onForward10 = { manager.seekRelative(10_000L) },
                            onNext = { manager.playNext() },
                            onToggleRepeat = { manager.toggleLoop() },
                            modifier = Modifier.align(Alignment.Center)
                        )
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            DeviceVolumeControl(primaryAccent = uiAccent, modifier = Modifier.width(156.dp))
                            ImmersiveGearMenuButton(
                                playbackSpeed = meta.playbackSpeed,
                                hasQueueItems = queueItems.isNotEmpty(),
                                primaryAccent = uiAccent,
                                onSelectSpeed = { manager.setPlaybackSpeed(it) },
                                onSavePlaylist = onShowSavePlaylistDialog,
                                onOpenExternal = onOpenExternal,
                                onClosePlayer = { manager.close() }
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ImmersiveTransportCluster(
                            isPlaying = meta.isPlaying,
                            isShuffle = meta.isShuffle,
                            isLooping = meta.isLooping,
                            primaryAccent = uiAccent,
                            fabSize = 54.dp,
                            onToggleShuffle = { manager.toggleShuffle() },
                            onPrevious = { manager.playPrevious() },
                            onReplay10 = { manager.seekRelative(-10_000L) },
                            onTogglePlayPause = { manager.togglePlayPause() },
                            onForward10 = { manager.seekRelative(10_000L) },
                            onNext = { manager.playNext() },
                            onToggleRepeat = { manager.toggleLoop() },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                        ) {
                            AudioOutputDeviceBadge(primaryAccent = uiAccent)
                            DeviceVolumeControl(primaryAccent = uiAccent, modifier = Modifier.width(185.dp))
                            ImmersiveGearMenuButton(
                                playbackSpeed = meta.playbackSpeed,
                                hasQueueItems = queueItems.isNotEmpty(),
                                primaryAccent = uiAccent,
                                onSelectSpeed = { manager.setPlaybackSpeed(it) },
                                onSavePlaylist = onShowSavePlaylistDialog,
                                onOpenExternal = onOpenExternal,
                                onClosePlayer = { manager.close() }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showLandscapeQueue,
            enter = expandHorizontally(expandFrom = Alignment.Start, animationSpec = tween(320, easing = FastOutSlowInEasing)) +
                slideInHorizontally(initialOffsetX = { it / 2 }, animationSpec = tween(320, easing = FastOutSlowInEasing)) +
                fadeIn(animationSpec = tween(260)),
            exit = shrinkHorizontally(shrinkTowards = Alignment.Start, animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                slideOutHorizontally(targetOffsetX = { it / 2 }, animationSpec = tween(280, easing = FastOutSlowInEasing)) +
                fadeOut(animationSpec = tween(200))
        ) {
            PlayingQueuePanel(
                queueItems = queueItems,
                currentQueueIndex = meta.queueIndex,
                primaryAccent = uiAccent,
                searchQuery = queueSearchQuery,
                offlinePaths = offlinePaths,
                onSearchQueryChange = onQueueSearchQueryChange,
                onSelectIndex = { idx -> manager.playQueueAtIndex(idx) },
                onPlayNext = { idx -> manager.playQueueItemNext(idx) },
                onMoveItem = { fromIdx, toIdx -> manager.moveQueueItem(fromIdx, toIdx) },
                onRemoveItem = { idx -> manager.removeQueueItem(idx) },
                onToggleItemOffline = { idx -> manager.toggleQueueItemOffline(idx) },
                onSavePlaylist = onShowSavePlaylistDialog,
                modifier = Modifier
                    .wrapContentWidth(align = Alignment.Start, unbounded = true)
                    .padding(start = 16.dp)
                    .width(300.dp)
                    .fillMaxHeight()
            )
        }
    }
}
