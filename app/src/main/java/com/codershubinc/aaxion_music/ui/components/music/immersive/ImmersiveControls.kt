package com.codershubinc.aaxion_music.ui.components.music.immersive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Launch
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.codershubinc.aaxion_music.ui.designsystem.GlassContextMenu
import com.codershubinc.aaxion_music.ui.designsystem.GlassMenuDivider
import com.codershubinc.aaxion_music.ui.designsystem.GlassPillIconButton
import com.codershubinc.aaxion_music.ui.designsystem.formatTimeMs
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.AudioOutputKind
import com.codershubinc.aaxion_music.utils.audioOutputIcon
import com.codershubinc.aaxion_music.utils.music.MusicPlayerHandler
import com.codershubinc.aaxion_music.utils.music.buildSymmetricWaveformProfile
import com.codershubinc.aaxion_music.utils.openSystemAudioOutputSwitcher
import com.codershubinc.aaxion_music.utils.rememberActiveAudioOutputDevice
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun DragSafeWaveformScrubber(
    seedKey: String,
    durationMs: Long,
    manager: MusicPlayerHandler,
    primaryAccent: Color,
    modifier: Modifier = Modifier
) {
    val profile = remember(seedKey) { buildSymmetricWaveformProfile(seedKey, barCount = 54) }
    val playbackPositionMs by remember(manager) {
        manager.state.map { it.currentPositionMs }.distinctUntilChanged()
    }.collectAsState(initial = 0L)
    val playbackFraction = if (durationMs > 0L) {
        (playbackPositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val displayFraction = if (isDragging) dragFraction else playbackFraction
    val displayPosMs = if (isDragging) (dragFraction * durationMs).roundToLongSafe() else playbackPositionMs

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = formatTimeMs(displayPosMs),
                color = if (isDragging) primaryAccent else TextPrimary.copy(alpha = 0.88f),
                fontSize = 13.5.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Text(
                text = formatTimeMs(durationMs),
                color = MusicTextSecondary,
                fontSize = 13.5.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .pointerInput(durationMs) {
                    if (durationMs <= 0L) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val widthPx = size.width.toFloat().coerceAtLeast(1f)
                        isDragging = true
                        dragFraction = (down.position.x / widthPx).coerceIn(0f, 1f)
                        down.consume()

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                val targetMs = (dragFraction * durationMs).toLong()
                                manager.seekTo(targetMs)
                                isDragging = false
                                change.consume()
                                break
                            }
                            dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                            change.consume()
                        }
                    }
                }
        ) {
            val count = profile.size
            val slotW = size.width / count.coerceAtLeast(1)
            val strokeW = (slotW * 0.56f).coerceIn(2.dp.toPx(), 4.dp.toPx())
            val centerY = size.height / 2f
            val maxHalfH = (size.height / 2f) - 2.dp.toPx()

            profile.forEachIndexed { idx, amp ->
                val x = idx * slotW + slotW / 2f
                val frac = (idx + 0.5f) / count.toFloat()
                val halfH = (amp * maxHalfH).coerceAtLeast(2.dp.toPx())
                val active = frac <= displayFraction
                drawLine(
                    color = if (active) primaryAccent else Color.White.copy(alpha = 0.20f),
                    start = Offset(x, centerY - halfH),
                    end = Offset(x, centerY + halfH),
                    strokeWidth = strokeW,
                    cap = StrokeCap.Round
                )
            }
            val thumbX = (displayFraction * size.width).coerceIn(0f, size.width)
            drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = Offset(thumbX, centerY))
        }
    }
}

private fun Float.roundToLongSafe(): Long = if (isNaN()) 0L else toLong()

@Composable
internal fun ImmersiveTransportCluster(
    isPlaying: Boolean,
    isShuffle: Boolean,
    isLooping: Boolean,
    primaryAccent: Color,
    fabSize: Dp,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onReplay10: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onForward10: () -> Unit,
    onNext: () -> Unit,
    onToggleRepeat: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = Icons.Default.Shuffle,
                contentDescription = "Shuffle",
                tint = if (isShuffle) primaryAccent else MusicTextMuted,
                modifier = Modifier.size(19.dp)
            )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.SkipPrevious, "Previous", tint = TextPrimary, modifier = Modifier.size(24.dp))
        }
        IconButton(onClick = onReplay10, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Replay10, "Rewind 10s", tint = TextSecondary, modifier = Modifier.size(21.dp))
        }

        val fabShape = RoundedCornerShape(CornerRadiusPill)
        Box(
            modifier = Modifier
                .size(fabSize)
                .shadow(
                    elevation = 14.dp,
                    shape = fabShape,
                    ambientColor = primaryAccent.copy(alpha = 0.45f),
                    spotColor = primaryAccent.copy(alpha = 0.55f)
                )
                .clip(fabShape)
                .background(Brush.verticalGradient(listOf(primaryAccent, primaryAccent.copy(alpha = 0.85f))))
                .border(1.dp, GlassBrushes.specularBorder(Color.White.copy(alpha = 0.35f)), fabShape)
                .clickable(onClick = onTogglePlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }

        IconButton(onClick = onForward10, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Default.Forward10, "Forward 10s", tint = TextSecondary, modifier = Modifier.size(21.dp))
        }
        IconButton(onClick = onNext, modifier = Modifier.size(38.dp)) {
            Icon(Icons.Default.SkipNext, "Next", tint = TextPrimary, modifier = Modifier.size(24.dp))
        }
        IconButton(onClick = onToggleRepeat, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isLooping) Icons.Default.RepeatOne else Icons.Default.Repeat,
                contentDescription = "Repeat",
                tint = if (isLooping) primaryAccent else MusicTextMuted,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
