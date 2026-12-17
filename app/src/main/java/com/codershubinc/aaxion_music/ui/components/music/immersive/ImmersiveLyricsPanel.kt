package com.codershubinc.aaxion_music.ui.components.music.immersive

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.ui.theme.ModernSans
import com.codershubinc.aaxion_music.utils.music.LyricsWindow
import com.codershubinc.aaxion_music.utils.music.MusicPlayerHandler
import com.codershubinc.aaxion_music.utils.music.MusicSubtitleParser
import com.codershubinc.aaxion_music.utils.music.MusicSubtitlesUiState
import com.codershubinc.aaxion_music.utils.music.SubtitleCue
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

@Composable
internal fun ImmersiveInlineLyricsStrip(
    subsState: MusicSubtitlesUiState,
    manager: MusicPlayerHandler,
    isCentered: Boolean,
    onRetry: () -> Unit,
    onTryAutoCaptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalAlign = if (isCentered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Start

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(86.dp),
        contentAlignment = if (isCentered) Alignment.Center else Alignment.CenterStart
    ) {
        when (subsState) {
            is MusicSubtitlesUiState.Idle,
            is MusicSubtitlesUiState.Loading -> {
                val tryingAuto = (subsState as? MusicSubtitlesUiState.Loading)?.tryingAutoCaptions == true
                Text(
                    text = if (tryingAuto) "Loading auto-captions..." else "Loading lyrics...",
                    color = Color.White.copy(alpha = 0.36f),
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            is MusicSubtitlesUiState.NotFound -> {
                val label = if (subsState.canTryAutoCaptions) {
                    "No lyrics • Tap to try auto-captions"
                } else {
                    subsState.message
                }
                Text(
                    text = label,
                    color = Color.White.copy(alpha = if (subsState.canTryAutoCaptions) 0.48f else 0.32f),
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = textAlign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (subsState.canTryAutoCaptions) {
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onTryAutoCaptions
                                )
                            } else Modifier
                        )
                )
            }

            is MusicSubtitlesUiState.Error -> {
                Text(
                    text = "${subsState.message} • Tap to retry",
                    color = Color.White.copy(alpha = 0.44f),
                    fontSize = 13.sp,
                    fontFamily = ModernSans,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = textAlign,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onRetry
                        )
                )
            }

            is MusicSubtitlesUiState.Ready -> {
                AppleMusicThreeLineLyricsText(
                    cues = subsState.cues,
                    manager = manager,
                    horizontalAlign = horizontalAlign,
                    textAlign = textAlign
                )
            }
        }
    }
}

@Composable
private fun AppleMusicThreeLineLyricsText(
    cues: List<SubtitleCue>,
    manager: MusicPlayerHandler,
    horizontalAlign: Alignment.Horizontal,
    textAlign: TextAlign
) {
    val windowState by remember(manager, cues) {
        manager.state
            .map { s -> MusicSubtitleParser.computeLyricsWindow(cues, s.currentPositionMs) }
            .distinctUntilChanged()
    }.collectAsState(initial = LyricsWindow())

    AnimatedContent(
        targetState = windowState,
        transitionSpec = {
            (slideInVertically(
                initialOffsetY = { height -> (height / 5).coerceAtLeast(10) },
                animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(durationMillis = 220))) togetherWith
                (slideOutVertically(
                    targetOffsetY = { height -> -(height / 5).coerceAtLeast(10) },
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                ) + fadeOut(animationSpec = tween(durationMillis = 160))) using
                SizeTransform(clip = false)
        },
        label = "apple_music_lyrics_line_step",
        modifier = Modifier.fillMaxWidth()
    ) { w ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = horizontalAlign,
            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)
        ) {
            val prevText = w.previousCue?.text?.replace('\n', ' ').orEmpty()
            Text(
                text = prevText.ifEmpty { " " },
                color = if (prevText.isNotEmpty()) Color.White.copy(alpha = 0.34f) else Color.Transparent,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (w.previousCue != null) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manager.seekTo(w.previousCue.startMs) }
                        } else Modifier
                    )
            )

            val activeText = when {
                w.currentCue != null -> w.currentCue.text.replace('\n', ' ')
                w.isInstrumentalBreak -> "• • •"
                else -> " "
            }
            Text(
                text = activeText,
                color = if (w.currentCue != null) Color.White else Color.White.copy(alpha = 0.42f),
                fontSize = 16.5.sp,
                lineHeight = 22.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (w.currentCue != null) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manager.seekTo(w.currentCue.startMs) }
                        } else Modifier
                    )
            )

            val nextText = w.nextCue?.text?.replace('\n', ' ').orEmpty()
            Text(
                text = nextText.ifEmpty { " " },
                color = if (nextText.isNotEmpty()) Color.White.copy(alpha = 0.38f) else Color.Transparent,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                fontFamily = ModernSans,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = textAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (w.nextCue != null) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { manager.seekTo(w.nextCue.startMs) }
                        } else Modifier
                    )
            )
        }
    }
}
