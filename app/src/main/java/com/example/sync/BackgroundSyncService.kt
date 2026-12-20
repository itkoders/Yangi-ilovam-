package com.example.sync

import android.app.ForegroundServiceStartNotAllowedException
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.data.local.PreferencesStore
import com.example.data.remote.CenterRepository
import com.example.domain.update.AppUpdateChecker
import com.example.domain.model.NotificationType
import com.example.notifications.AppNotificationHelper
import com.example.notifications.NotificationFormatter
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

class BackgroundSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null
    private lateinit var preferencesStore: PreferencesStore
    private lateinit var repository: CenterRepository
    private val dispatchedNotificationIds = mutableSetOf<String>()
    private var lastUpdateCheckAt = 0L

    override fun onCreate() {
        super.onCreate()
        preferencesStore = PreferencesStore(applicationContext)
        repository = CenterRepository(applicationContext)
        AppNotificationHelper.ensureChannels(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Tugmasiz: xizmat faqat ilova sozlamasidagi "orqa fon" kaliti o'chirilganda to'xtaydi.
        // Tizim to'xtatib qo'ysa ham START_STICKY tufayli qayta ishga tushadi.
        if (!startForegroundCompat()) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (pollJob?.isActive != true) {
            pollJob = serviceScope.launch {
                runPollingLoop()
            }
        }
        return START_STICKY
    }

    private fun startForegroundCompat(): Boolean {
        return try {
            val openAppIntent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openPending = PendingIntent.getActivity(
                this,
                8101,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(this, AppNotificationHelper.CHANNEL_BACKGROUND_SERVICE)
                .setSmallIcon(R.drawable.ic_stat_talim)
                .setContentTitle("TALIM NAZORATI • Orqa fon sinxronizatsiyasi")
                .setContentText("Yangi ball, test va tölov xabarlari kuzatilmoqda")
                .setOngoing(true)
                .setSilent(true)
                .setCategory(NotificationCompat.CATEGORY_SERVICE)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setContentIntent(openPending)
                .build()

            val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
            ServiceCompat.startForeground(this, SERVICE_NOTIF_ID, notification, serviceType)
            true
        } catch (e: Exception) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && e is ForegroundServiceStartNotAllowedException) {
                Log.w(TAG, "Foreground service start restricted by OS", e)
            } else {
                Log.w(TAG, "Unable to enter foreground for sync", e)
            }
            false
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
    }

    private suspend fun runPollingLoop() {
        while (serviceScope.isActive) {
            try {
                val settings = preferencesStore.notificationSettings.first()
                if (!settings.backgroundSyncEnabled || !settings.enabled) {
                    stopForegroundCompat()
                    stopSelf()
                    break
                }

                if (MainViewModel.isDeviceOnline(applicationContext)) {
                    if (System.currentTimeMillis() - lastUpdateCheckAt >= UPDATE_CHECK_INTERVAL_MS) {
                        lastUpdateCheckAt = System.currentTimeMillis()
                        checkForNewRelease()
                    }
                    val portalSession = preferencesStore.activePortalSession.first()
                    val authSession = preferencesStore.activeAuthSession.first()

                    if (portalSession.portalKey.isNotBlank() && settings.portalLiveAlertsEnabled) {
                        val snapshot = repository.fetchParentPortalOnce(portalSession.portalKey)
                        if (snapshot != null) {
                            val newDigest = AppNotificationHelper.computePortalDigest(snapshot)
                            val prevDigest = settings.lastPortalDigest
                            if (prevDigest.isBlank()) {
                                preferencesStore.updateLastPortalDigest(newDigest)
                            } else if (newDigest != prevDigest) {
                                val change = AppNotificationHelper.extractPortalChangeNotification(prevDigest, snapshot)
                                if (change != null) {
                                    val (title, body, type) = change
                                    AppNotificationHelper.showCustomNotification(
                                        context = applicationContext,
                                        notificationId = abs((snapshot.id + newDigest).hashCode()) % 800000 + 2000,
                                        channelId = AppNotificationHelper.channelIdForType(type),
                                        title = title,
                                        body = body,
                                        categoryLabel = "${NotificationFormatter.emojiForType(type, title, body)} ${type.labelUz}",
                                        openTabRoute = AppNotificationHelper.TAB_PORTAL_ALERTS,
                                        postSummary = false
                                    )
                                }
                                preferencesStore.updateLastPortalDigest(newDigest)
                            }
                        }
                    } else if (authSession.centerId.isNotBlank() && authSession.role != "SUPER_ADMIN") {
                        val records = repository.fetchNotificationsOnce(authSession.centerId)
                        if (records.isNotEmpty()) {
                            if (settings.lastSeenNotificationEpoch == 0L) {
                                val baseline = records.maxOfOrNull { it.createdAtEpoch } ?: 1L
                                preferencesStore.updateLastSeenNotificationEpoch(baseline)
                            } else {
                                val fresh = AppNotificationHelper.filterNewUnreadNotifications(
                                    notifications = records,
                                    lastSeenEpoch = settings.lastSeenNotificationEpoch,
                                    alreadyDispatchedIds = dispatchedNotificationIds,
                                    settings = settings
                                )
                                if (fresh.isNotEmpty()) {
                                    fresh.takeLast(4).forEach { record ->
                                        AppNotificationHelper.showRecordNotification(
                                            context = applicationContext,
                                            record = record,
                                            settings = settings
                                        )
                                    }
                                    fresh.forEach { dispatchedNotificationIds.add(it.id) }
                                    preferencesStore.updateLastSeenNotificationEpoch(fresh.maxOf { it.createdAtEpoch })
                                }
                            }
                        }
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                Log.w(TAG, "Background sync poll error: ${e.message}")
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    /** Yangi reliz bo'lsa, shu versiya uchun bir marta bildirishnoma chiqaradi. */
    private suspend fun checkForNewRelease() {
        val info = AppUpdateChecker.checkGithubLatestRelease(
            AppUpdateChecker.DEFAULT_UPDATE_REPO,
            BuildConfig.VERSION_CODE,
            BuildConfig.VERSION_NAME
        ).getOrNull() ?: return
        if (!info.hasUpdate) return
        val prefs = applicationContext.getSharedPreferences("update_notify", Context.MODE_PRIVATE)
        if (prefs.getString("last_version", "") == info.latestVersionName) return
        AppNotificationHelper.showUpdateAvailable(applicationContext, info.latestVersionName)
        prefs.edit().putString("last_version", info.latestVersionName).apply()
    }

    override fun onDestroy() {
        pollJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "BackgroundSyncService"
        private const val SERVICE_NOTIF_ID = 900901
        private const val POLL_INTERVAL_MS = 25_000L
        private const val UPDATE_CHECK_INTERVAL_MS = 30 * 60_000L

        fun startIfPermitted(context: Context) {
            if (!AppNotificationHelper.hasNotificationPermission(context)) return
            val intent = Intent(context, BackgroundSyncService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Could not start BackgroundSyncService: ${e.message}")
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, BackgroundSyncService::class.java))
            }
        }
    }
}
