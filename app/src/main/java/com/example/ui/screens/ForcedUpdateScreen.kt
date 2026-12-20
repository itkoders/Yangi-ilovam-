package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.update.AppUpdateInfo
import com.example.domain.update.AppUpdateInstaller
import com.example.domain.update.UpdateProgress
import java.util.Calendar

/**
 * Majburiy yangilanish ekrani: rasm butun ekranni to'ldiradi, pastda shisha effektli kartada
 * matn, "nimalar yangi" kartochkalari va yuklash holati (foiz, xato, ruxsat) turadi.
 * Kun/tun vaqtiga qarab rang ohangi o'zgaradi.
 */
@Composable
fun ForcedUpdateScreen(info: AppUpdateInfo, progress: UpdateProgress, onUpdate: () -> Unit) {
    // Orqaga tugmasi bilan ekrandan chiqib bo'lmaydi
    BackHandler(enabled = true) { }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }

    val heroAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(900),
        label = "heroAlpha"
    )
    val cardAlpha by animateFloatAsState(
        targetValue = if (entered) 1f else 0f,
        animationSpec = tween(1000),
        label = "cardAlpha"
    )
    val cardSlide by animateDpAsState(
        targetValue = if (entered) 0.dp else 80.dp,
        animationSpec = tween(900),
        label = "cardSlide"
    )

    val transition = rememberInfiniteTransition(label = "forced_update")
    val zoom by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "zoom"
    )
    val glow by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.7f,
        animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
        label = "glow"
    )
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "pulse"
    )
    val twinkle by transition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400), RepeatMode.Reverse),
        label = "twinkle"
    )

    // Kun/tun ohangi: kechqurun binafsharang, kunduz ko'k
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val isNight = hour < 7 || hour >= 19
    val tint = if (isNight) Color(0x552B0B6E) else Color(0x553DA5FF)

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF060C2A))) {
        // 1) Rasm butun ekranni to'ldiradi. Telefon ekranda qolishi uchun markaz siljitilgan.
        Image(
            painter = painterResource(R.drawable.update_hero),
            contentDescription = "Yangilanish",
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0.43f, -0.2f),
            modifier = Modifier
                .fillMaxSize()
                .alpha(heroAlpha)
                .scale(zoom)
        )

        // 2) Kun/tun ohangi (yuqorida) va pastki qorong'ilashuv
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to tint,
                        0.4f to Color.Transparent,
                        0.72f to Color(0xCC050B22),
                        1f to Color(0xF2050B22)
                    )
                )
        )

        // 3) Yulduzchalar (ekran o'lchamiga moslashadi)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = maxWidth
            val h = maxHeight
            listOf(
                0.10f to 0.10f, 0.88f to 0.08f, 0.14f to 0.30f,
                0.90f to 0.34f, 0.46f to 0.06f, 0.06f to 0.52f, 0.80f to 0.22f
            ).forEachIndexed { i, (fx, fy) ->
                Box(
                    modifier = Modifier
                        .offset(x = w * fx, y = h * fy)
                        .size(if (i % 2 == 0) 6.dp else 4.dp)
                        .alpha(if (i % 2 == 0) twinkle else (1.2f - twinkle).coerceIn(0.2f, 1f))
                        .background(Color(0xFFBFE6FF), CircleShape)
                )
            }
        }

        // 4) Yuqorida: yangilanish belgisi (nur bilan)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 56.dp)
                .alpha(cardAlpha)
                .background(Color(0xFF1E6BFF).copy(alpha = glow), RoundedCornerShape(50))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                text = "YANGI VERSIYA",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // 5) Pastda: shisha effektli karta (matn, yangiliklar, tugma)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .offset(y = cardSlide)
                .alpha(cardAlpha)
                .background(Color(0xB30B1A4A), RoundedCornerShape(24.dp))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Yangilaniş majburiy",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Yangi versiya: ${info.latestVersionName}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF9ED3FF),
                textAlign = TextAlign.Center
            )
            Text(
                text = "Joriy versiya: v${info.currentVersionName}. Davom etish uchun yangilang.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )

            // "Nimalar yangi": har bir qator alohida kartochka
            val notes = info.releaseNotes.lines().map { it.trim().trimStart('-', '*', '•').trim() }.filter { it.isNotBlank() }
            if (notes.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                notes.take(4).forEach { line ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("✨", fontSize = 14.sp)
                        Spacer(Modifier.size(8.dp))
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Holatga qarab tugma va yuklash ko'rsatkichi
            val busy = progress is UpdateProgress.Downloading || progress is UpdateProgress.Installing
            val label = when (val p = progress) {
                UpdateProgress.Idle -> "Hozir yangilaş"
                is UpdateProgress.Downloading ->
                    if (p.totalBytes > 0) {
                        "Yuklanmoqda: ${AppUpdateInstaller.formatMb(p.doneBytes)} / ${AppUpdateInstaller.formatMb(p.totalBytes)}"
                    } else if (p.percent >= 0) {
                        "Yuklanmoqda... ${p.percent}%"
                    } else {
                        "Yuklanmoqda: ${AppUpdateInstaller.formatMb(p.doneBytes)}"
                    }
                UpdateProgress.NeedsPermission -> "Ruxsat berib, qayta bosing"
                UpdateProgress.Installing -> "O'rnatilmoqda..."
                is UpdateProgress.Failed -> "Qayta uriniş"
            }
            Button(
                onClick = onUpdate,
                enabled = !busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .scale(if (progress == UpdateProgress.Idle) pulse else 1f)
            ) {
                Text(text = label, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }

            when (val p = progress) {
                is UpdateProgress.Downloading -> {
                    Spacer(Modifier.height(10.dp))
                    if (p.percent >= 0) {
                        LinearProgressIndicator(
                            progress = { p.percent / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                UpdateProgress.Installing -> {
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is UpdateProgress.Failed -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = p.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFFB4B4),
                        textAlign = TextAlign.Center
                    )
                }
                UpdateProgress.NeedsPermission -> {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Ilovalarni o'rnatish ruxsatini yoqing. Qaytgach, yangilanish avtomatik davom etadi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF9ED3FF),
                        textAlign = TextAlign.Center
                    )
                }
                UpdateProgress.Idle -> Unit
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "Yangilaniş örnatilgunga qadar ilovadan foydalanib bölmaydi.",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center
            )
        }
    }
}
