package com.example.ui.components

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
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    val nightScheme = darkColorScheme(
        primary = Color(0xFF6CB2FF),
        onPrimary = Color.White,
        surface = Color(0xFF0E2A6B),
        onSurface = Color.White,
        onSurfaceVariant = Color(0xFFD6E4FF),
        outline = Color(0xFF8FB4F0)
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
