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
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Yangi APK ni ilovaning o'zi yuklab oladi va o'rnatishni boshlaydi.
 * Foydalanuvchi har safar brauzerdan APK yuklab olmaydi.
 */
object AppUpdateInstaller {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    /** Yangilanishni fonda yuklab, o'rnatishni boshlaydi. Xato bo'lsa brauzer orqali yuklashga o'tadi. */
    fun startAppUpdate(context: Context, url: String) {
        val appContext = context.applicationContext
        Toast.makeText(appContext, "Yangilanish yuklanmoqda...", Toast.LENGTH_SHORT).show()
        scope.launch {
            val result = downloadApk(appContext, url)
            result.onSuccess { apk ->
                if (canInstallPackages(appContext)) {
                    installApk(appContext, apk).onFailure {
                        Toast.makeText(appContext, "O'rnatishni boshlab bo'lmadi.", Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(
                        appContext,
                        "Ilovaga o'rnatish ruxsatini bering, so'ng qayta bosing.",
                        Toast.LENGTH_LONG
                    ).show()
                    openInstallPermissionSettings(appContext)
                }
            }.onFailure {
                Toast.makeText(appContext, "Yuklab bo'lmadi. Brauzer orqali ochilmoqda.", Toast.LENGTH_LONG).show()
                AppUpdateChecker.openUpdateInBrowser(appContext, url)
            }
        }
    }

    suspend fun downloadApk(context: Context, url: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(AppUpdateChecker.isSafeHttpsUrl(url)) { "Yangilanish havolasi xavfsiz emas." }
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val target = File(dir, "talim-nazorati-update.apk")
            val partial = File(dir, "talim-nazorati-update.part")
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "TalimNazorati-Android")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw IOException("Yuklab olish xatosi: HTTP ${response.code}")
                val body = response.body ?: throw IOException("Bo'sh javob keldi.")
                body.byteStream().use { input ->
                    partial.outputStream().use { output -> input.copyTo(output) }
                }
            }
            if (target.exists()) target.delete()
            check(partial.renameTo(target)) { "Faylni saqlab bo'lmadi." }
            target
        }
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
