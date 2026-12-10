package com.example.ui.components

import android.net.Uri
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.VideoView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import kotlinx.coroutines.delay

/** Reklama kamida shuncha soniya majburan ko'rsatiladi; shundan keyin o'tkazib yuborish mumkin. */
private const val INTRO_AD_MIN_SECONDS = 3

/**
 * Ilova har safar ochilganda (jarayon boshlanganda) reklama videosini ko'rsatadi.
 * Birinchi [INTRO_AD_MIN_SECONDS] soniya o'tkazib yuborib bo'lmaydi.
 * Video tugagach yoki xatolik bo'lsa, ilova odatdagi oqimga o'tadi.
 * Holat rotatsiyada saqlanadi, shuning uchun video qayta boshlanmaydi.
 */
@Composable
fun IntroAdGate(content: @Composable () -> Unit) {
    var finished by rememberSaveable { mutableStateOf(false) }
    if (finished) {
        content()
    } else {
        IntroAdScreen(onFinished = { finished = true })
    }
}

@Composable
private fun IntroAdScreen(onFinished: () -> Unit) {
    val context = LocalContext.current
    val videoUri = remember(context) {
        Uri.parse("android.resource://${context.packageName}/${R.raw.intro_ad}")
    }
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    val canSkip = elapsedSeconds >= INTRO_AD_MIN_SECONDS

    LaunchedEffect(Unit) {
        while (elapsedSeconds < INTRO_AD_MIN_SECONDS) {
            delay(1_000L)
            elapsedSeconds++
        }
    }

    // Orqaga tugmasi faqat majburiy vaqt tugagach ishlaydi.
    BackHandler(enabled = true) {
        if (canSkip) onFinished()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black)
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                val wrapper = FrameLayout(ctx)
                val video = VideoView(ctx).apply {
                    setVideoURI(videoUri)
                    setOnPreparedListener { player ->
                        player.isLooping = false
                        start()
                    }
                    setOnCompletionListener { onFinished() }
                    setOnErrorListener { _, _, _ ->
                        onFinished()
                        true
                    }
                }
                wrapper.addView(
                    video,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        Gravity.CENTER
                    )
                )
                wrapper
            }
        )

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 48.dp, end = 16.dp),
            horizontalAlignment = Alignment.End
        ) {
            if (canSkip) {
                TextButton(onClick = onFinished) {
                    Text(text = "Davom etish", color = Color.White)
                }
            } else {
                Text(
                    text = "Reklama · ${INTRO_AD_MIN_SECONDS - elapsedSeconds} soniya",
                    color = Color.White
                )
            }
        }
    }
}
