package com.codershubinc.aaxion_music.ui.components.music

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.components.music.immersive.BoundedSquareThumb
import com.codershubinc.aaxion_music.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_music.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.music.MusicArtworkCache
import com.codershubinc.aaxion_music.utils.music.MusicOfflineCacheManager
import com.codershubinc.aaxion_music.utils.music.MusicTrack
import com.codershubinc.aaxion_music.utils.music.MusicUrlBuilder

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicTrackCard(
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    serverUri: String,
    token: String,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onToggleOffline: () -> Unit,
    onClick: () -> Unit,
    onPlayPauseToggle: () -> Unit,
    onPlayNextInQueue: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentColor = LocalAccentColor.current
    val onAccentColor = if (accentColor.luminance() > 0.45f) Color.Black else Color.White
    val artworkUrl = remember(track.imagePath, serverUri, token) {
        if (track.imagePath.isNotBlank()) MusicUrlBuilder.buildMusicArtworkUrl(serverUri, track.imagePath, token) else null
    }
    val cardShape = RoundedCornerShape(CornerRadiusCardCompact)
    val borderColor by animateColorAsState(
        targetValue = if (isCurrentTrack) accentColor else MusicCardBorder,
        animationSpec = tween(durationMillis = 200),
        label = "music_card_border"
    )
    val haptics = LocalHapticFeedback.current
    var showMenu by remember(track.id) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (isCurrentTrack) {
                        Modifier.shadow(
                            elevation = 14.dp,
                            shape = cardShape,
                            ambientColor = accentColor.copy(alpha = 0.45f),
                            spotColor = accentColor.copy(alpha = 0.55f)
                        )
                    } else Modifier
                )
                .clip(cardShape)
                .background(MusicCardContainerBg)
                .border(width = if (isCurrentTrack) 1.5.dp else 1.dp, color = borderColor, shape = cardShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showMenu = true
                    }
                )
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.08f)
            ) {
                BoundedTrackArtwork(artworkUrl = artworkUrl, contentDescription = track.cleanTitle)

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Transparent,
                                0.48f to Color.Transparent,
                                0.82f to MusicCardContainerBg.copy(alpha = 0.72f),
                                1.0f to MusicCardContainerBg
                            )
                        )
                )

                androidx.compose.animation.AnimatedVisibility(
                    visible = isCurrentTrack,
                    enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.85f, animationSpec = tween(180)),
                    exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.85f, animationSpec = tween(140)),
                    modifier = Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 10.dp)
                ) {
                    FlankingEqualizerBars(isPlaying = isPlaying, accentColor = accentColor)
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(if (isOfflineCached) accentColor.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.52f))
                        .border(1.dp, if (isOfflineCached) accentColor.copy(alpha = 0.72f) else MiniPlayerBorder, CircleShape)
                        .clickable(onClick = onToggleOffline),
                    contentAlignment = Alignment.Center
                ) {
                    if (downloadProgress != null) {
                        CircularProgressIndicator(
                            progress = { downloadProgress.coerceIn(0f, 1f) },
                            color = accentColor,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (isOfflineCached) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                            contentDescription = if (isOfflineCached) "Saved offline" else "Save offline",
                            tint = if (isOfflineCached) accentColor else Color.White.copy(alpha = 0.86f),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isCurrentTrack) accentColor else Color.Black.copy(alpha = 0.65f))
                        .border(1.dp, if (isCurrentTrack) accentColor else MiniPlayerBorder, CircleShape)
                        .clickable(onClick = if (isCurrentTrack) onPlayPauseToggle else onClick),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isCurrentTrack && isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (isCurrentTrack && isPlaying) "Pause" else "Play",
                        tint = if (isCurrentTrack) onAccentColor else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MusicCardContainerBg)
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Text(
                    text = track.cleanTitle,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = track.displayArtist,
                    color = MusicTextMuted,
                    fontSize = 11.5.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (isCurrentTrack) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(CornerRadiusSmall))
                                .background(accentColor.copy(alpha = 0.22f))
                                .border(1.dp, accentColor.copy(alpha = 0.50f), RoundedCornerShape(CornerRadiusSmall))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = "NOW PLAYING",
                                color = accentColor,
                                fontSize = 9.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            )
                        }
                    } else {
                        CodecBadge(codecLabel = track.codecLabel)
                    }
                    Text(
                        text = track.formattedDuration,
                        color = MusicTextMuted,
                        fontSize = 10.5.sp,
                        fontFamily = JetBrainsMono,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        maxLines = 1
                    )
                }
            }
        }

        TrackActionMenu(
            expanded = showMenu,
            onDismiss = { showMenu = false },
            isOfflineCached = isOfflineCached,
            primaryAccent = accentColor,
            onPlayNow = onClick,
            onPlayNext = onPlayNextInQueue,
            onAddToQueue = onAddToQueue,
            onToggleOffline = onToggleOffline,
            onAddToPlaylist = onAddToPlaylist
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicTrackListRow(
    track: MusicTrack,
    isCurrentTrack: Boolean,
    isPlaying: Boolean,
    serverUri: String,
    token: String,
    isOfflineCached: Boolean,
    downloadProgress: Float?,
    onToggleOffline: () -> Unit,
    onClick: () -> Unit,
    onPlayPauseToggle: () -> Unit,
    onPlayNextInQueue: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = LocalAccentColor.current
    val artworkUrl = remember(track.imagePath, serverUri, token) {
        if (track.imagePath.isNotBlank()) MusicUrlBuilder.buildMusicArtworkUrl(serverUri, track.imagePath, token) else null
    }
    val shape = RoundedCornerShape(CornerRadiusPill)
    val haptics = LocalHapticFeedback.current
    var showMenu by remember(track.id) { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(if (isCurrentTrack) accent.copy(alpha = 0.14f) else Surface1)
                .border(1.dp, GlassBrushes.specularBorder(if (isCurrentTrack) accent else null), shape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showMenu = true
                    }
                )
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BoundedSquareThumb(artworkUrl = artworkUrl, size = 46.dp, cornerRadius = CornerRadiusSmall)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.cleanTitle,
                    color = if (isCurrentTrack) accent else TextPrimary,
                    fontSize = 13.5.sp,
                    fontFamily = ModernSans,
                    fontWeight = if (isCurrentTrack) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = track.displayArtist,
                        color = TextSecondary,
                        fontSize = 11.5.sp,
                        fontFamily = ModernSans,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    CodecBadge(codecLabel = track.codecLabel)
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            if (isCurrentTrack && isPlaying) {
                Icon(Icons.Default.GraphicEq, "Playing", tint = accent, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = track.formattedDuration,
                color = MusicTextMuted,
                fontSize = 11.sp,
                fontFamily = JetBrainsMono,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Spacer(modifier = Modifier.width(4.dp))
            if (downloadProgress != null) {
                CircularProgressIndicator(
                    progress = { downloadProgress.coerceIn(0f, 1f) },
                    color = accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Track options",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp).clickable { showMenu = true }
                )
            }
        }

        TrackActionMenu(
            expanded = showMenu,
            onDismiss = { showMenu = false },
            isOfflineCached = isOfflineCached,
            primaryAccent = accent,
            onPlayNow = onClick,
            onPlayNext = onPlayNextInQueue,
            onAddToQueue = onAddToQueue,
            onToggleOffline = onToggleOffline,
            onAddToPlaylist = onAddToPlaylist
        )
    }
}

@Composable
private fun TrackActionMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isOfflineCached: Boolean,
    primaryAccent: Color,
    onPlayNow: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onToggleOffline: () -> Unit,
    onAddToPlaylist: () -> Unit
) {
    GlassContextMenu(expanded = expanded, onDismissRequest = onDismiss, accentHighlight = primaryAccent) {
        DropdownMenuItem(
            text = { Text("Play Now", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans, fontWeight = FontWeight.Medium) },
            leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = primaryAccent, modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onPlayNow() }
        )
        DropdownMenuItem(
            text = { Text("Play Next in Queue", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, null, tint = primaryAccent, modifier = Modifier.size(18.dp)) },
            onClick = { onDismiss(); onPlayNext() }
        )
        DropdownMenuItem(
            text = { Text("Add to Queue", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, null, tint = TextSecondary, modifier = Modifier.size(17.dp)) },
            onClick = { onDismiss(); onAddToQueue() }
        )
        GlassMenuDivider(modifier = Modifier.padding(vertical = 2.dp))
        DropdownMenuItem(
            text = {
                Text(
                    text = if (isOfflineCached) "Remove Offline Copy" else "Save Offline",
                    color = if (isOfflineCached) primaryAccent else TextPrimary,
                    fontSize = 13.sp,
                    fontFamily = ModernSans
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = if (isOfflineCached) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = null,
                    tint = if (isOfflineCached) primaryAccent else TextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            },
            onClick = { onDismiss(); onToggleOffline() }
        )
        DropdownMenuItem(
            text = { Text("Add to Playlist", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans) },
            leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, tint = TextSecondary, modifier = Modifier.size(17.dp)) },
            onClick = { onDismiss(); onAddToPlaylist() }
        )
    }
}

