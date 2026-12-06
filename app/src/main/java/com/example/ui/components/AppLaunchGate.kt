package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrandGradientEnd
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PrimaryBlue
import kotlinx.coroutines.delay

/**
 * Ilova ochilganda yuklash ekrani (mockup uslubida). Bir marta ko'rsatiladi,
 * keyin asosiy kontent chiqadi.
 */
@Composable
fun AppLaunchGate(content: @Composable () -> Unit) {
    var ready by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(2200L)
        ready = true
    }
    if (ready) content() else LaunchContent()
}

@Composable
private fun LaunchContent() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(BrandNavy, PrimaryBlue, BrandGradientEnd.copy(alpha = 0.55f))
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.ill_owl_scene),
                contentDescription = "Ta'lim Nazorati",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(260.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "TA'LIM NAZORATI",
                style = MaterialTheme.typography.headlineMedium,
                color = PremiumGold,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Bilim — kelajak kalitidir!",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.92f)
            )
            Spacer(Modifier.height(28.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth(0.6f)
                    .height(6.dp),
                color = PremiumGold,
                trackColor = Color.White.copy(alpha = 0.22f)
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Iltimos, kuting...",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}
