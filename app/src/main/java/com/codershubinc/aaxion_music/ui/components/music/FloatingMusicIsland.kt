package com.codershubinc.aaxion_music.ui.components.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.components.music.immersive.AudioOutputDeviceBadge
import com.codershubinc.aaxion_music.ui.components.music.immersive.ImmersiveAudioScreen
import com.codershubinc.aaxion_music.ui.designsystem.SyncDialogWindow
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.AaxionServiceInfo
import com.codershubinc.aaxion_music.utils.music.LocalMusicController
import com.codershubinc.aaxion_music.utils.music.MusicArtworkCache
import com.codershubinc.aaxion_music.utils.music.MusicOfflineCacheManager
import com.codershubinc.aaxion_music.utils.music.MusicPlayerHandler
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private data class MiniIslandMeta(
    val isVisible: Boolean = false,
    val isExpanded: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val title: String = "Media",
    val artist: String = "",
    val codec: String = "",
    val artworkUrl: String? = null,
    val isQueueVisible: Boolean = true
)

@Composable
fun FloatingMusicIsland(
    serverInfo: AaxionServiceInfo? = null,
    token: String? = null,
    onExpand: () -> Unit = {}
) {
    val context = LocalContext.current
    val musicHandler = LocalMusicController.current
    val accentColor = LocalAccentColor.current

    val meta by remember(musicHandler) {
        musicHandler.state.map { s ->
            MiniIslandMeta(
                isVisible = s.isVisible,
                isExpanded = s.isExpanded,
                isPlaying = s.isPlaying,
                isBuffering = s.isBuffering,
                title = s.currentTrack?.cleanTitle ?: "Music",
                artist = s.currentTrack?.displayArtist.orEmpty(),
                codec = s.currentTrack?.codecLabel.orEmpty(),
                artworkUrl = s.artworkUrl,
                isQueueVisible = s.isQueueVisible
            )
        }.distinctUntilChanged()
    }.collectAsState(initial = MiniIslandMeta())

    val progressFlow = remember(musicHandler) {
        musicHandler.state.map { it.progressFraction }.distinctUntilChanged()
    }

    AnimatedVisibility(
        visible = meta.isVisible && !meta.isExpanded,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            SlimMiniPlayerPill(
                meta = meta,
                accentColor = accentColor,
                progressFlow = progressFlow,
                onPrevious = { musicHandler.playPrevious() },
                onTogglePlay = { musicHandler.togglePlayPause() },
                onNext = { musicHandler.playNext() },
                onExpand = {
                    musicHandler.setExpanded(true)
                    onExpand()
                }
            )
        }
    }

    if (meta.isVisible && meta.isExpanded) {
        val currentQueueVisible = musicHandler.state.value.isQueueVisible
        Dialog(
            onDismissRequest = { musicHandler.setExpanded(false) },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false
            )
        ) {
            SyncDialogWindow(clearDimBehind = true)
            ImmersiveAudioScreen(
                manager = musicHandler,
                initialQueueVisible = currentQueueVisible,
                onCollapse = { musicHandler.setExpanded(false) }
            )
        }
    }
}

@Composable
private fun SlimMiniPlayerPill(
    meta: MiniIslandMeta,
    accentColor: Color,
    progressFlow: kotlinx.coroutines.flow.Flow<Float>,
    onPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onExpand: () -> Unit
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val artPx = remember(density) { with(density) { 44.dp.roundToPx().coerceIn(64, 192) } }
    val pillShape = RoundedCornerShape(CornerRadiusMedium)
    var artFailed by remember(meta.artworkUrl) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .widthIn(min = 260.dp, max = 560.dp)
            .fillMaxWidth()
            .height(66.dp)
            .shadow(18.dp, pillShape, ambientColor = Color.Black.copy(alpha = 0.90f), spotColor = Color.Black.copy(alpha = 0.95f))
            .clip(pillShape)
            .background(MiniPlayerBg.copy(alpha = 0.95f))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.18f), MiniPlayerBorder)), pillShape)
            .clickable(onClick = onExpand)
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .blur(22.dp)
                .background(Brush.horizontalGradient(listOf(accentColor.copy(alpha = 0.24f), MiniPlayerBg.copy(alpha = 0.88f), MiniPlayerBg.copy(alpha = 0.94f))))
        )

        val progress by progressFlow.collectAsState(initial = 0f)
        Box(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .height(2.dp)
                .background(accentColor)
        )

        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val artShape = RoundedCornerShape(CornerRadiusChip)
            Box(
                modifier = Modifier.size(44.dp).clip(artShape).background(Surface2).border(1.dp, MiniPlayerBorder, artShape),
                contentAlignment = Alignment.Center
            ) {
                if (!meta.artworkUrl.isNullOrBlank() && !artFailed) {
                    val req = remember(meta.artworkUrl, artPx) {
                        MusicArtworkCache.buildImageRequest(context, meta.artworkUrl, sizePx = artPx)
                    }
                    AsyncImage(
                        model = req,
                        contentDescription = meta.title,
                        contentScale = ContentScale.Crop,
                        onSuccess = { MusicOfflineCacheManager.getInstance(context).persistUsedArtworkAsync(meta.artworkUrl) },
                        onError = { artFailed = true },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = R.drawable.aaxion_music_logo),
                        contentDescription = meta.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
                Text(
                    text = meta.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AudioOutputDeviceBadge(primaryAccent = accentColor, compact = true, autoRequestBtPermission = false)
                    val sub = buildString {
                        if (meta.artist.isNotBlank()) append(meta.artist)
                        if (meta.codec.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(meta.codec)
                        }
                    }
                    if (sub.isNotEmpty()) {
                        Text(sub, color = MusicTextMuted, fontSize = 10.5.sp, fontFamily = ModernSans, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            IconButton(onClick = onPrevious, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.SkipPrevious, "Previous", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(accentColor)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center
            ) {
                if (meta.isBuffering) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                } else {
                    Icon(
                        imageVector = if (meta.isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (meta.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            IconButton(onClick = onNext, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Default.SkipNext, "Next", tint = TextPrimary, modifier = Modifier.size(20.dp))
            }

            IconButton(onClick = onExpand, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.KeyboardArrowUp, "Expand Player", tint = MusicTextSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
