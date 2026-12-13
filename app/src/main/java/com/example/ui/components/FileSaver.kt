package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

private const val DOWNLOAD_FOLDER = "Talim Nazorati"

/**
 * Faylni qurilmaning Yuklab olinganlar (Downloads) papkasiga saqlaydi.
 * Android 10+ — MediaStore orqali (ruxsat talab qilinmaydi). Eski versiyalar — ilova papkasi.
 * Saqlangan joy matnini qaytaradi, xatolikda null.
 */
fun saveExportToDownloads(context: Context, source: File, mimeType: String): String? = runCatching {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, source.name)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$DOWNLOAD_FOLDER")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return@runCatching null
        val written = resolver.openOutputStream(uri)?.use { out ->
            source.inputStream().use { input -> input.copyTo(out) }
            true
        } ?: false
        if (!written) {
            resolver.delete(uri, null, null)
            return@runCatching null
        }
        resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
        "Downloads/$DOWNLOAD_FOLDER/${source.name}"
    } else {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: return@runCatching null
        val dir = File(base, DOWNLOAD_FOLDER).apply { mkdirs() }
        val target = File(dir, source.name)
        source.copyTo(target, overwrite = true)
        target.absolutePath
    }
}.getOrNull()

/**
 * Eksport natijasini saqlaydi va foydalanuvchiga xabar beradi.
 * Saqlab bo'lmasa — ulashish oynasini ochadi. Muvaffaqiyatli bo'lsa true.
 */
fun saveOrShareExport(
    context: Context,
    file: File,
    mimeType: String,
    onShowMessage: (String) -> Unit
): Boolean {
    val saved = saveExportToDownloads(context, file, mimeType)
    if (saved != null) {
        onShowMessage("Yuklab olindi: $saved")
        return true
    }
    return shareFileWithProvider(context, file, mimeType)
}
