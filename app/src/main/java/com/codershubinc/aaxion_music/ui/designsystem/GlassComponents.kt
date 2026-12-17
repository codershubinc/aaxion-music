package com.codershubinc.aaxion_music.ui.designsystem

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.PopupProperties
import com.codershubinc.aaxion_music.ui.theme.*
import java.util.Locale

@Composable
fun AmoledGlassBackground(
    modifier: Modifier = Modifier,
    accentColor: Color = LocalAccentColor.current,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AaxionBg)
            .drawBehind {
                val glowRadius = size.maxDimension * 0.70f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.04f),
                            accentColor.copy(alpha = 0.01f),
                            Color.Transparent
                        ),
                        center = Offset.Zero,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = Offset.Zero
                )
            }
    ) {
        content()
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CornerRadiusCard,
    accentHighlight: Color? = null,
    isHighlighted: Boolean = false,
    backgroundColor: Color? = null,
    borderColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    interactionSource: MutableInteractionSource = remember { MutableInteractionSource() },
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val isClickable = onClick != null || onLongClick != null
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && isClickable) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glass_card_press_scale"
    )

    val surfaceShape = RoundedCornerShape(cornerRadius)
    val effectiveAccent = accentHighlight
        ?: if (borderColor != null && borderColor != AaxionBorder && borderColor != Color.Transparent) borderColor else null

    val borderBrush = if (borderColor != null && borderColor != AaxionBorder && effectiveAccent == null) {
        SolidColor(borderColor)
    } else {
        GlassBrushes.specularBorder(effectiveAccent)
    }

    val isCustomTint = backgroundColor != null &&
        backgroundColor != AaxionBg &&
        backgroundColor != Surface1 &&
        backgroundColor != Color.Transparent

    val glassBackground = GlassBrushes.glassSurface(
        accent = effectiveAccent ?: Color.Transparent,
        isHighlighted = isHighlighted || isCustomTint
    )

    val baseModifier = modifier
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clip(surfaceShape)
        .background(glassBackground)

    val customBgModifier = if (isCustomTint) baseModifier.background(backgroundColor!!) else baseModifier
    val borderedModifier = customBgModifier.border(width = 1.dp, brush = borderBrush, shape = surfaceShape)

    val clickableModifier = if (isClickable) {
        borderedModifier.combinedClickable(
            interactionSource = interactionSource,
            indication = ripple(color = effectiveAccent ?: Color.White),
            onClick = { onClick?.invoke() },
            onLongClick = { onLongClick?.invoke() }
        )
    } else {
        borderedModifier
    }

    Column(
        modifier = clickableModifier.padding(contentPadding),
        content = content
    )
}

@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    isPrimary: Boolean = true,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    cornerRadius: Dp = CornerRadiusPill,
    accentColor: Color = LocalAccentColor.current
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed && enabled && !isLoading) 0.96f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "glass_btn_press_scale"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val backgroundBrush = if (isPrimary) {
        if (enabled) {
            Brush.verticalGradient(colors = listOf(accentColor, accentColor.copy(alpha = 0.85f)))
        } else {
            Brush.verticalGradient(colors = listOf(accentColor.copy(alpha = 0.35f), accentColor.copy(alpha = 0.25f)))
        }
    } else {
        if (enabled) {
            Brush.verticalGradient(colors = listOf(Surface2, Surface1))
        } else {
            Brush.verticalGradient(colors = listOf(Surface1.copy(alpha = 0.5f), Color(0xFF08080C).copy(alpha = 0.5f)))
        }
    }

    val borderBrush = if (isPrimary) {
        GlassBrushes.specularBorder(Color.White.copy(alpha = if (enabled) 0.35f else 0.15f))
    } else {
        GlassBrushes.specularBorder(if (enabled) accentColor.copy(alpha = 0.35f) else null)
    }

    val contentColor = if (isPrimary) {
        if (enabled) Color.White else Color.White.copy(alpha = 0.5f)
    } else {
        if (enabled) TextPrimary else TextTertiary
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(backgroundBrush)
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(color = if (isPrimary) Color.White else accentColor),
                enabled = enabled && !isLoading,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = contentColor,
                strokeWidth = 2.dp
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = text,
                    color = contentColor,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }
}

@Composable
fun GlassPillIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
    iconSize: Dp = 18.dp,
    tint: Color = TextSecondary,
    accentHighlight: Color? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "pill_icon_btn_scale"
    )

    val shape = RoundedCornerShape(CornerRadiusPill)
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(Surface2)
            .border(width = 1.dp, brush = GlassBrushes.specularBorder(accentHighlight), shape = shape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = tint),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun GlassDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    confirmButton: (@Composable () -> Unit)? = null,
    dismissButton: (@Composable () -> Unit)? = null,
    accentHighlight: Color? = null,
    properties: DialogProperties = DialogProperties(),
    content: @Composable ColumnScope.() -> Unit
) {
    Dialog(onDismissRequest = onDismissRequest, properties = properties) {
        SyncDialogWindow()
        val shape = RoundedCornerShape(CornerRadiusCard)
        Column(
            modifier = modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clip(shape)
                .background(Surface1)
                .border(width = 1.dp, brush = GlassBrushes.specularBorder(accentHighlight), shape = shape)
                .padding(20.dp)
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(14.dp))
            }
            content()
            if (confirmButton != null || dismissButton != null) {
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissButton != null) {
                        dismissButton()
                        if (confirmButton != null) Spacer(modifier = Modifier.width(12.dp))
                    }
                    confirmButton?.invoke()
                }
            }
        }
    }
}

@Composable
fun InsetGroupedGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = CornerRadiusCard,
    accentHighlight: Color? = null,
    backgroundColor: Color = Surface1,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(backgroundColor)
            .border(width = 1.dp, brush = GlassBrushes.specularBorder(accentHighlight), shape = shape),
        content = content
    )
}

@Composable
fun InsetGlassDivider(modifier: Modifier = Modifier, startIndent: Dp = 54.dp) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = startIndent)
            .height(1.dp)
            .background(GlassHairline)
    )
}

@Composable
fun GlassContextMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    accentHighlight: Color? = null,
    offset: DpOffset = DpOffset(0.dp, 4.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(CornerRadiusPill)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        offset = offset,
        modifier = modifier
            .clip(shape)
            .background(Surface2)
            .border(width = 1.dp, brush = GlassBrushes.specularBorder(accentHighlight), shape = shape),
        properties = PopupProperties(focusable = true),
        content = content
    )
}

@Composable
fun GlassMenuDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 0.5.dp,
        color = GlassHairline
    )
}

fun formatTimeMs(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    val gb = mb * 1024.0
    return when {
        bytes < kb -> "$bytes B"
        bytes < mb -> String.format(Locale.US, "%.1f KB", bytes / kb)
        bytes < gb -> String.format(Locale.US, "%.1f MB", bytes / mb)
        else -> String.format(Locale.US, "%.2f GB", bytes / gb)
    }
}