internal fun DeviceVolumeControl(
    primaryAccent: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val audioManager = remember(context) { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }
    val maxVolume = remember(audioManager) { (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1) }

    fun readVolumeFraction(): Float {
        val mgr = audioManager ?: return 0.75f
        val muted = runCatching { mgr.isStreamMute(AudioManager.STREAM_MUSIC) }.getOrDefault(false)
        if (muted) return 0f
        return (mgr.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f)
    }

    var volumeFraction by remember(audioManager) { mutableFloatStateOf(readVolumeFraction()) }
    var preMuteFraction by remember { mutableFloatStateOf(readVolumeFraction().takeIf { it > 0.05f } ?: 0.75f) }
    var isDragging by remember { mutableStateOf(false) }

    val syncFromDevice = {
        if (!isDragging) {
            val latest = readVolumeFraction()
            volumeFraction = latest
            if (latest > 0.05f) preMuteFraction = latest
        }
    }

    DisposableEffect(context, audioManager, lifecycleOwner) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                syncFromDevice()
            }
        }
        val filter = IntentFilter().apply {
            addAction("android.media.VOLUME_CHANGED_ACTION")
            addAction("android.media.STREAM_MUTE_CHANGED_ACTION")
        }
        runCatching { ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED) }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) = syncFromDevice()
        }
        runCatching { context.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer) }
        val lcObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) syncFromDevice()
        }
        lifecycleOwner.lifecycle.addObserver(lcObserver)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { context.contentResolver.unregisterContentObserver(observer) }
            lifecycleOwner.lifecycle.removeObserver(lcObserver)
        }
    }

    val isMuted = volumeFraction <= 0.01f
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        IconButton(
            onClick = {
                val target = if (isMuted) preMuteFraction.coerceAtLeast(0.25f) else {
                    preMuteFraction = volumeFraction.coerceAtLeast(0.25f)
                    0f
                }
                volumeFraction = target
                audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, (target * maxVolume).roundToInt().coerceIn(0, maxVolume), 0)
            },
            modifier = Modifier.size(30.dp)
        ) {
            Icon(
                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (isMuted) "Unmute" else "Mute",
                tint = if (isMuted) MusicTextMuted else primaryAccent,
                modifier = Modifier.size(18.dp)
            )
        }

        Slider(
            value = volumeFraction,
            onValueChange = { frac ->
                isDragging = true
                volumeFraction = frac
                if (frac > 0.05f) preMuteFraction = frac
                val targetVol = (frac * maxVolume).roundToInt().coerceIn(0, maxVolume)
                if (targetVol != (audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: -1)) {
                    audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                }
            },
            onValueChangeFinished = {
                isDragging = false
                volumeFraction = readVolumeFraction()
            },
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = primaryAccent,
                activeTrackColor = primaryAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.14f)
            ),
            modifier = Modifier.weight(1f).height(26.dp)
        )
    }
}

