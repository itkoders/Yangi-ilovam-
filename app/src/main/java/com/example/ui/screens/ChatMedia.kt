package com.example.ui.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayOutputStream
import java.io.File

/** Sovg'a va stikerlar. code serverga yuboriladi, emoji va label ekranda ko'rsatiladi. */
data class ChatSticker(val code: String, val emoji: String, val label: String, val isGift: Boolean)

val CHAT_STICKERS: List<ChatSticker> = listOf(
    ChatSticker("gift_red", "🎁", "Sovg'a", true),
    ChatSticker("gift_gold", "🎀", "Oltin lenta", true),
    ChatSticker("tree", "🎄", "Bayram daraxti", false),
    ChatSticker("santa", "🎅", "Qorbobo", false),
    ChatSticker("snow", "❄️", "Qor", false),
    ChatSticker("star", "⭐", "Yulduz", false),
    ChatSticker("bell", "🔔", "Qo'ng'iroq", false),
    ChatSticker("cookie", "🍪", "Pechenye", false),
    ChatSticker("candle", "🕯️", "Sham", false),
    ChatSticker("deer", "🦌", "Bug'u", false),
    ChatSticker("owl", "🦉", "Boyqush", false),
    ChatSticker("trophy", "🏆", "Kubok", false)
)

fun stickerFor(code: String): ChatSticker =
    CHAT_STICKERS.firstOrNull { it.code == code } ?: CHAT_STICKERS.first()

/** Rasmni 192x192 kvadrat JPEG qilib base64 ga aylantiradi. Xato bo'lsa null. */
fun encodeAvatar(context: Context, uri: Uri): String? {
    return try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (bounds.outWidth / (sample * 2) >= 256 && bounds.outHeight / (sample * 2) >= 256) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val side = minOf(src.width, src.height)
        val square = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
        val scaled = Bitmap.createScaledBitmap(square, 192, 192, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 82, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (e: Exception) {
        null
    }
}

/** base64 rasmni Compose uchun ImageBitmap ga aylantiradi. */
fun base64ToImage(b64: String): ImageBitmap? {
    if (b64.isBlank()) return null
    return try {
        val bytes = Base64.decode(b64, Base64.NO_WRAP)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } catch (e: Exception) {
        null
    }
}

data class VoiceClip(val base64: String, val label: String)

/** Ovoz yozish. Maksimal 60 soniya; AAC/M4A, kichik bitrate (server limiti uchun). */
class VoiceRecorder private constructor(
    private val recorder: MediaRecorder,
    private val file: File,
    private val startedAt: Long
) {
    /** Yozuvni to'xtatadi va yuborishga tayyor qiladi. Juda qisqa bo'lsa null. */
    fun finish(): VoiceClip? {
        return try {
            recorder.stop()
            recorder.release()
            val secs = ((System.currentTimeMillis() - startedAt) / 1000).toInt().coerceAtLeast(1)
            val bytes = file.readBytes()
            file.delete()
            VoiceClip(Base64.encodeToString(bytes, Base64.NO_WRAP), "%d:%02d".format(secs / 60, secs % 60))
        } catch (e: Exception) {
            cancel()
            null
        }
    }

    fun cancel() {
        try { recorder.stop() } catch (_: Exception) { }
        try { recorder.release() } catch (_: Exception) { }
        file.delete()
    }

    companion object {
        fun start(context: Context): VoiceRecorder? {
            return try {
                val f = File(context.cacheDir, "rec_${System.currentTimeMillis()}.m4a")
                val r = MediaRecorder()
                r.setAudioSource(MediaRecorder.AudioSource.MIC)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioEncodingBitRate(32000)
                r.setAudioSamplingRate(22050)
                r.setOutputFile(f.absolutePath)
                r.prepare()
                r.start()
                VoiceRecorder(r, f, System.currentTimeMillis())
            } catch (e: Exception) {
                null
            }
        }
    }
}

/** Ovozli xabarni ijro etish. */
class VoicePlayer {
    private var player: MediaPlayer? = null

    fun play(context: Context, base64: String, onDone: () -> Unit) {
        stop()
        try {
            val f = File(context.cacheDir, "voice_${base64.hashCode()}.m4a")
            if (!f.exists()) f.writeBytes(Base64.decode(base64, Base64.NO_WRAP))
            val mp = MediaPlayer()
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener {
                it.release()
                if (player === it) player = null
                onDone()
            }
            mp.prepare()
            mp.start()
            player = mp
        } catch (e: Exception) {
            stop()
            onDone()
        }
    }

    fun stop() {
        player?.let {
            try { it.stop() } catch (_: Exception) { }
            it.release()
        }
        player = null
    }
}

/** Chatda yuboriladigan rasm hajmi chegarasi (base64 belgilarda). Serverdagi qiymat bilan bir xil. */
const val CHAT_MAX_IMAGE_B64 = 900_000

/** Galereyadan tanlangan rasmni kichraytirib, JPEG base64 ko'rinishida qaytaradi. */
fun encodeChatImage(context: Context, uri: Uri): String? {
    return try {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
        var sample = 1
        while (maxSide / sample > 1600) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        var bmp: android.graphics.Bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val scale = 900f / maxOf(bmp.width, bmp.height).coerceAtLeast(1)
        if (scale < 1f) {
            bmp = android.graphics.Bitmap.createScaledBitmap(
                bmp,
                (bmp.width * scale).toInt().coerceAtLeast(1),
                (bmp.height * scale).toInt().coerceAtLeast(1),
                true
            )
        }
        for (quality in intArrayOf(80, 65, 50, 35)) {
            val out = java.io.ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, quality, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            if (b64.length <= CHAT_MAX_IMAGE_B64) return b64
        }
        null
    } catch (e: Exception) {
        null
    }
}

