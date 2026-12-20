package com.example.domain.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Yangilanish holati: yuklash foizi, ruxsat kutish, xato yoki o'rnatish. */
sealed interface UpdateProgress {
    data object Idle : UpdateProgress
    /** percent = -1 bo'lsa hajm noma'lum (aniq foiz ko'rsatilmaydi). */
    data class Downloading(val percent: Int, val doneBytes: Long = 0L, val totalBytes: Long = -1L) : UpdateProgress
    data object NeedsPermission : UpdateProgress
    data object Installing : UpdateProgress
    data class Failed(val message: String) : UpdateProgress
}

/**
 * Yangi APK ni ilovaning o'zi yuklab oladi va o'rnatishni boshlaydi.
 * Holat (foiz, ruxsat, xato) StateFlow orqali ekranga uzatiladi.
 */
object AppUpdateInstaller {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    private val _progress = MutableStateFlow<UpdateProgress>(UpdateProgress.Idle)
    val progress: StateFlow<UpdateProgress> = _progress.asStateFlow()

    /** Foydalanuvchi "Yangilaş" tugmasini bosganda. Ruxsat kutilayotgan bo'lsa, davom ettiradi. */
    fun onUserTap(context: Context, url: String, sha256: String = "") {
        val appContext = context.applicationContext
        if (_progress.value == UpdateProgress.NeedsPermission) {
            if (canInstallPackages(appContext)) {
                val apk = pendingApk(appContext)
                if (apk.exists()) {
                    finishInstall(appContext, apk)
                    return
                }
            } else {
                openInstallPermissionSettings(appContext)
                return
            }
        }
        startAppUpdate(appContext, url, sha256)
    }

    /**
     * Yuklashni foreground xizmatga topshiradi: ilova yopiq bo'lsa ham yuklash davom etadi,
     * tepadagi bildirishnomada MB holati ko'rinadi. Yuklanayotgan bo'lsa qayta boshlamaydi.
     */
    fun startAppUpdate(context: Context, url: String, sha256: String = "") {
        val appContext = context.applicationContext
        if (_progress.value is UpdateProgress.Downloading) return
        _progress.value = UpdateProgress.Downloading(0)
        AppUpdateService.start(appContext, url, sha256)
    }

    /** Xizmat yuklash baytlarini shu yerga uzatadi (ekran uchun). */
    internal fun reportBytes(done: Long, total: Long) {
        val pct = if (total > 0) (done * 100 / total).toInt().coerceIn(0, 100) else -1
        _progress.value = UpdateProgress.Downloading(pct, done, total)
    }

    /** Xizmat yuklashni tugatgach (muvaffaqiyat yoki xato). */
    internal fun reportFinished(error: String?) {
        _progress.value = if (error == null) UpdateProgress.Installing
        else UpdateProgress.Failed("Yuklab bölmadi: $error. Qayta urinib köring.")
    }

    /** Yuklash tugagan, lekin o'rnatish uchun ruxsat kerak: tugma "o'rnatish" holatiga o'tadi. */
    internal fun reportNeedsPermission() {
        _progress.value = UpdateProgress.NeedsPermission
    }

    /**
     * Ekran ochilganda (masalan, bildirishnomadan kirilganda) oldin yuklangan APK xesh bo'yicha
     * tekshiriladi. To'g'ri bo'lsa, tugma darhol o'rnatish holatiga o'tadi. Yuklash ketayotgan bo'lsa tegilmaydi.
     */
    fun syncOnLaunch(context: Context, expectedSha256: String) {
        if (expectedSha256.isBlank()) return
        val appContext = context.applicationContext
        scope.launch(Dispatchers.IO) {
            val apk = pendingApk(appContext)
            if (!apk.exists()) return@launch
            val actual = runCatching { sha256Hex(apk) }.getOrNull() ?: return@launch
            if (!actual.equals(expectedSha256, ignoreCase = true)) return@launch
            withContext(Dispatchers.Main.immediate) {
                val now = _progress.value
                if (now !is UpdateProgress.Downloading && now != UpdateProgress.Installing) {
                    _progress.value = UpdateProgress.NeedsPermission
                }
            }
        }
    }

    /** Baytlarni o'qish uchun qulay matn: 12.3 MB */
    fun formatMb(bytes: Long): String = String.format(java.util.Locale.US, "%.1f MB", bytes / 1048576.0)

