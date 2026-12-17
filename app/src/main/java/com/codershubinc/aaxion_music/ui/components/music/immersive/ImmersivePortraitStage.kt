package com.codershubinc.aaxion_music.ui.components.music.immersive

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.ui.theme.CornerRadiusSmall
import com.codershubinc.aaxion_music.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_music.ui.theme.MusicCardBorder
import com.codershubinc.aaxion_music.ui.theme.MusicSearchFill
import com.codershubinc.aaxion_music.ui.theme.MusicTextSecondary
import com.codershubinc.aaxion_music.utils.music.MusicPlayerHandler
import com.codershubinc.aaxion_music.utils.music.MusicQueueEntry
import com.codershubinc.aaxion_music.utils.music.MusicSubtitlesUiState
import com.codershubinc.aaxion_music.utils.music.ParsedEditorialTitle

@Composable
internal fun PortraitImmersiveStage(
    stageMaxWidth: Dp,
    stageMaxHeight: Dp,
    meta: ImmersiveAudioMeta,
    editorial: ParsedEditorialTitle,
    palette: ArtworkPaletteColors,
    uiAccent: Color,
    onPaletteExtracted: (ArtworkPaletteColors) -> Unit,
    queueItems: List<MusicQueueEntry>,
    showPortraitLyrics: Boolean,
    onTogglePortraitLyrics: () -> Unit,
    subsState: MusicSubtitlesUiState,
    onRetrySubtitles: () -> Unit,
    onForceRefreshSubtitles: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    showPortraitQueueSheet: Boolean,
    onSetPortraitQueueSheet: (Boolean) -> Unit,
    queueSearchQuery: String,
    onQueueSearchQueryChange: (String) -> Unit,
    offlinePaths: Set<String>,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    portraitScrollState: ScrollState,
    portraitPullDownConnection: NestedScrollConnection,
    dismissThresholdPx: Float,
    dismissDragOffsetY: Float,
    onDismissDragStart: () -> Unit,
    onDismissDragDelta: (Float) -> Unit,
    onDismissDragEnd: () -> Unit,
    onDismissDragCancel: () -> Unit,
    onShowSavePlaylistDialog: () -> Unit,
    onOpenExternal: () -> Unit,
    manager: MusicPlayerHandler,
    onCollapse: () -> Unit
) {
    val artSize = (stageMaxWidth * 0.58f).coerceIn(200.dp, 244.dp)

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(portraitPullDownConnection)
                .verticalScroll(portraitScrollState)
                .pointerInput(dismissThresholdPx) {
                    detectVerticalDragGestures(
                        onDragStart = { onDismissDragStart() },
                        onVerticalDrag = { change, dragAmount ->
                            if ((dragAmount > 0f && portraitScrollState.value == 0) || dismissDragOffsetY > 0f) {
                                onDismissDragDelta(dragAmount)
                                change.consume()
                            }
                        },
                        onDragEnd = { onDismissDragEnd() },
                        onDragCancel = { onDismissDragCancel() }
                    )
                }
                .padding(horizontal = 18.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color.White.copy(alpha = 0.24f))
            )
            PortraitImmersiveTopBar(
                queueCount = queueItems.size,
                isLyricsOpen = showPortraitLyrics,
                subsState = subsState,
                canToggleOffline = meta.musicTrackId != null,
                isOfflineCached = isOfflineCached,
                downloadProgress = downloadProgress,
                onToggleOffline = { manager.toggleCurrentTrackOffline() },
                onToggleLyrics = onTogglePortraitLyrics,
                onTryAutoCaptions = onTryAutoCaptions,
                onForceRefreshSubtitles = onForceRefreshSubtitles,
                onOpenQueue = { onSetPortraitQueueSheet(true) },
                onCollapse = onCollapse
            )

            meta.errorMessage?.let { error ->
                Spacer(modifier = Modifier.height(6.dp))
                PlaybackErrorBanner(message = error)
            }

            Spacer(modifier = Modifier.height(10.dp))

            OrbitalVinylArtwork(
                artworkUrl = meta.artworkUrl,
                contentDescription = editorial.headline,
                artSize = artSize,
                primaryAccent = palette.primary,
                isPlaying = meta.isPlaying,
                onPaletteExtracted = onPaletteExtracted
            )

            if (meta.audioSpecLabel.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(CornerRadiusSmall))
                        .background(MusicSearchFill)
                        .border(1.dp, MusicCardBorder, RoundedCornerShape(CornerRadiusSmall))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = meta.audioSpecLabel,
                        color = MusicTextSecondary,
                        fontSize = 10.sp,
                        fontFamily = JetBrainsMono,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        letterSpacing = 0.6.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            EditorialTrackTypographyStack(
                editorial = editorial,
                primaryAccent = palette.primary,
                isCentered = true,
                modifier = Modifier.fillMaxWidth()
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = showPortraitLyrics,
                    enter = fadeIn(animationSpec = tween(240)),
                    exit = fadeOut(animationSpec = tween(180))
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

            Spacer(modifier = Modifier.height(12.dp))

            DragSafeWaveformScrubber(
                seedKey = "${meta.rawPath}_${meta.title}",
                durationMs = meta.durationMs,
                manager = manager,
                primaryAccent = uiAccent
            )

            Spacer(modifier = Modifier.height(14.dp))

            ImmersiveTransportCluster(
                isPlaying = meta.isPlaying,
                isShuffle = meta.isShuffle,
                isLooping = meta.isLooping,
                primaryAccent = uiAccent,
                fabSize = 58.dp,
                onToggleShuffle = { manager.toggleShuffle() },
                onPrevious = { manager.playPrevious() },
                onReplay10 = { manager.seekRelative(-10_000L) },
                onTogglePlayPause = { manager.togglePlayPause() },
                onForward10 = { manager.seekRelative(10_000L) },
                onNext = { manager.playNext() },
                onToggleRepeat = { manager.toggleLoop() },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                AudioOutputDeviceBadge(primaryAccent = uiAccent)
                DeviceVolumeControl(
                    primaryAccent = uiAccent,
                    modifier = Modifier
                        .widthIn(max = 190.dp)
                        .weight(1f, fill = false)
                )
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

            Spacer(modifier = Modifier.height(6.dp))
        }

        if (showPortraitQueueSheet) {
            BackHandler { onSetPortraitQueueSheet(false) }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.68f))
                    .clickable { onSetPortraitQueueSheet(false) }
            )
        }

        AnimatedVisibility(
            visible = showPortraitQueueSheet,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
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
                    .fillMaxWidth()
                    .height((stageMaxHeight * 0.62f).coerceIn(300.dp, 480.dp))
            )
        }
    }
}
