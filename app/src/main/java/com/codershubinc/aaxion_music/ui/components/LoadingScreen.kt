package com.codershubinc.aaxion_music.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.codershubinc.aaxion_music.R
import com.codershubinc.aaxion_music.ui.designsystem.AaxionMusicWordmark
import com.codershubinc.aaxion_music.ui.designsystem.AmoledGlassBackground
import com.codershubinc.aaxion_music.ui.theme.CornerRadiusCard
import com.codershubinc.aaxion_music.ui.theme.JetBrainsMono
import com.codershubinc.aaxion_music.ui.theme.LocalAccentColor
import com.codershubinc.aaxion_music.ui.theme.TextSecondary

@Composable
fun LoadingScreen() {
    val accent = LocalAccentColor.current
    AmoledGlassBackground(accentColor = accent) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.aaxion_music_logo),
                contentDescription = "Aaxion Music",
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(CornerRadiusCard))
            )

            Spacer(modifier = Modifier.height(18.dp))

            AaxionMusicWordmark(
                suffixColor = accent,
                primaryFontSize = 22.sp,
                suffixFontSize = 18.sp
            )

            Spacer(modifier = Modifier.height(22.dp))

            CircularProgressIndicator(
                color = accent,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Discovering Aaxion music server...",
                color = TextSecondary,
                fontSize = 12.sp,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
