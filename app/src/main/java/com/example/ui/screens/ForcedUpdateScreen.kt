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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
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
    var showNotes by remember { mutableStateOf(false) }
    val parsed = remember(info.releaseNotes) { parseReleaseNotes(info.releaseNotes) }
    LaunchedEffect(Unit) { entered = true }
    val appContext = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(info.apkSha256) { AppUpdateInstaller.syncOnLaunch(appContext, info.apkSha256) }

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
            contentDescription = "Yangilaniş",
            contentScale = ContentScale.Crop,
            alignment = BiasAlignment(0.43f, -0.2f),
            modifier = Modifier
                .fillMaxSize()
                .alpha(heroAlpha)
                .scale(zoom)
        )
        // Video tayyor bo'lgach rasm ustiga chiqadi; video bo'lmasa rasm qoladi
        UpdateHeroVideo(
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
                text = "Joriy versiya: v${info.currentVersionName}. Davom etiş uçun yangilang.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.75f),
                textAlign = TextAlign.Center
            )

            // Yangilanish sababi va o'zgarishlar (qisqa ko'rinish)
            if (parsed.reason.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Yangilaniş sababi: ${parsed.reason}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                    textAlign = TextAlign.Center
                )
            }
            if (parsed.changes.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                parsed.changes.take(4).forEach { line ->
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

            OutlinedButton(
                onClick = { showNotes = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = "Nimalar yangilandi", color = Color.White, fontWeight = FontWeight.SemiBold)
            }

            Spacer(Modifier.height(12.dp))

            // Holatga qarab tugma va yuklash ko'rsatkichi
            val busy = progress is UpdateProgress.Downloading || progress is UpdateProgress.Installing
            val label = when (val p = progress) {
                UpdateProgress.Idle -> "Hozir yangilaş"
                is UpdateProgress.Downloading ->
                    if (p.totalBytes > 0) {
                        "Yuklanmoqda: ${p.percentOf()}%"
                    } else if (p.percent >= 0) {
                        "Yuklanmoqda: ${p.percent}%"
                    } else {
                        "Yuklanmoqda: ${AppUpdateInstaller.formatMb(p.doneBytes)}"
                    }
                UpdateProgress.NeedsPermission -> "Ruxsat berib, qayta bosing"
                UpdateProgress.Installing -> "Örnatilmoqda..."
                is UpdateProgress.Failed -> "Qayta uriniş"
            }
            Button(
                onClick = onUpdate,
                enabled = !busy,
                // O'chiq holatda ham matn aniq ko'rinsin (yuklash paytida foiz shu tugmada)
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2B6CFF),
                    contentColor = Color.White,
                    disabledContainerColor = Color(0xFF1E4FBF),
                    disabledContentColor = Color.White
                ),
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
                    if (p.totalBytes > 0 || p.percent >= 0) {
                        LinearProgressIndicator(
                            progress = { p.percentOf() / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (p.totalBytes > 0) {
                            "${p.percentOf()}% · ${AppUpdateInstaller.formatMb(p.doneBytes)} / ${AppUpdateInstaller.formatMb(p.totalBytes)}"
                        } else {
                            "Yuklanmoqda: ${AppUpdateInstaller.formatMb(p.doneBytes)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        text = "Ilovalarni örnatiş ruxsatini yoqing. Qaytgaç, yangilaniş avtomatik davom etadi.",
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
            Text(
                text = "Yaratuvchi: $APP_CREATOR",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.55f),
                textAlign = TextAlign.Center
            )
        }
    }

    if (showNotes) {
        AlertDialog(
            onDismissRequest = { showNotes = false },
            title = { Text("Nimalar yangilandi (v${info.latestVersionName})") },
            text = {
                Column(modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) {
                    Text("Yangilaniş sababi", fontWeight = FontWeight.Bold)
                    Text(parsed.reason.ifBlank { "Malumot kiritilmagan." })
                    Spacer(Modifier.height(12.dp))
                    Text("Özgarişlar", fontWeight = FontWeight.Bold)
                    if (parsed.changes.isEmpty()) {
                        Text("Batafsil malumot yÖq.")
                    } else {
                        parsed.changes.forEach { line ->
                            Text("• $line")
                            Spacer(Modifier.height(4.dp))
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Yaratuvchi: $APP_CREATOR", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotes = false }) { Text("Yopiş") }
            }
        )
    }
}

/** Yuklangan foiz (0..100). Hajm ma'lum bo'lsa baytlardan, aks holda yuborilgan foizdan hisoblanadi. */
private fun UpdateProgress.Downloading.percentOf(): Int =
    if (totalBytes > 0) (doneBytes * 100 / totalBytes).toInt().coerceIn(0, 100)
    else percent.coerceIn(0, 100)

/** Fon video: cheksiz, ovozsiz takrorlanadi. Yuklanmasa, ostidagi rasm ko'rinib turadi. */
@Composable
private fun UpdateHeroVideo(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(false) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri("android.resource://${context.packageName}/raw/update_hero_video"))
            repeatMode = Player.REPEAT_MODE_ONE
            volume = 0f
            playWhenReady = true
            prepare()
        }
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                ready = true
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    AndroidView(
        modifier = modifier.alpha(if (ready) 1f else 0f),
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                this.player = player
            }
        }
    )
}

/** Ilova yaratuvchisi (ekranda ko'rsatiladi). */
const val APP_CREATOR = "Berdiqulov Quvonchbek"

/** Reliz yozuvidan sabab va o'zgarishlar ro'yxatini ajratadi. Eski formatdagi matn sabab sifatida ko'rsatiladi. */
private data class ParsedNotes(val reason: String, val changes: List<String>)

private fun parseReleaseNotes(raw: String): ParsedNotes {
    val lines = raw.lines().map { it.trim() }
    val reason = lines.firstOrNull { it.startsWith("Yangilanish sababi:") }
        ?.removePrefix("Yangilanish sababi:")?.trim().orEmpty()
    val changes = lines
        .filter { it.startsWith("-") || it.startsWith("*") || it.startsWith("•") }
        .map { it.trimStart('-', '*', '•', ' ').trim() }
        .filter { it.isNotBlank() }
    val fallback = if (reason.isBlank() && changes.isEmpty()) raw.trim() else ""
    return ParsedNotes(reason.ifBlank { fallback }, changes)
}