    /** Ruxsat berilgach (ilovaga qaytganda) yuklangan APK o'rnatiladi. */
    fun resumePendingInstall(context: Context) {
        val appContext = context.applicationContext
        if (_progress.value != UpdateProgress.NeedsPermission) return
        if (!canInstallPackages(appContext)) return
        val apk = pendingApk(appContext)
        if (apk.exists()) finishInstall(appContext, apk)
    }

    private fun finishInstall(context: Context, apk: File) {
        if (!canInstallPackages(context)) {
            _progress.value = UpdateProgress.NeedsPermission
            openInstallPermissionSettings(context)
            return
        }
        _progress.value = UpdateProgress.Installing
        installApk(context, apk).onFailure {
            _progress.value = UpdateProgress.Failed("Örnatişni boşlab bölmadi. Qayta bosing.")
        }
    }

    private fun pendingApk(context: Context): File =
        File(File(context.cacheDir, "updates"), "talim-nazorati-update.apk")

    /**
     * APK ni yuklaydi. Uzilgan yuklash qolgan joyidan davom etadi (HTTP Range).
     * [expectedSha256] berilgan bo'lsa, yuklangan fayl shu xesh bilan tekshiriladi.
     * [onProgress] yuklangan foizni (0..100) beradi; hajm noma'lum bo'lsa -1.
     */
    suspend fun downloadApk(
        context: Context,
        url: String,
        expectedSha256: String = "",
        onProgress: (Int) -> Unit = {},
        onBytes: (done: Long, total: Long) -> Unit = { _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(AppUpdateChecker.isSafeHttpsUrl(url)) { "Yangilaniş havolasi xavfsiz emas." }
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "talim-nazorati-update.apk")
            val partial = File(dir, "talim-nazorati-update.part")
            val meta = File(dir, "talim-nazorati-update.meta")
            // Qisman fayl faqat o'sha havola va o'sha ETag bo'lsa davom ettiriladi (aks holda boshidan).
            val savedMeta = if (meta.exists()) meta.readLines() else emptyList()
            val canResume = partial.exists() && savedMeta.size >= 2 &&
                savedMeta[0] == url && savedMeta[1].isNotBlank()
            if (!canResume) {
                partial.delete()
                meta.delete()
            }
            val offset = if (canResume) partial.length() else 0L
            val builder = Request.Builder()
                .url(url)
                .header("User-Agent", "TalimNazorati-Android")
            if (offset > 0) {
                builder.header("Range", "bytes=$offset-")
                builder.header("If-Range", savedMeta[1])
            }
            client.newCall(builder.build()).execute().use { response ->
                if (response.code == 416) {
                    partial.delete()
                    meta.delete()
                    throw IOException("Yuklash qayta boshlanadi. Yana bosing.")
                }
                if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
                val body = response.body ?: throw IOException("Böş javob keldi.")
                val resumed = response.code == 206 && offset > 0
                val base = if (resumed) offset else 0L
                if (!resumed) partial.delete()
                meta.writeText("$url\n${response.header("ETag").orEmpty()}")
                val total = if (body.contentLength() > 0) body.contentLength() + base else -1L
                onProgress(if (total > 0) (base * 100 / total).toInt() else -1)
                body.byteStream().use { input ->
                    java.io.FileOutputStream(partial, resumed).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var done = base
                        var lastPct = -2
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            done += read
                            onBytes(done, total)
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt().coerceIn(0, 100)
                                if (pct != lastPct) {
                                    lastPct = pct
                                    onProgress(pct)
                                }
                            }
                        }
                    }
                }
            }
            if (expectedSha256.isNotBlank()) {
                val actual = sha256Hex(partial)
                if (!actual.equals(expectedSha256.trim(), ignoreCase = true)) {
                    partial.delete()
                    throw IOException("Yuklangan fayl buzilgan (xesh mos kelmadi). Qayta yuklang.")
                }
            }
            if (target.exists()) target.delete()
            check(partial.renameTo(target)) { "Faylni saqlab bölmadi." }
            target
        }
    }

    private fun sha256Hex(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermissionSettings(context: Context) {
        val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES)
            .setData(Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(intent) }
    }

    fun installApk(context: Context, apk: File): Result<Unit> = runCatching {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apk)
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }
}
