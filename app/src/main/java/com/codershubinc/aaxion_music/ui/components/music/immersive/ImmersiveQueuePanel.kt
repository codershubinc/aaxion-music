package com.codershubinc.aaxion_music.ui.components.music.immersive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.ui.designsystem.GlassButton
import com.codershubinc.aaxion_music.ui.designsystem.GlassDialog
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.music.MusicQueueEntry

@Composable
internal fun PlayingQueuePanel(
    queueItems: List<MusicQueueEntry>,
    currentQueueIndex: Int,
    primaryAccent: Color,
    searchQuery: String,
    offlinePaths: Set<String> = emptySet(),
    onSearchQueryChange: (String) -> Unit,
    onSelectIndex: (Int) -> Unit,
    onPlayNext: ((Int) -> Unit)? = null,
    onMoveItem: ((Int, Int) -> Unit)? = null,
    onRemoveItem: ((Int) -> Unit)? = null,
    onToggleItemOffline: ((Int) -> Unit)? = null,
    onSavePlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val panelShape = RoundedCornerShape(CornerRadiusMedium)
    var isEditMode by rememberSaveable { mutableStateOf(false) }

    val filteredQueue = remember(queueItems, searchQuery) {
        val q = searchQuery.trim()
        if (q.isEmpty()) queueItems else queueItems.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.artist.contains(q, ignoreCase = true) ||
                it.codec.contains(q, ignoreCase = true)
        }
    }

    LaunchedEffect(currentQueueIndex, filteredQueue.size) {
        if (searchQuery.isBlank() && !isEditMode && currentQueueIndex in filteredQueue.indices) {
            listState.scrollToItem(currentQueueIndex)
        }
    }

    Column(
        modifier = modifier
            .clip(panelShape)
            .background(Surface1.copy(alpha = 0.94f))
            .border(1.dp, GlassBrushes.specularBorder(primaryAccent), panelShape)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "PLAYING QUEUE",
                    color = TextPrimary,
                    fontSize = 11.5.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Text(
                    text = "${queueItems.size}",
                    color = primaryAccent,
                    fontSize = 11.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold
                )
            }

            if (queueItems.isNotEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onSavePlaylist != null) {
                        val saveShape = RoundedCornerShape(CornerRadiusSmall)
                        Box(
                            modifier = Modifier
                                .clip(saveShape)
                                .background(Surface2)
                                .border(1.dp, GlassBrushes.specularBorder(), saveShape)
                                .clickable(onClick = onSavePlaylist)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.PlaylistAdd, "Save as playlist", tint = TextSecondary, modifier = Modifier.size(13.dp))
                                Text("Save", color = TextSecondary, fontSize = 10.sp, fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (onMoveItem != null || onRemoveItem != null) {
                        val editShape = RoundedCornerShape(CornerRadiusSmall)
                        Box(
                            modifier = Modifier
                                .clip(editShape)
                                .background(if (isEditMode) primaryAccent.copy(alpha = 0.16f) else Surface2)
                                .border(1.dp, GlassBrushes.specularBorder(if (isEditMode) primaryAccent else null), editShape)
                                .clickable { isEditMode = !isEditMode }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isEditMode) "Done" else "Edit",
                                color = if (isEditMode) primaryAccent else TextSecondary,
                                fontSize = 10.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        val searchShape = RoundedCornerShape(CornerRadiusPill)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(searchShape)
                .background(Surface2)
                .border(1.dp, GlassBrushes.specularBorder(), searchShape)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, null, tint = MusicTextMuted, modifier = Modifier.size(15.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (searchQuery.isEmpty()) {
                    Text("Filter queue...", color = MusicTextMuted, fontSize = 12.sp, fontFamily = ModernSans)
                }
                BasicTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    singleLine = true,
                    cursorBrush = SolidColor(primaryAccent),
                    textStyle = TextStyle(color = TextPrimary, fontSize = 12.sp, fontFamily = ModernSans),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (searchQuery.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Clear",
                    tint = TextSecondary,
                    modifier = Modifier.size(15.dp).clickable { onSearchQueryChange("") }
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (filteredQueue.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (queueItems.isEmpty()) "Queue is empty" else "No matching queued tracks",
                    color = MusicTextMuted,
                    fontSize = 12.sp,
                    fontFamily = ModernSans
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(bottom = 8.dp)
            ) {
                items(items = filteredQueue, key = { "${it.index}_${it.rawPath}" }) { item ->
                    PlayingQueueRow(
                        item = item,
                        isCurrent = item.index == currentQueueIndex,
                        currentQueueIndex = currentQueueIndex,
                        queueSize = queueItems.size,
                        isEditMode = isEditMode,
                        allowReorder = searchQuery.isBlank(),
                        isOfflineCached = item.rawPath in offlinePaths,
                        primaryAccent = primaryAccent,
                        onSelect = { onSelectIndex(item.index) },
                        onPlayNext = onPlayNext,
                        onMoveItem = onMoveItem,
                        onRemoveItem = onRemoveItem,
                        onToggleOffline = onToggleItemOffline
                    )
                }
            }
        }
    }
}

@Composable
internal fun SavePlaylistDialog(
    suggestedName: String,
    trackCount: Int,
    accentColor: Color,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var playlistName by rememberSaveable(suggestedName) { mutableStateOf(suggestedName) }

    GlassDialog(
        onDismissRequest = onDismiss,
        title = "Save Queue as Playlist",
        accentHighlight = accentColor,
        confirmButton = {
            GlassButton(
                text = "Save",
                isPrimary = true,
                enabled = playlistName.trim().isNotEmpty(),
                accentColor = accentColor,
                onClick = {
                    val trimmed = playlistName.trim()
                    if (trimmed.isNotEmpty()) onSave(trimmed)
                }
            )
        },
        dismissButton = {
            GlassButton(
                text = "Cancel",
                isPrimary = false,
                accentColor = accentColor,
                onClick = onDismiss
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Save $trackCount queued track${if (trackCount == 1) "" else "s"} for one-tap playback.",
                color = TextSecondary,
                fontFamily = ModernSans,
                fontSize = 12.5.sp
            )
            OutlinedTextField(
                value = playlistName,
                onValueChange = { playlistName = it },
                singleLine = true,
                shape = RoundedCornerShape(CornerRadiusPill),
                placeholder = { Text("Playlist name", color = MusicTextMuted, fontSize = 13.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    focusedContainerColor = Surface2,
                    unfocusedContainerColor = Surface2,
                    focusedBorderColor = accentColor,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.12f),
                    cursorColor = accentColor
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
