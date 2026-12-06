package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.BrandGradientEnd
import com.example.ui.theme.BrandNavy
import com.example.ui.theme.PremiumGold
import com.example.ui.theme.PrimaryBlue
import kotlin.math.PI
import kotlin.math.sin
import kotlinx.coroutines.delay
import kotlin.random.Random

private const val LAUNCH_DURATION_MS = 2200L

/**
 * Ilova ochilganda yuklash ekrani. Qor yog'adi, bezaklar tebranadi, sehrli
 * uchqunlar chiqadi, owl suzib turadi va yuklanish paneli yaltiraydi.
 */
@Composable
fun AppLaunchGate(content: @Composable () -> Unit) {
    var ready by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(LAUNCH_DURATION_MS)
        ready = true
    }
    if (ready) content() else LaunchContent()
}

private data class Snowflake(
    val x: Float,
    val y0: Float,
    val radiusDp: Float,
    val speed: Int,
    val phase: Float
)

private data class Bokeh(val x: Float, val y: Float, val radiusDp: Float, val alpha: Float)

@Composable
private fun LaunchContent() {
    val snow = remember {
        val rnd = Random(7)
        List(70) {
            Snowflake(
                x = rnd.nextFloat(),
                y0 = rnd.nextFloat(),
                radiusDp = 1.2f + rnd.nextFloat() * 2.2f,
                speed = if (rnd.nextBoolean()) 1 else 2,
                phase = rnd.nextFloat() * 6.28f
            )
        }
    }
    val bokeh = remember {
        val rnd = Random(11)
        List(14) {
            Bokeh(
                x = rnd.nextFloat(),
                y = rnd.nextFloat(),
                radiusDp = 10f + rnd.nextFloat() * 26f,
                alpha = 0.06f + rnd.nextFloat() * 0.10f
            )
        }
    }

    val infinite = rememberInfiniteTransition(label = "launch")
    val snowT by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing), RepeatMode.Restart),
        label = "snow"
    )
    val swing by infinite.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "swing"
    )
    val owlFloat by infinite.animateFloat(
        initialValue = 0f,
        targetValue = -10f,
        animationSpec = infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "owl"
    )
    val glow by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(950, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )
    val shimmer by infinite.animateFloat(
        initialValue = -0.4f,
        targetValue = 1.4f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer"
    )
    val fireworkT by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "firework"
    )

    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, animationSpec = tween(durationMillis = (LAUNCH_DURATION_MS - 100).toInt(), easing = LinearEasing))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF071B5C), BrandNavy, PrimaryBlue.copy(alpha = 0.85f), Color(0xFF0A1F6E))
                )
            )
    ) {
        // Fon: bokeh nuqtalar, qor va sehrli uchqunlar
        Canvas(modifier = Modifier.fillMaxSize()) {
            bokeh.forEach { b ->
                drawCircle(
                    color = Color(0xFFFFE9A8).copy(alpha = b.alpha),
                    radius = b.radiusDp.dp.toPx(),
                    center = Offset(b.x * size.width, b.y * size.height)
                )
            }
            snow.forEach { s ->
                val y = ((s.y0 + snowT * s.speed) % 1f) * size.height
                val x = (s.x + sin(snowT * 2f * PI.toFloat() + s.phase) * 0.02f) * size.width
                drawCircle(
                    color = Color.White.copy(alpha = 0.55f + 0.35f * sin(s.phase + snowT * 6f)),
                    radius = s.radiusDp.dp.toPx(),
                    center = Offset(x, y)
                )
            }
            listOf(Offset(0.22f, 0.20f) to 0f, Offset(0.78f, 0.28f) to 0.5f).forEach { (center, offset) ->
                val local = (fireworkT + offset) % 1f
                if (local < 0.6f) {
                    val k = local / 0.6f
                    val c = Offset(center.x * size.width, center.y * size.height)
                    for (i in 0 until 14) {
                        val ang = i * (2f * PI.toFloat() / 14f)
                        val len = k * 70.dp.toPx()
                        val start = Offset(c.x + kotlin.math.cos(ang) * len * 0.3f, c.y + sin(ang) * len * 0.3f)
                        val end = Offset(c.x + kotlin.math.cos(ang) * len, c.y + sin(ang) * len)
                        drawLine(
                            color = (if (i % 2 == 0) PremiumGold else Color.White).copy(alpha = 1f - k),
                            start = start,
                            end = end,
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }
        }

        // Burchaklardagi archa va shar bezaklari: tebranib turadi
        Image(
            painter = painterResource(id = R.drawable.launch_deco_tl),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(width = 118.dp, height = 210.dp)
                .graphicsLayer {
                    rotationZ = swing
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
        )
        Image(
            painter = painterResource(id = R.drawable.launch_deco_tr),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(width = 118.dp, height = 210.dp)
                .graphicsLayer {
                    rotationZ = -swing
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
        )
        Image(
            painter = painterResource(id = R.drawable.launch_deco_ml),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(bottom = 60.dp)
                .size(width = 46.dp, height = 132.dp)
        )
        Image(
            painter = painterResource(id = R.drawable.launch_deco_mr),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(bottom = 60.dp)
                .size(width = 46.dp, height = 132.dp)
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp).align(Alignment.Center)
        ) {
            // Owl kadri: oltin chegara va suzib yurish animatsiyasi
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(260.dp)
                    .graphicsLayer { translationY = owlFloat }
                    .border(
                        width = 2.dp,
                        color = PremiumGold.copy(alpha = glow),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ill_owl_scene),
                    contentDescription = "Ta'lim Nazorati",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                text = "TA'LIM NAZORATI",
                style = MaterialTheme.typography.headlineMedium.copy(
                    shadow = Shadow(
                        color = PremiumGold.copy(alpha = glow * 0.9f),
                        blurRadius = 22f
                    )
                ),
                color = PremiumGold,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = "Bilim — kelajak kalitidir!",
                style = MaterialTheme.typography.bodyLarge,
                color = Color.White.copy(alpha = 0.92f)
            )
            Spacer(Modifier.height(28.dp))

            // Yuklanish paneli: oltin to'lish va yaltiroq sweep
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.62f)
                    .height(18.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.18f))
                    .border(1.dp, PremiumGold.copy(alpha = 0.7f), RoundedCornerShape(50))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.value)
                        .height(18.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Brush.horizontalGradient(listOf(Color(0xFFF59E0B), PremiumGold)))
                        .drawWithContent {
                            drawContent()
                            val x = shimmer * size.width
                            drawRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.7f), Color.Transparent),
                                    startX = x - size.width * 0.25f,
                                    endX = x + size.width * 0.25f
                                )
                            )
                        }
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Iltimos, kuting...",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.8f)
            )
        }
    }
}
