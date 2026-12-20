package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.notifications.NotificationSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "talim_nazorati_prefs")

enum class AppThemeMode(val labelUz: String) {
    SYSTEM("Tizim"),
    LIGHT("Yorug' (Qorli)"),
    DARK("Tungi (Moviy)")
}

data class TelegramConfig(
    val botToken: String = "",
    val chatId: String = ""
)

data class ActivePortalSession(
    val portalKey: String = "",
    val portalLogin: String = ""
)

data class ActiveAuthSession(
    val role: String = "",
    val centerId: String = "",
    val accessKey: String = ""
)

class PreferencesStore(private val context: Context) {
    private val keyBotToken = stringPreferencesKey("telegram_bot_token")
    private val keyChatId = stringPreferencesKey("telegram_chat_id")
    private val keyActiveCenterId = stringPreferencesKey("active_center_id")
    private val keyAuthRole = stringPreferencesKey("active_auth_role")
    private val keyAdminKey = stringPreferencesKey("active_admin_key")
    private val keyThemeMode = stringPreferencesKey("app_theme_mode")
    private val keyAppPinHash = stringPreferencesKey("app_pin_hash")
    private val keyWhatsNewSeen = stringPreferencesKey("whats_new_seen_version")
    private val keyAppPinLockDelay = intPreferencesKey("app_pin_lock_delay_sec")
    private val keyPortalKey = stringPreferencesKey("active_portal_key")
    private val keyPortalLogin = stringPreferencesKey("active_portal_login")

    private val keyNotifEnabled = booleanPreferencesKey("notif_master_enabled")
    private val keyNotifPayments = booleanPreferencesKey("notif_payments_enabled")
    private val keyNotifHomework = booleanPreferencesKey("notif_homework_enabled")
    private val keyNotifAttendance = booleanPreferencesKey("notif_attendance_enabled")
    private val keyNotifTests = booleanPreferencesKey("notif_tests_enabled")
    private val keyNotifPortalLive = booleanPreferencesKey("notif_portal_live_enabled")
    private val keyNotifLastEpoch = longPreferencesKey("notif_last_seen_epoch")
    private val keyNotifPortalDigest = stringPreferencesKey("notif_last_portal_digest")
    private val keyUiTapSoundsEnabled = booleanPreferencesKey("ui_tap_sounds_enabled")
    private val keyBackgroundSyncEnabled = booleanPreferencesKey("background_sync_enabled")
    private val keyRankingBackfillVersion = intPreferencesKey("ranking_backfill_version")

    val rankingBackfillVersion: Flow<Int> = context.dataStore.data.map { prefs -> prefs[keyRankingBackfillVersion] ?: 0 }

    suspend fun saveRankingBackfillVersion(version: Int) {
        context.dataStore.edit { prefs -> prefs[keyRankingBackfillVersion] = version }
    }

    val telegramConfig: Flow<TelegramConfig> = context.dataStore.data.map { prefs ->
        TelegramConfig(
            botToken = prefs[keyBotToken].orEmpty(),
            chatId = prefs[keyChatId].orEmpty()
        )
    }

