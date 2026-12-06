package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlin.math.sin
import kotlin.random.Random
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R

/**
 * Qishki tungi sahna: chuqur ko'k gradient, yorqin "bokeh" nuqtalar va
 * burchaklardagi archa shoxlari hamda shar bezaklar. Ichidagi matnlar oq rangda
 * bo'lishi uchun shu sahna uchun qorong'i rang sxemasi beriladi.
 */
@Composable
fun NightSkyBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    // Material standart konteyner ranglari binafsha tusli bo'lgani uchun
    // ularni shu sahna uchun ko'k-shisha ranglarga almashtiramiz.
    val nightScheme = darkColorScheme(
        primary = Color(0xFF6CB2FF),
        onPrimary = Color.White,
        primaryContainer = Color(0xFF1E5BE0),
        onPrimaryContainer = Color.White,
        secondary = Color(0xFF9BD0FF),
        onSecondary = Color(0xFF0B1F5C),
        secondaryContainer = Color(0x33FFFFFF),
        onSecondaryContainer = Color.White,
        tertiary = Color(0xFFFBBF24),
        tertiaryContainer = Color(0x33FBBF24),
        onTertiaryContainer = Color.White,
        surface = Color(0xFF0E2A6B),
        surfaceVariant = Color(0x26FFFFFF),
        surfaceContainer = Color(0x1AFFFFFF),
        surfaceContainerHigh = Color(0x26FFFFFF),
        surfaceContainerHighest = Color(0x33FFFFFF),
        onSurface = Color.White,
        onSurfaceVariant = Color(0xFFD6E4FF),
        outline = Color(0xFF8FB4F0),
        outlineVariant = Color(0x668FB4F0)
    )
    val snowParticles = remember {
        val rnd = Random(21)
        List(55) {
            SnowParticle(
                x = rnd.nextFloat(),
                y0 = rnd.nextFloat(),
                r = 1f + rnd.nextFloat() * 2.2f,
                speed = if (rnd.nextBoolean()) 1 else 2,
                phase = rnd.nextFloat() * 6.28f
            )
        }
    }
    val infinite = rememberInfiniteTransition(label = "night_snow")
    val snowT by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "night_snow_t"
    )
    val baubleSwing by infinite.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(1900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "night_bauble"
    )
    MaterialTheme(colorScheme = nightScheme) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF071B4D),
                            Color(0xFF123A8C),
                            Color(0xFF1B4FB8),
                            Color(0xFF0B2C7A)
                        )
                    )
                )
                .drawBehind {
                    // Yumshoq yorug' nuqtalar (bokeh)
                    val spots = listOf(
                        Triple(0.12f, 0.40f, 34f),
                        Triple(0.88f, 0.22f, 28f),
                        Triple(0.80f, 0.70f, 42f),
                        Triple(0.20f, 0.85f, 30f),
                        Triple(0.50f, 0.10f, 22f)
                    )
                    spots.forEach { (x, y, r) ->
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x55FFFFFF), Color.Transparent),
                                center = Offset(size.width * x, size.height * y),
                                radius = r * 2.2f
                            ),
                            radius = r * 2.2f,
                            center = Offset(size.width * x, size.height * y)
                        )
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                snowParticles.forEach { p ->
                    val y = ((p.y0 + snowT * p.speed) % 1f) * size.height
                    val x = (p.x + fsin(snowT * 6.2832f + p.phase) * 0.02f) * size.width
                    drawCircle(
                        color = Color.White.copy(alpha = 0.45f + 0.4f * fsin(p.phase + snowT * 9f).let { if (it < 0f) -it else it }),
                        radius = p.r.dp.toPx(),
                        center = Offset(x, y)
                    )
                }
            }
            Image(
                painter = painterResource(id = R.drawable.auth_fir_tl),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .size(width = 60.dp, height = 120.dp)
            )
            Image(
                painter = painterResource(id = R.drawable.auth_bauble_r),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 150.dp, end = 4.dp)
                    .size(44.dp)
                    .graphicsLayer {
                        rotationZ = baubleSwing
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
            )
            Image(
                painter = painterResource(id = R.drawable.auth_bauble_silver),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 6.dp, bottom = 160.dp)
                    .size(38.dp)
                    .graphicsLayer {
                        rotationZ = -baubleSwing
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
            )
            Image(
                painter = painterResource(id = R.drawable.auth_fir_bl),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .size(width = 60.dp, height = 120.dp)
            )
            Image(
                painter = painterResource(id = R.drawable.auth_bauble_bl),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 6.dp, bottom = 6.dp)
                    .size(44.dp)
                    .graphicsLayer {
                        rotationZ = -baubleSwing
                        transformOrigin = TransformOrigin(0.5f, 0f)
                    }
            )
            Image(
                painter = painterResource(id = R.drawable.auth_fir_br),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(width = 50.dp, height = 120.dp)
            )
            content()
        }
    }
}

/** Shisha (frost glass) karta: yarim shaffof oq fon va yorug' chegara. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.08f))
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.35f), shape)
            .padding(16.dp),
        content = content
    )
}

private data class SnowParticle(
    val x: Float,
    val y0: Float,
    val r: Float,
    val speed: Int,
    val phase: Float
)

/**
 * Karta tepasiga oq qor qopqog'i chizadi (mockupdagidek).
 */
fun Modifier.snowCap(): Modifier = this.drawWithContent {
    drawContent()
    val capH = 8.dp.toPx()
    val blobs = listOf(0.18f to 0.22f, 0.42f to 0.30f, 0.70f to 0.24f, 0.90f to 0.14f)
    blobs.forEach { (cx, wFrac) ->
        val w = size.width * wFrac
        drawRoundRect(
            color = Color.White.copy(alpha = 0.95f),
            topLeft = Offset(size.width * cx - w / 2f, -capH / 2f),
            size = Size(w, capH * 2f),
            cornerRadius = CornerRadius(capH * 2f)
        )
    }
}

private fun fsin(x: Float): Float = sin(x.toDouble()).toFloat()

/** Tungi sahna uchun shisha uslubidagi kiritish maydoni ranglari. */
@Composable
fun glassFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Color.White.copy(alpha = 0.14f),
    unfocusedContainerColor = Color.White.copy(alpha = 0.10f),
    disabledContainerColor = Color.White.copy(alpha = 0.06f),
    focusedBorderColor = Color(0xFF6CB2FF),
    unfocusedBorderColor = Color.White.copy(alpha = 0.40f),
    focusedTextColor = Color.White,
    unfocusedTextColor = Color.White,
    cursorColor = Color.White,
    focusedLabelColor = Color.White,
    unfocusedLabelColor = Color.White.copy(alpha = 0.80f),
    focusedLeadingIconColor = Color.White,
    unfocusedLeadingIconColor = Color.White.copy(alpha = 0.85f),
    focusedTrailingIconColor = Color.White,
    unfocusedTrailingIconColor = Color.White.copy(alpha = 0.85f),
    focusedPlaceholderColor = Color.White.copy(alpha = 0.6f),
    unfocusedPlaceholderColor = Color.White.copy(alpha = 0.6f)
)
