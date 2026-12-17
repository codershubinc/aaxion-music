package com.codershubinc.aaxion_music.ui.components.music.immersive

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_music.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_music.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.music.MusicArtworkCache
import com.codershubinc.aaxion_music.utils.music.MusicOfflineCacheManager
import com.codershubinc.aaxion_music.utils.music.MusicQueueEntry

@Composable
internal fun BoundedSquareThumb(
    artworkUrl: String?,
    size: Dp,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val pxSize = remember(density, size) { with(density) { size.roundToPx().coerceIn(64, 256) } }
    var failed by remember(artworkUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Surface2)
            .border(1.dp, MiniPlayerBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        if (!artworkUrl.isNullOrBlank() && !failed) {
            val request = remember(artworkUrl, pxSize) {
                MusicArtworkCache.buildImageRequest(context, artworkUrl, sizePx = pxSize)
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                onSuccess = { MusicOfflineCacheManager.getInstance(context).persistUsedArtworkAsync(artworkUrl) },
                onError = { failed = true },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.aaxion_music_logo),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PlayingQueueRow(
    item: MusicQueueEntry,
    isCurrent: Boolean,
    currentQueueIndex: Int,
    queueSize: Int,
    isEditMode: Boolean,
    allowReorder: Boolean,
    isOfflineCached: Boolean,
    primaryAccent: Color,
    onSelect: () -> Unit,
    onPlayNext: ((Int) -> Unit)? = null,
    onMoveItem: ((Int, Int) -> Unit)? = null,
    onRemoveItem: ((Int) -> Unit)? = null,
    onToggleOffline: ((Int) -> Unit)? = null
) {
    val haptics = LocalHapticFeedback.current
    var showOptionsMenu by remember(item.index, item.rawPath) { mutableStateOf(false) }
    val itemShape = RoundedCornerShape(CornerRadiusChip)

    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(itemShape)
                .background(if (isCurrent) primaryAccent.copy(alpha = 0.14f) else Color.Transparent)
                .combinedClickable(
                    onClick = onSelect,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showOptionsMenu = true
                    }
                )
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isCurrent) primaryAccent else Color.Transparent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            BoundedSquareThumb(artworkUrl = item.artworkUrl, size = 38.dp, cornerRadius = CornerRadiusSmall)
            Spacer(modifier = Modifier.width(9.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    color = if (isCurrent) primaryAccent else TextPrimary,
                    fontSize = 12.5.sp,
                    fontFamily = ModernSans,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.artist,
                    color = MusicTextMuted,
                    fontSize = 11.sp,
                    fontFamily = ModernSans,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isOfflineCached) {
                Icon(
                    imageVector = Icons.Rounded.DownloadDone,
                    contentDescription = "Saved offline",
                    tint = primaryAccent.copy(alpha = 0.85f),
                    modifier = Modifier.padding(end = 4.dp).size(14.dp)
                )
            }

            if (isEditMode) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (allowReorder && onMoveItem != null) {
                        val canUp = item.index > 0
                        val canDown = item.index < queueSize - 1
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Move up",
                            tint = if (canUp) TextPrimary else MusicTextMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp).clickable(enabled = canUp) { onMoveItem(item.index, item.index - 1) }
                        )
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "Move down",
                            tint = if (canDown) TextPrimary else MusicTextMuted.copy(alpha = 0.35f),
                            modifier = Modifier.size(18.dp).clickable(enabled = canDown) { onMoveItem(item.index, item.index + 1) }
                        )
                    }
                    if (onRemoveItem != null) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove from queue",
                            tint = AaxionDanger.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp).clickable { onRemoveItem(item.index) }
                        )
                    }
                }
            } else if (isCurrent) {
                Icon(Icons.Default.GraphicEq, "Active track", tint = primaryAccent, modifier = Modifier.size(16.dp))
            } else if (item.durationMs > 0L) {
                Text(
                    text = formatTimeMs(item.durationMs),
                    color = TextTertiary,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
        }

        QueueItemOptionsMenu(
            expanded = showOptionsMenu,
            onDismiss = { showOptionsMenu = false },
            item = item,
            isCurrent = isCurrent,
            currentQueueIndex = currentQueueIndex,
            queueSize = queueSize,
            isOfflineCached = isOfflineCached,
            primaryAccent = primaryAccent,
            onPlayNow = onSelect,
            onPlayNext = onPlayNext,
            onMoveToEnd = if (onMoveItem != null) { idx -> onMoveItem(idx, queueSize - 1) } else null,
            onToggleOffline = onToggleOffline,
            onRemoveItem = onRemoveItem
        )
    }
}

@Composable
private fun QueueItemOptionsMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    item: MusicQueueEntry,
    isCurrent: Boolean,
    currentQueueIndex: Int,
    queueSize: Int,
    isOfflineCached: Boolean,
    primaryAccent: Color,
    onPlayNow: () -> Unit,
    onPlayNext: ((Int) -> Unit)?,
    onMoveToEnd: ((Int) -> Unit)?,
    onToggleOffline: ((Int) -> Unit)?,
    onRemoveItem: ((Int) -> Unit)?
) {
    val isAlreadyNext = currentQueueIndex >= 0 && item.index == currentQueueIndex + 1

    GlassContextMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        accentHighlight = primaryAccent
    ) {
        if (!isCurrent) {
            DropdownMenuItem(
                text = { Text("Play Now", color = TextPrimary, fontFamily = ModernSans, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Rounded.PlayArrow, null, tint = primaryAccent, modifier = Modifier.size(18.dp)) },
                onClick = {
                    onDismiss()
                    onPlayNow()
                }
            )
            if (onPlayNext != null) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = if (isAlreadyNext) "Already Up Next" else "Play Next in Queue",
                            color = if (isAlreadyNext) MusicTextMuted else TextPrimary,
                            fontFamily = ModernSans,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.PlaylistPlay,
                            contentDescription = null,
                            tint = if (isAlreadyNext) MusicTextMuted else primaryAccent,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    enabled = !isAlreadyNext,
                    onClick = {
                        onDismiss()
                        onPlayNext(item.index)
                    }
                )
            }
        }

        if (onMoveToEnd != null && !isCurrent && item.index < queueSize - 1) {
            DropdownMenuItem(
                text = { Text("Move to End", color = TextPrimary, fontFamily = ModernSans, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Default.ArrowDownward, null, tint = TextSecondary, modifier = Modifier.size(17.dp)) },
                onClick = {
                    onDismiss()
                    onMoveToEnd(item.index)
                }
            )
        }

        if (onToggleOffline != null) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isOfflineCached) "Remove Offline Copy" else "Save Offline",
                        color = if (isOfflineCached) primaryAccent else TextPrimary,
                        fontFamily = ModernSans,
                        fontSize = 13.sp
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
                onClick = {
                    onDismiss()
                    onToggleOffline(item.index)
                }
            )
        }

        if (onRemoveItem != null) {
            GlassMenuDivider(modifier = Modifier.padding(vertical = 2.dp))
            DropdownMenuItem(
                text = { Text("Remove from Queue", color = AaxionDanger, fontFamily = ModernSans, fontSize = 13.sp, fontWeight = FontWeight.Medium) },
                leadingIcon = { Icon(Icons.Default.Close, null, tint = AaxionDanger, modifier = Modifier.size(17.dp)) },
                onClick = {
                    onDismiss()
                    onRemoveItem(item.index)
                }
            )
        }
    }
}