@Composable
fun AudioOutputDeviceBadge(
    primaryAccent: Color = LocalAccentColor.current,
    compact: Boolean = false,
    autoRequestBtPermission: Boolean = !compact,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appAccent = LocalAccentColor.current
    val outputDevice = rememberActiveAudioOutputDevice(autoRequestBtPermission = autoRequestBtPermission)
    val pillShape = RoundedCornerShape(if (compact) CornerRadiusSmall else CornerRadiusPill)
    val accentTint = if (outputDevice.isExternal) appAccent else TextSecondary
    val bgColor = if (outputDevice.isExternal) appAccent.copy(alpha = 0.14f) else Surface2
    val batteryPct = if (outputDevice.kind == AudioOutputKind.BLUETOOTH) outputDevice.batteryPercent else null

    Row(
        modifier = modifier
            .clip(pillShape)
            .background(bgColor)
            .border(1.dp, GlassBrushes.specularBorder(if (outputDevice.isExternal) appAccent else null), pillShape)
            .clickable { openSystemAudioOutputSwitcher(context) }
            .padding(
                horizontal = if (compact) 6.dp else 10.dp,
                vertical = if (compact) 3.dp else 6.dp
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp)
    ) {
        Icon(
            imageVector = audioOutputIcon(outputDevice),
            contentDescription = outputDevice.name,
            tint = accentTint,
            modifier = Modifier.size(if (compact) 13.dp else 16.dp)
        )

        if (batteryPct != null) {
            val batteryColor = when {
                batteryPct <= 15 -> AaxionDanger
                batteryPct <= 30 -> AccentAmber
                else -> AccentEmerald
            }
            CompactBatteryGlyph(percent = batteryPct, fillColor = batteryColor, compact = compact)
            Text(
                text = "$batteryPct%",
                color = batteryColor,
                fontSize = if (compact) 10.sp else 11.5.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun CompactBatteryGlyph(percent: Int, fillColor: Color, compact: Boolean) {
    val bodyW = if (compact) 13.dp else 16.dp
    val bodyH = if (compact) 8.dp else 9.5.dp
    val frac = (percent / 100f).coerceIn(0f, 1f)

    Canvas(modifier = Modifier.width(bodyW + 2.dp).height(bodyH)) {
        val nubW = 2.dp.toPx()
        val rectW = size.width - nubW - 0.5.dp.toPx()
        val stroke = 1.dp.toPx()
        val corner = 2.dp.toPx()

        drawRoundRect(
            color = Color.White.copy(alpha = 0.50f),
            topLeft = Offset.Zero,
            size = Size(rectW, size.height),
            cornerRadius = CornerRadius(corner, corner),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke)
        )
        val nubH = size.height * 0.46f
        drawRoundRect(
            color = Color.White.copy(alpha = 0.50f),
            topLeft = Offset(rectW + 0.5.dp.toPx(), (size.height - nubH) / 2f),
            size = Size(nubW, nubH),
            cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
        )
        val inset = stroke + 0.8.dp.toPx()
        val innerMaxW = (rectW - inset * 2f).coerceAtLeast(1f)
        val innerH = (size.height - inset * 2f).coerceAtLeast(1f)
        if (frac > 0f) {
            drawRoundRect(
                color = fillColor,
                topLeft = Offset(inset, inset),
                size = Size((innerMaxW * frac).coerceAtLeast(1.5.dp.toPx()), innerH),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx())
            )
        }
    }
}

@Composable
internal fun ImmersiveGearMenuButton(
    playbackSpeed: Float,
    hasQueueItems: Boolean,
    primaryAccent: Color,
    onSelectSpeed: (Float) -> Unit,
    onSavePlaylist: () -> Unit,
    onOpenExternal: () -> Unit,
    onClosePlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val appAccent = LocalAccentColor.current
    var expanded by remember { mutableStateOf(false) }
    val hasCustomSpeed = abs(playbackSpeed - 1.0f) > 0.01f

    Box(modifier = modifier) {
        GlassPillIconButton(
            onClick = { expanded = true },
            icon = Icons.Default.Settings,
            contentDescription = "Player options",
            size = 34.dp,
            iconSize = 17.dp,
            tint = if (hasCustomSpeed) appAccent else TextSecondary,
            accentHighlight = if (hasCustomSpeed) appAccent else null
        )

        GlassContextMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            accentHighlight = appAccent
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "PLAYBACK SPEED",
                    color = MusicTextMuted,
                    fontSize = 10.sp,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.7.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { speed ->
                        val isSelected = abs(playbackSpeed - speed) < 0.01f
                        val label = if (speed == 1.0f) "1x" else "${speed}x"
                        val pillShape = RoundedCornerShape(CornerRadiusSmall)
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(if (isSelected) appAccent.copy(alpha = 0.20f) else Surface1)
                                .border(1.dp, GlassBrushes.specularBorder(if (isSelected) appAccent else null), pillShape)
                                .clickable {
                                    onSelectSpeed(speed)
                                    expanded = false
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (isSelected) appAccent else TextSecondary,
                                fontSize = 11.sp,
                                fontFamily = JetBrainsMono,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            GlassMenuDivider(modifier = Modifier.padding(vertical = 4.dp))

            if (hasQueueItems) {
                DropdownMenuItem(
                    text = { Text("Save Queue as Playlist", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans) },
                    leadingIcon = {
                        Icon(Icons.AutoMirrored.Filled.PlaylistAdd, null, tint = appAccent, modifier = Modifier.size(18.dp))
                    },
                    onClick = {
                        expanded = false
                        onSavePlaylist()
                    }
                )
            }

            DropdownMenuItem(
                text = { Text("Switch Audio Output", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans) },
                leadingIcon = {
                    Icon(Icons.Default.Headphones, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                },
                onClick = {
                    expanded = false
                    openSystemAudioOutputSwitcher(context)
                }
            )

            DropdownMenuItem(
                text = { Text("Open in Another App", color = TextPrimary, fontSize = 13.sp, fontFamily = ModernSans) },
                leadingIcon = {
                    Icon(Icons.AutoMirrored.Filled.Launch, null, tint = TextSecondary, modifier = Modifier.size(18.dp))
                },
                onClick = {
                    expanded = false
                    onOpenExternal()
                }
            )

            GlassMenuDivider(modifier = Modifier.padding(vertical = 4.dp))

            DropdownMenuItem(
                text = {
                    Text(
                        text = "Stop & Close Player",
                        color = AaxionDanger,
                        fontSize = 13.sp,
                        fontFamily = ModernSans,
                        fontWeight = FontWeight.Medium
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Close, null, tint = AaxionDanger, modifier = Modifier.size(18.dp))
                },
                onClick = {
                    expanded = false
                    onClosePlayer()
                }
            )
        }
    }
}
