package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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

/**
 * Majburiy yangilanish ekrani: yangi versiya bor bo'lsa, ilovaning qolgan qismi ochilmaydi.
 * Animatsiyalar: kirish (fade + slide), rasmning suzib yurishi, nur (glow), yulduzchalar va tugma pulsi.
 */
@Composable
fun ForcedUpdateScreen(info: AppUpdateInfo, onUpdate: () -> Unit) {
    // Orqaga tugmasi bilan ekrandan chiqib bo'lmaydi
    BackHandler(enabled = true) { }

    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    var started by remember { mutableStateOf(false) }
    val heroAlpha by animateFloatAsState(targetValue = if (entered) 1f else 0f, animationSpec = tween(700), label = "heroAlpha")
    val heroSlide by animateDpAsState(targetValue = if (entered) 0.dp else 60.dp, animationSpec = tween(700), label = "heroSlide")
    val heroScale by animateFloatAsState(targetValue = if (entered) 1f else 0.9f, animationSpec = tween(700), label = "heroScale")
    val textAlpha by animateFloatAsState(targetValue = if (entered) 1f else 0f, animationSpec = tween(900), label = "textAlpha")

    val transition = rememberInfiniteTransition(label = "forced_update")
    val float by transition.animateFloat(
        initialValue = 0f,
        targetValue = -16f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "float"
    )
    val glow by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.75f,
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF060C2A), Color(0xFF0B1A4A), Color(0xFF050B22))
                )
            )
    ) {
        // Yulduzchalar (miltillaydi)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = maxWidth
            val h = maxHeight
            listOf(
                0.12f to 0.14f, 0.86f to 0.10f, 0.92f to 0.52f,
                0.08f to 0.60f, 0.50f to 0.06f, 0.30f to 0.86f, 0.78f to 0.80f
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

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Rasm + nur
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(300.dp)
                        .alpha(glow)
                        .background(
                            Brush.radialGradient(listOf(Color(0xFF3DA5FF), Color.Transparent)),
                            CircleShape
                        )
                )
                Image(
                    painter = painterResource(R.drawable.update_hero),
                    contentDescription = "Yangilanish",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .alpha(heroAlpha)
                        .offset(y = float.dp + heroSlide)
                        .scale(heroScale)
                )
            }

            Spacer(Modifier.height(18.dp))

            Column(
                modifier = Modifier.alpha(textAlpha),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                run {
                    Text(
                        text = "Yangilanish majburiy",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White.copy(alpha = twinkle.coerceAtLeast(0.85f)),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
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
                        color = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    if (info.releaseNotes.isNotBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(16.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = info.releaseNotes,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.9f)
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            started = true
                            onUpdate()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .scale(if (started) 1f else pulse)
                    ) {
                        Text(
                            text = if (started) "Yuklanmoqda..." else "Hozir yangilash",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp
                        )
                    }
                    if (started) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Yangilanish o'rnatilgunga qadar ilovadan foydalanib bo'lmaydi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.55f),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
