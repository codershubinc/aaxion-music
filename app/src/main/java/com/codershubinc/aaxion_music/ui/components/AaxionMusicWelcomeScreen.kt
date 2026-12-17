package com.codershubinc.aaxion_music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.designsystem.AaxionMusicWordmark
import com.codershubinc.aaxion_music.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_music.ui.designsystem.GlassButton
import com.codershubinc.aaxion_music.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_music.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_music.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_music.ui.theme.ModernSans
import com.codershubinc.aaxion_music.ui.theme.TextSecondary

@Composable
fun AaxionMusicWelcomeScreen(
    onGetStartedClick: () -> Unit
) {
    val accent = LocalAccentColor.current
    AmoledGlassBackground(accentColor = accent) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.aaxion_music_logo),
                contentDescription = "Aaxion Music",
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(CornerRadiusCard))
            )

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "WELCOME TO",
                color = TextSecondary,
                fontSize = 11.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                letterSpacing = 2.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            AaxionMusicWordmark(
                suffixColor = accent,
                primaryFontSize = 32.sp,
                suffixFontSize = 26.sp
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Stream lossless FLAC & curated libraries straight from your Aaxion host with synced lyrics and offline cache.",
                color = TextSecondary,
                fontSize = 13.5.sp,
                fontFamily = ModernSans,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 340.dp)
            )

            Spacer(modifier = Modifier.height(42.dp))

            GlassButton(
                text = "Connect to Server",
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                isPrimary = true,
                accentColor = accent,
                onClick = onGetStartedClick,
                modifier = Modifier.widthIn(min = 210.dp, max = 280.dp)
            )
        }
    }
}