@Composable
private fun CodecBadge(codecLabel: String) {
    val isFlac = codecLabel == "FLAC" || codecLabel == "WAV" || codecLabel == "ALAC"
    val bgTint = if (isFlac) AccentAmber.copy(alpha = 0.16f) else GlassTonalFill
    val textTint = if (isFlac) AccentAmber else MusicTextSecondary
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bgTint)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = codecLabel,
            color = textTint,
            fontSize = 9.5.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

@Composable
private fun FlankingEqualizerBars(isPlaying: Boolean, accentColor: Color) {
    val heights = if (isPlaying) listOf(8.dp, 14.dp, 10.dp, 16.dp) else listOf(6.dp, 9.dp, 7.dp, 8.dp)
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(2.5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.65f))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        heights.forEach { barH ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .height(barH)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
        }
    }
}

@Composable
internal fun BoundedTrackArtwork(
    artworkUrl: String?,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val maxPx = remember(density) { with(density) { 200.dp.roundToPx().coerceIn(128, 256) } }
    var imageFailed by remember(artworkUrl) { mutableStateOf(false) }

    if (!artworkUrl.isNullOrBlank() && !imageFailed) {
        val request = remember(artworkUrl, maxPx) {
            MusicArtworkCache.buildImageRequest(context, artworkUrl, sizePx = maxPx)
        }
        AsyncImage(
            model = request,
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            onSuccess = { MusicOfflineCacheManager.getInstance(context).persistUsedArtworkAsync(artworkUrl) },
            onError = { imageFailed = true },
            modifier = modifier.fillMaxSize()
        )
    } else {
        Image(
            painter = painterResource(id = R.drawable.aaxion_music_logo),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
    }
}
