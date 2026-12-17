package com.codershubinc.aaxion_music.ui.components.music.immersive

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.BitmapImage
import coil3.compose.AsyncImage
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.theme.*
import com.codershubinc.aaxion_music.utils.music.MusicArtworkCache
import com.codershubinc.aaxion_music.utils.music.MusicOfflineCacheManager
import com.codershubinc.aaxion_music.utils.music.ParsedEditorialTitle

@Composable
internal fun OrbitalVinylArtwork(
    artworkUrl: String?,
    contentDescription: String,
    artSize: Dp,
    primaryAccent: Color,
    isPlaying: Boolean,
    onPaletteExtracted: (ArtworkPaletteColors) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val requestPx = remember(density, artSize) { with(density) { artSize.roundToPx().coerceIn(256, 512) } }
    var imageFailed by remember(artworkUrl) { mutableStateOf(false) }

    val vinylSize = artSize * 0.86f
    val coverShape = RoundedCornerShape(CornerRadiusMedium)

    Box(
        modifier = modifier
            .width(artSize + (vinylSize * 0.30f))
            .height(artSize + 14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Canvas(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .size(vinylSize)
        ) {
            val radius = size.minDimension / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = primaryAccent.copy(alpha = if (isPlaying) 0.32f else 0.14f),
                radius = radius + 6.dp.toPx(),
                center = center,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF1A1D24), Color(0xFF0A0B0E), Color(0xFF030305)),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
            val grooves = listOf(0.84f, 0.72f, 0.60f, 0.48f)
            grooves.forEach { factor ->
                drawCircle(
                    color = Color.White.copy(alpha = 0.06f),
                    radius = radius * factor,
                    center = center,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = -55f,
                sweepAngle = 70f,
                useCenter = false,
                style = Stroke(width = 2.dp.toPx())
            )
            drawCircle(color = primaryAccent.copy(alpha = 0.82f), radius = radius * 0.24f, center = center)
            drawCircle(color = AaxionBg, radius = radius * 0.07f, center = center)
        }

        Box(
            modifier = Modifier
                .size(artSize)
                .shadow(
                    elevation = 20.dp,
                    shape = coverShape,
                    ambientColor = primaryAccent.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.85f)
                )
                .clip(coverShape)
                .background(MusicSpotlightDark)
                .border(1.dp, primaryAccent.copy(alpha = 0.42f), coverShape),
            contentAlignment = Alignment.Center
        ) {
            if (!artworkUrl.isNullOrBlank() && !imageFailed) {
                val request = remember(artworkUrl, requestPx) {
                    MusicArtworkCache.buildImageRequest(
                        context = context,
                        artworkUrl = artworkUrl,
                        sizePx = requestPx,
                        allowHardware = false
                    )
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    onSuccess = { state ->
                        MusicOfflineCacheManager.getInstance(context).persistUsedArtworkAsync(artworkUrl)
                        val bmp = (state.result.image as? BitmapImage)?.bitmap
                        if (bmp != null) {
                            onPaletteExtracted(
                                ArtworkColorExtractor.extractPalette(bitmap = bmp, cacheKey = artworkUrl)
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.aaxion_music_logo),
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
internal fun VerticalTechnicalSpecRail(
    specLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                layout(placeable.height, placeable.width) {
                    placeable.place(
                        x = -(placeable.width - placeable.height) / 2,
                        y = (placeable.width - placeable.height) / 2
                    )
                }
            }
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, accentColor.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = specLabel,
            color = accentColor.copy(alpha = 0.90f),
            fontSize = 9.5.sp,
            fontFamily = JetBrainsMono,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum"),
            letterSpacing = 0.9.sp,
            maxLines = 1
        )
    }
}

@Composable
internal fun EditorialTrackTypographyStack(
    editorial: ParsedEditorialTitle,
    primaryAccent: Color,
    isCentered: Boolean,
    modifier: Modifier = Modifier
) {
    val alignment = if (isCentered) Alignment.CenterHorizontally else Alignment.Start
    val textAlign = if (isCentered) TextAlign.Center else TextAlign.Start

    Column(
        modifier = modifier,
        horizontalAlignment = alignment,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = editorial.headline,
            color = TextPrimary,
            fontSize = if (isCentered) 22.sp else 26.sp,
            lineHeight = if (isCentered) 27.sp else 32.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Black,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )
        Text(
            text = editorial.subtitle,
            color = primaryAccent,
            fontSize = if (isCentered) 13.5.sp else 14.5.sp,
            fontFamily = ModernSans,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )
        Text(
            text = editorial.secondaryLine,
            color = MusicTextMuted,
            fontSize = 12.sp,
            fontFamily = JetBrainsMono,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = textAlign
        )
    }
}
