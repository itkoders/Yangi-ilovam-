package com.example.domain.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

/**
 * Yangilanish APK sini foreground xizmatda yuklaydi.
 * Ilova yopiq bo'lsa ham davom etadi; tepadagi bildirishnomada MB holati ko'rinadi.
 * Tugagach "o'rnatish uchun bosing" bildirishnomasi chiqadi.
 */
class AppUpdateService : Service() {

    companion object {
        private const val EXTRA_URL = "update_url"
        private const val EXTRA_SHA = "update_sha256"
        private const val CHANNEL_ID = "app_update_progress"
        private const val NOTIFICATION_ID = 7301
        private const val NOTIFY_STEP_BYTES = 256L * 1024

        fun start(context: Context, url: String, sha256: String = "") {
            val intent = Intent(context, AppUpdateService::class.java)
                .putExtra(EXTRA_URL, url)
                .putExtra(EXTRA_SHA, sha256)
            ContextCompat.startForegroundService(context, intent)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var running = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val url = intent?.getStringExtra(EXTRA_URL)
        val sha256 = intent?.getStringExtra(EXTRA_SHA).orEmpty()
        if (url.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (running) return START_NOT_STICKY
        running = true

        ensureChannel()
        val first = progressNotification(0L, -1L)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, first, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, first)
        }

        scope.launch {
            var lastNotified = -1L
            val result = AppUpdateInstaller.downloadApk(
                context = applicationContext,
                url = url,
                expectedSha256 = sha256,
                onBytes = { done, total ->
                    AppUpdateInstaller.reportBytes(done, total)
                    if (done - lastNotified >= NOTIFY_STEP_BYTES || (total > 0 && done >= total)) {
                        lastNotified = done
                        notifyQuietly(progressNotification(done, total))
                    }
                }
            )
            result.onSuccess { apk ->
                // Ruxsat bo'lsa darhol o'rnatiladi; aks holda ekran "o'rnatish" tugmasini ko'rsatadi
                if (AppUpdateInstaller.canInstallPackages(applicationContext)) {
                    AppUpdateInstaller.reportFinished(null)
                    runCatching { AppUpdateInstaller.installApk(applicationContext, apk) }
                } else {
                    AppUpdateInstaller.reportNeedsPermission()
                }
                notifyQuietly(readyNotification(apk))
            }.onFailure { e ->
                val msg = e.localizedMessage ?: "internetni tekşiring"
                AppUpdateInstaller.reportFinished(msg)
                notifyQuietly(failedNotification(msg))
            }
            running = false
            stopForeground(STOP_FOREGROUND_DETACH)
            stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        super.onDestroy()
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Ilova yangilanishi", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Yangi versiya yuklanishi holati"
                setShowBadge(false)
            }
        )
    }

    private fun progressNotification(done: Long, total: Long): Notification {
        val text = if (total > 0) {
            val pct = (done * 100 / total).toInt().coerceIn(0, 100)
            "$pct% · ${AppUpdateInstaller.formatMb(done)} / ${AppUpdateInstaller.formatMb(total)}"
        } else {
            "Yuklanmoqda: ${AppUpdateInstaller.formatMb(done)}"
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Yangilanish yuklanmoqda")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        if (total > 0) {
            val percent = (done * 100 / total).toInt().coerceIn(0, 100)
            builder.setProgress(100, percent, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun readyNotification(apk: File): Notification {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apk)
        val install = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            this, 0, install, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("Yangilanish tayyor")
            .setContentText("O'rnatish uchun bosing")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
    }

    private fun failedNotification(msg: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Yangilanish yuklanmadi")
            .setContentText(msg)
            .setAutoCancel(true)
            .build()

    private fun notifyQuietly(notification: Notification) {
        runCatching {
            NotificationManagerCompat.from(this).notify(NOTIFICATION_ID, notification)
        }
    }
}