    val activeCenterId: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[keyActiveCenterId]
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        val raw = prefs[keyThemeMode]
        AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.SYSTEM
    }

    val activePortalSession: Flow<ActivePortalSession> = context.dataStore.data.map { prefs ->
        ActivePortalSession(
            portalKey = prefs[keyPortalKey].orEmpty(),
            portalLogin = prefs[keyPortalLogin].orEmpty()
        )
    }

    val activeAuthSession: Flow<ActiveAuthSession> = context.dataStore.data.map { prefs ->
        ActiveAuthSession(
            role = prefs[keyAuthRole].orEmpty(),
            centerId = prefs[keyActiveCenterId].orEmpty(),
            accessKey = prefs[keyAdminKey].orEmpty()
        )
    }

    val notificationSettings: Flow<NotificationSettings> = context.dataStore.data.map { prefs ->
        NotificationSettings(
            enabled = prefs[keyNotifEnabled] ?: true,
            paymentsEnabled = prefs[keyNotifPayments] ?: true,
            homeworkEnabled = prefs[keyNotifHomework] ?: true,
            attendanceEnabled = prefs[keyNotifAttendance] ?: true,
            testsEnabled = prefs[keyNotifTests] ?: true,
            portalLiveAlertsEnabled = prefs[keyNotifPortalLive] ?: true,
            uiTapSoundsEnabled = prefs[keyUiTapSoundsEnabled] ?: true,
            backgroundSyncEnabled = prefs[keyBackgroundSyncEnabled] ?: true,
            lastSeenNotificationEpoch = prefs[keyNotifLastEpoch] ?: 0L,
            lastPortalDigest = prefs[keyNotifPortalDigest].orEmpty()
        )
    }

    suspend fun saveTelegramConfig(botToken: String, chatId: String) {
        context.dataStore.edit { prefs ->
            prefs[keyBotToken] = botToken.trim()
            prefs[keyChatId] = chatId.trim()
        }
    }

    suspend fun saveActiveCenterId(centerId: String) {
        context.dataStore.edit { prefs ->
            prefs[keyActiveCenterId] = centerId.trim()
        }
    }

    /** Ilova kirish PIN-kodi (salt:hash). Bo'sh bo'lsa PIN o'chiq. */
    val appPinHash: Flow<String> = context.dataStore.data.map { prefs -> prefs[keyAppPinHash].orEmpty() }

    /** Fonda qancha turgandan keyin PIN so'ralsin (sekund): 0 = darhol. */
    val appPinLockDelaySec: Flow<Int> = context.dataStore.data.map { prefs -> prefs[keyAppPinLockDelay] ?: 0 }

    suspend fun saveAppPinLockDelaySec(seconds: Int) {
        context.dataStore.edit { prefs ->
            prefs[keyAppPinLockDelay] = seconds
        }
    }

    suspend fun saveAppPinHash(value: String) {
        context.dataStore.edit { prefs ->
            prefs[keyAppPinHash] = value
        }
    }

    /** "Yangiliklar" oynasi oxirgi ko'rsatilgan versiya nomi. */
    val whatsNewSeenVersion: Flow<String> = context.dataStore.data.map { prefs -> prefs[keyWhatsNewSeen].orEmpty() }

    suspend fun saveWhatsNewSeenVersion(version: String) {
        context.dataStore.edit { prefs -> prefs[keyWhatsNewSeen] = version }
    }

    suspend fun saveThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[keyThemeMode] = mode.name
        }
    }

    suspend fun saveParentPortalSession(portalKey: String, portalLogin: String) {
        context.dataStore.edit { prefs ->
            prefs[keyPortalKey] = portalKey.trim()
            prefs[keyPortalLogin] = portalLogin.trim()
            prefs.remove(keyAuthRole)
            prefs.remove(keyAdminKey)
        }
    }

    suspend fun saveAdminSession(centerId: String, adminKey: String) {
        context.dataStore.edit { prefs ->
            prefs[keyAuthRole] = "ADMIN"
            prefs[keyActiveCenterId] = centerId.trim()
            prefs[keyAdminKey] = adminKey.trim()
            prefs.remove(keyPortalKey)
            prefs.remove(keyPortalLogin)
            prefs.remove(keyNotifPortalDigest)
        }
    }

    suspend fun saveTeacherSession(centerId: String, teacherUid: String = "") {
        context.dataStore.edit { prefs ->
            prefs[keyAuthRole] = "TEACHER"
            prefs[keyActiveCenterId] = centerId.trim()
            if (teacherUid.isNotBlank()) {
                prefs[keyAdminKey] = teacherUid.trim()
            } else {
                prefs.remove(keyAdminKey)
            }
            prefs.remove(keyPortalKey)
            prefs.remove(keyPortalLogin)
            prefs.remove(keyNotifPortalDigest)
        }
    }

    suspend fun saveSuperAdminSession(sessionHash: String) {
        context.dataStore.edit { prefs ->
            prefs[keyAuthRole] = "SUPER_ADMIN"
            prefs[keyActiveCenterId] = "super_admin_global"
            prefs[keyAdminKey] = sessionHash.trim()
            prefs.remove(keyPortalKey)
            prefs.remove(keyPortalLogin)
            prefs.remove(keyNotifPortalDigest)
        }
    }

    suspend fun clearParentPortalSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(keyPortalKey)
            prefs.remove(keyPortalLogin)
            prefs.remove(keyNotifPortalDigest)
        }
    }

    suspend fun clearAllRoleSessions() {
        context.dataStore.edit { prefs ->
            prefs.remove(keyAuthRole)
            prefs.remove(keyAdminKey)
            prefs.remove(keyPortalKey)
            prefs.remove(keyPortalLogin)
            prefs.remove(keyNotifPortalDigest)
        }
    }

    suspend fun saveNotificationSettings(settings: NotificationSettings) {
        context.dataStore.edit { prefs ->
            prefs[keyNotifEnabled] = settings.enabled
            prefs[keyNotifPayments] = settings.paymentsEnabled
            prefs[keyNotifHomework] = settings.homeworkEnabled
            prefs[keyNotifAttendance] = settings.attendanceEnabled
            prefs[keyNotifTests] = settings.testsEnabled
            prefs[keyNotifPortalLive] = settings.portalLiveAlertsEnabled
            prefs[keyUiTapSoundsEnabled] = settings.uiTapSoundsEnabled
            prefs[keyBackgroundSyncEnabled] = settings.backgroundSyncEnabled
        }
    }

    suspend fun updateLastSeenNotificationEpoch(epoch: Long) {
        context.dataStore.edit { prefs ->
            val current = prefs[keyNotifLastEpoch] ?: 0L
            if (epoch > current) {
                prefs[keyNotifLastEpoch] = epoch
            }
        }
    }

    suspend fun updateLastPortalDigest(digest: String) {
        context.dataStore.edit { prefs ->
            prefs[keyNotifPortalDigest] = digest
        }
    }
}
