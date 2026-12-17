package com.codershubinc.aaxion_music.ui.designsystem

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_music.ui.theme.ModernSans
import com.codershubinc.aaxion_music.ui.theme.TextPrimary

@Composable
fun AaxionMusicWordmark(
    modifier: Modifier = Modifier,
    suffixColor: Color = LocalAccentColor.current,
    primaryFontSize: TextUnit = 15.sp,
    suffixFontSize: TextUnit = 14.sp
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = "AAXION",
            color = TextPrimary,
            fontSize = primaryFontSize,
            fontFamily = ModernSans,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.1.sp,
            maxLines = 1
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = "music",
            color = suffixColor,
            fontSize = suffixFontSize,
            fontFamily = FontFamily.Serif,
            fontStyle = FontStyle.Italic,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.4.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
