package com.example.ui.screens

import com.example.ui.viewmodel.JournalLockUi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.FilterChip
import androidx.compose.runtime.key
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.security.PinLockScreen
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.TelegramConfig
import com.example.domain.model.NotificationRecord
import com.example.domain.model.NotificationType
import com.example.domain.update.AppUpdateChecker
import com.example.domain.update.AppUpdateInstaller
import com.example.domain.update.AppUpdateInfo
import com.example.notifications.LocalSoundEngine
import com.example.notifications.NotificationFormatter
import com.example.notifications.NotificationSettings
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ModernDangerButton
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.ModernToolbarButton
import com.example.ui.components.StatusPill
import com.example.ui.components.ToolbarButtonTone
import com.example.ui.components.sharePlainTextSafely
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.SessionData

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScreen(
    data: SessionData,
    notificationSettings: NotificationSettings,
    hasSystemPermission: Boolean,
    onRequestPermission: () -> Unit,
    onMarkRead: (NotificationRecord) -> Unit,
    onMarkAllRead: () -> Unit,
    onSendTelegram: (NotificationRecord) -> Unit,
    onGenerateDebtAlerts: () -> Unit,
    onSendDailySummary: () -> Unit,
    onSendTestNotification: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedFilterIndex by remember { mutableIntStateOf(0) }
    val filterLabels = listOf("Barchasi", "💳 To'lovlar", "📚 Ball & Vazifa", "📅 Davomat", "📝 Testlar")

    val filteredNotifications = remember(data.notifications, selectedFilterIndex) {
        when (selectedFilterIndex) {
            1 -> data.notifications.filter {
                val t = it.typeEnum()
                t == NotificationType.TOLOV_MUDDAT || t == NotificationType.QARZDORLIK
            }
            2 -> data.notifications.filter { it.typeEnum() == NotificationType.VAZIFA }
            3 -> data.notifications.filter { it.typeEnum() == NotificationType.DAVOMAT }
            4 -> data.notifications.filter { it.typeEnum() == NotificationType.TEST }
            else -> data.notifications
        }
    }
    val unreadCount = remember(data.notifications) { data.notifications.count { !it.read } }
    val testCount = remember(data.notifications) { data.notifications.count { it.typeEnum() == NotificationType.TEST } }
    val payCount = remember(data.notifications) {
        data.notifications.count {
            val t = it.typeEnum()
            t == NotificationType.TOLOV_MUDDAT || t == NotificationType.QARZDORLIK
        }
    }
    val gradeCount = remember(data.notifications) { data.notifications.count { it.typeEnum() == NotificationType.VAZIFA } }
    val attCount = remember(data.notifications) { data.notifications.count { it.typeEnum() == NotificationType.DAVOMAT } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!hasSystemPermission && notificationSettings.enabled) {
            item {
                CleanCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = WarningAmber
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Android bildirishnomalari ruxsat kutmoqda",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "To'lov, uy vazifasi va davomat xabarlari telefoningiz bildirishnoma paneliga ham kelishi uchun ruxsat bering.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        ModernToolbarButton(
                            text = "Ruxsat",
                            icon = Icons.Default.NotificationsActive,
                            tone = ToolbarButtonTone.PRIMARY,
                            onClick = onRequestPermission,
                            modifier = Modifier.testTag("grant_notifications_btn")
                        )
                    }
                }
            }
        }

        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Xabarnomalar markazi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "To'lov, uy vazifasi, davomat va test natijalari real vaqtda ilova hamda Android bildirishnomalariga yuboriladi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        text = if (unreadCount > 0) "$unreadCount yangi" else "Hammasi o'qilgan",
                        containerColor = if (unreadCount > 0) WarningContainer else SuccessContainer,
                        contentColor = if (unreadCount > 0) WarningAmber else SuccessGreen
                    )
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusPill("📝 Test: $testCount", PrimaryContainerBlue, PrimaryBlue)
                    StatusPill("💳 To'lov/Oylik: $payCount", WarningContainer, WarningAmber)
                    StatusPill("📚 Ball/Vazifa: $gradeCount", SuccessContainer, SuccessGreen)
                    StatusPill("📅 Davomat: $attCount", ErrorContainer, ErrorRed)
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModernToolbarButton(
                        text = "Qarz eslatmasi",
                        tone = ToolbarButtonTone.OUTLINED,
                        onClick = onGenerateDebtAlerts
                    )
                    ModernToolbarButton(
                        text = "Kunlik xulosa",
                        icon = Icons.Default.AutoAwesome,
                        tone = ToolbarButtonTone.TONAL,
                        onClick = onSendDailySummary
                    )
                    ModernToolbarButton(
                        text = "Sinov xabari",
                        icon = Icons.Default.NotificationsActive,
                        tone = ToolbarButtonTone.OUTLINED,
                        onClick = onSendTestNotification,
                        modifier = Modifier.testTag("send_test_notification_btn")
                    )
                    if (unreadCount > 0) {
                        ModernToolbarButton(
                            text = "Hammasini o'qildi",
                            icon = Icons.Default.DoneAll,
                            tone = ToolbarButtonTone.PRIMARY,
                            onClick = onMarkAllRead
                        )
                    }
                }
            }
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                filterLabels.forEachIndexed { idx, label ->
                    FilterChip(
                        selected = selectedFilterIndex == idx,
                        onClick = { selectedFilterIndex = idx },
                        label = { Text(label) },
                        modifier = Modifier.testTag("notif_filter_$idx")
                    )
                }
            }
        }

        if (filteredNotifications.isEmpty()) {
            item {
                EmptyStateCard(
                    title = if (data.notifications.isEmpty()) "Xabarlar yo'q" else "Bu bo'limda xabarlar yo'q",
                    subtitle = "Davomat, uy vazifasi, test yoki to'lov hodisalari sodir bo'lganda bu yerda hamda Android bildirishnomalarida paydo bo'ladi."
                )
            }
        } else {
            items(filteredNotifications, key = { it.id }) { notif ->
                val type = notif.typeEnum()
                val emoji = NotificationFormatter.emojiForType(type, notif.title, notif.message)
                val decoratedTitle = NotificationFormatter.decorateTitle(type, notif.title, notif.message)
                val accentColor = when (type) {
                    NotificationType.TEST -> SuccessGreen
                    NotificationType.TOLOV_MUDDAT -> PrimaryBlue
                    NotificationType.QARZDORLIK -> ErrorRed
                    NotificationType.VAZIFA -> Color(0xFF7C3AED)
                    NotificationType.DAVOMAT -> WarningAmber
                }
                val timeText = remember(notif.createdAtEpoch) {
                    if (notif.createdAtEpoch > 0L) {
                        SimpleDateFormat("dd.MM HH:mm", Locale.US).format(Date(notif.createdAtEpoch * 1000L))
                    } else ""
                }
                CleanCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = if (!notif.read) accentColor else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(accentColor.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(emoji, style = MaterialTheme.typography.titleMedium)
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                StatusPill(
                                    text = type.labelUz,
                                    containerColor = if (notif.read) PrimaryContainerBlue else WarningContainer,
                                    contentColor = if (notif.read) PrimaryBlue else WarningAmber
                                )
                                if (timeText.isNotBlank()) {
                                    Text(
                                        text = if (!notif.read) "● Yangi • $timeText" else timeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (!notif.read) accentColor else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        StatusPill(
                            text = if (notif.sentTelegram) "Telegram + Android" else "Ilova + Android",
                            containerColor = if (notif.sentTelegram) SuccessContainer else PrimaryContainerBlue,
                            contentColor = if (notif.sentTelegram) SuccessGreen else PrimaryBlue
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(decoratedTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(notif.message, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!notif.read) {
                            ModernToolbarButton(
                                text = "O'qildi",
                                icon = Icons.Default.MarkEmailRead,
                                tone = ToolbarButtonTone.TONAL,
                                onClick = { onMarkRead(notif) }
                            )
                        }
                        ModernToolbarButton(
                            text = "Ulashish",
                            icon = Icons.Default.Share,
                            tone = ToolbarButtonTone.OUTLINED,
                            onClick = {
                                val text = "$decoratedTitle\n\n${notif.message}"
                                val ok = sharePlainTextSafely(
                                    context = context,
                                    subject = decoratedTitle,
                                    chooserTitle = "Xabarni ulashish",
                                    text = text
                                )
                                if (!ok) {
                                    clipboardManager.setText(AnnotatedString(text))
                                }
                            }
                        )
                        ModernToolbarButton(
                            text = "Telegram",
                            icon = Icons.AutoMirrored.Filled.Send,
                            tone = ToolbarButtonTone.PRIMARY,
                            onClick = { onSendTelegram(notif) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    data: SessionData,
    telegramConfig: TelegramConfig,
    notificationSettings: NotificationSettings,
    hasSystemPermission: Boolean,
    isSyncing: Boolean = false,
    onUpdateNotificationSettings: ((NotificationSettings) -> NotificationSettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onSendTestNotification: () -> Unit,
    onSaveTelegram: (String, String) -> Unit,
    onForceOnlineSync: () -> Unit = {},
    availableUpdate: AppUpdateInfo? = null,
    isCheckingUpdate: Boolean = false,
    onCheckForUpdates: (String) -> Unit = {},
    onOpenAdminPanel: () -> Unit = {},
    onShowMessage: (String) -> Unit = {},
    journalLock: JournalLockUi = JournalLockUi(),
    onRefreshJournalLocks: () -> Unit = {},
    onSetJournalDateUnlocked: (String, Boolean, String) -> Unit = { _, _, _ -> },
    onDecideJournalRequest: (String, Boolean) -> Unit = { _, _ -> },
    pinEnabled: Boolean = false,
    onSetPin: (String) -> Unit = {},
    onClearPin: () -> Unit = {},
    verifyPin: (String) -> Boolean = { false },
    pinLockDelaySec: Int = 0,
    onSetPinLockDelay: (Int) -> Unit = {},
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val soundEngine = LocalSoundEngine.current
    val isAdmin = data.isAdmin
    val myTeacher = data.myTeacherRecord

    var botToken by remember(telegramConfig.botToken) { mutableStateOf(telegramConfig.botToken) }
    var chatId by remember(telegramConfig.chatId) { mutableStateOf(telegramConfig.chatId) }
    var expandedGuideIdx by remember { mutableIntStateOf(-1) }
    var pinMode by remember { mutableStateOf<PinSettingsMode?>(null) }
    var pendingPin by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Kirish PIN-kodi: ilova ochilganda 4 xonali PIN so'raladi
        item {
            CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                Text("🔐 Kirish PIN-kodi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = if (pinEnabled) {
                        "Yoqilgan: ilova ochilganda va fondan qaytganda 4 xonali PIN so'raladi."
                    } else {
                        "O'chiq. 4 xonali PIN o'rnatsangiz, ilova har ochilganda qulflanadi."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!pinEnabled) {
                        FilterChip(
                            selected = false,
                            onClick = { pinMode = PinSettingsMode.SET_NEW },
                            label = { Text("PIN-kod o'rnatish") }
                        )
                    } else {
                        FilterChip(
                            selected = false,
                            onClick = { pinMode = PinSettingsMode.CHANGE_VERIFY },
                            label = { Text("PIN o'zgartirish") }
                        )
                    }
                }
                if (pinEnabled) {
                    Spacer(Modifier.height(10.dp))
                    Text("Qulflash vaqti", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "Ilova fonda shu vaqtdan ko'proq tursa, PIN qayta so'raladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0 to "Darhol", 60 to "1 daqiqa", 300 to "5 daqiqa").forEach { (sec, label) ->
                            FilterChip(
                                selected = pinLockDelaySec == sec,
                                onClick = { onSetPinLockDelay(sec) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }
        // 1. Role & Profile Card (Admin vs Teacher cleanly separated)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = data.profile.displayName.ifBlank { if (isAdmin) "Administrator" else "O'qituvchi" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${data.center.name} • ID: ${data.center.id}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        text = if (isAdmin) "Administrator" else "O'qituvchi",
                        containerColor = if (isAdmin) PrimaryContainerBlue else SuccessContainer,
                        contentColor = if (isAdmin) PrimaryBlue else SuccessGreen
                    )
                }

                Spacer(Modifier.height(10.dp))
                if (isAdmin) {
                    JournalUnlockCard(
                        journalLock = journalLock,
                        onRefreshJournalLocks = onRefreshJournalLocks,
                        onSetJournalDateUnlocked = onSetJournalDateUnlocked,
                        onDecideJournalRequest = onDecideJournalRequest,
                        onShowMessage = onShowMessage
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Siz markaz administratorisiz. O'qituvchilar, guruhlar, baholash foizlari, moliya va avto-yangilanish sozlamalari Admin panelida joylashgan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    ModernPrimaryButton(
                        text = "Admin boshqaruv panelini ochish",
                        icon = Icons.Default.AdminPanelSettings,
                        onClick = onOpenAdminPanel,
                        modifier = Modifier.testTag("settings_open_admin_panel_btn")
                    )
                } else {
                    Text(
                        text = "Sizning joriy huquqlaringiz va biriktirilgan guruhlaringiz:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StatusPill(
                            text = if (myTeacher?.canManageStudents != false) "O'quvchilar: Ruxsat" else "O'quvchilar: Cheklangan",
                            containerColor = if (myTeacher?.canManageStudents != false) SuccessContainer else WarningContainer,
                            contentColor = if (myTeacher?.canManageStudents != false) SuccessGreen else WarningAmber
                        )
                        StatusPill(
                            text = if (myTeacher?.canManageTests != false) "Testlar & OMR: Ruxsat" else "Testlar: Cheklangan",
                            containerColor = if (myTeacher?.canManageTests != false) SuccessContainer else WarningContainer,
                            contentColor = if (myTeacher?.canManageTests != false) SuccessGreen else WarningAmber
                        )
                        StatusPill(
                            text = if (myTeacher?.canManagePayments == true) "To'lovlar: Ruxsat" else "To'lovlar: Faqat Admin",
                            containerColor = if (myTeacher?.canManagePayments == true) SuccessContainer else PrimaryContainerBlue,
                            contentColor = if (myTeacher?.canManagePayments == true) SuccessGreen else PrimaryBlue
                        )
                        if (myTeacher != null) {
                            StatusPill(
                                text = "Ulush: ${myTeacher.salaryPercent.toInt()}%",
                                containerColor = PrimaryContainerBlue,
                                contentColor = PrimaryBlue
                            )
                        }
                        StatusPill(
                            text = "Guruhlarim: ${data.groups.size} ta",
                            containerColor = PrimaryContainerBlue,
                            contentColor = PrimaryBlue
                        )
                    }
                }
            }
        }

        // 2. Sound Controls Card (UI tap sounds can be muted; notification sound is permanently locked ON)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VolumeUp, contentDescription = null, tint = PrimaryBlue)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Ovozlar va bildirishnoma qo'ng'irog'i",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Tugma bosish ovozlarini xohlasangiz o'chirishingiz mumkin. Muhim bildirishnomalar (ball, test, oylik) ovozi esa doim yoniq qoladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_ui_sound_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.TouchApp, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Tugma bosish ovozlari", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (notificationSettings.uiTapSoundsEnabled) "Yoqilgan (yoqimli takt ovoz)" else "O'chirilgan (faqat tugmalar jim)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Switch(
                        checked = notificationSettings.uiTapSoundsEnabled,
                        onCheckedChange = { checked ->
                            onUpdateNotificationSettings { it.copy(uiTapSoundsEnabled = checked) }
                            if (checked) soundEngine?.playTap(forcePreview = true)
                        },
                        modifier = Modifier.testTag("settings_ui_sound_switch")
                    )
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_notif_sound_locked_row"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Lock, contentDescription = "O'chirilmaydi", tint = SuccessGreen, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Column {
                            Text("Bildirishnoma ovozi", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Ball, test va oylik xabar qo'ng'irog'i doim yoniq",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        text = "Doim yoniq",
                        containerColor = SuccessContainer,
                        contentColor = SuccessGreen
                    )
                }

                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModernToolbarButton(
                        text = "Tugma ovozini sinash",
                        icon = Icons.Default.TouchApp,
                        tone = ToolbarButtonTone.OUTLINED,
                        onClick = { soundEngine?.playSuccess(forcePreview = true) },
                        modifier = Modifier.testTag("settings_test_ui_sound_btn")
                    )
                    ModernToolbarButton(
                        text = "Qo'ng'iroqni eshitish",
                        icon = Icons.Default.NotificationsActive,
                        tone = ToolbarButtonTone.PRIMARY,
                        onClick = { soundEngine?.playNotificationChime(urgent = false) },
                        modifier = Modifier.testTag("settings_test_notif_bell_btn")
                    )
                }
            }
        }

        // 3. Android System Notifications Settings
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ilova bildirishnomalari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    StatusPill(
                        text = when {
                            !hasSystemPermission -> "Ruxsat kerak"
                            notificationSettings.enabled -> "Faol"
                            else -> "O'chirilgan"
                        },
                        containerColor = if (hasSystemPermission && notificationSettings.enabled) SuccessContainer else WarningContainer,
                        contentColor = if (hasSystemPermission && notificationSettings.enabled) SuccessGreen else WarningAmber
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Qaysi turdagi xabarlar telefoningiz bildirishnoma paneliga kelishini tanlang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!hasSystemPermission) {
                    Spacer(Modifier.height(10.dp))
                    ModernPrimaryButton(
                        text = "Bildirishnomalarga ruxsat berish",
                        icon = Icons.Default.NotificationsActive,
                        onClick = onRequestNotificationPermission,
                        modifier = Modifier.testTag("settings_grant_notif_btn")
                    )
                }
                Spacer(Modifier.height(8.dp))
                NotificationToggleRow(
                    label = "Tizim bildirishnomalarini yoqish",
                    checked = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        if (checked && !hasSystemPermission) onRequestNotificationPermission()
                        onUpdateNotificationSettings { it.copy(enabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "To'lov va qarzdorlik eslatmalari",
                    checked = notificationSettings.paymentsEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(paymentsEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Uy vazifasi va tayyorgarlik xabarlari",
                    checked = notificationSettings.homeworkEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(homeworkEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Kunlik davomat ogohlantirishlari",
                    checked = notificationSettings.attendanceEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(attendanceEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Test natijalari va Rasch tahlili",
                    checked = notificationSettings.testsEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(testsEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Ota-ona kabineti jonli xabarlari",
                    checked = notificationSettings.portalLiveAlertsEnabled,
                    enabled = notificationSettings.enabled,
                    onCheckedChange = { checked ->
                        onUpdateNotificationSettings { it.copy(portalLiveAlertsEnabled = checked) }
                    }
                )
                NotificationToggleRow(
                    label = "Orqa fonda doimiy ishlash (tez xabarnomalar)",
                    checked = notificationSettings.backgroundSyncEnabled,
                    enabled = notificationSettings.enabled,
                    switchTestTag = "settings_background_sync_switch",
                    onCheckedChange = { checked ->
                        if (checked && !hasSystemPermission) onRequestNotificationPermission()
                        onUpdateNotificationSettings { it.copy(backgroundSyncEnabled = checked) }
                    }
                )
                Spacer(Modifier.height(10.dp))
                ModernSecondaryButton(
                    text = "Sinov bildirishnomasini yuborish",
                    icon = Icons.Default.NotificationsActive,
                    tonal = true,
                    onClick = onSendTestNotification,
                    modifier = Modifier.testTag("settings_test_notif_btn")
                )
            }
        }

        // 3. Telegram Integration (Admin only)
        if (isAdmin) {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Telegram xabarnoma boti", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Bot Token va Chat ID qurilmangizda mahalliy xavfsiz saqlanadi va kunlik hisobotlar yuborish uchun ishlatiladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = botToken,
                        onValueChange = { botToken = it },
                        label = { Text("Telegram Bot Token") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = chatId,
                        onValueChange = { chatId = it },
                        label = { Text("Telegram Chat ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    ModernPrimaryButton(
                        text = "Telegram sozlamalarini saqlash",
                        onClick = { onSaveTelegram(botToken, chatId) }
                    )
                }
            }
        }

        // 4. Online Cloud Status (Neon PostgreSQL + Render Web Portal)
        item {
            val renderPortalUrl = remember(data.center.renderPortalUrl) {
                val buildDefault = BuildConfig.RENDER_PORTAL_URL
                    .takeIf { it.isNotBlank() && it != "RENDER_PORTAL_URL_DEFAULT_VALUE" }
                    .orEmpty()
                data.center.renderPortalUrl.ifBlank { buildDefault }
            }
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CloudDone, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Onlayn bulut va Veb portal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    StatusPill(
                        text = "100% Onlayn",
                        containerColor = SuccessContainer,
                        contentColor = SuccessGreen
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Ma'lumotlar Neon PostgreSQL bulut bazasi bilan real vaqtda sinxronlanadi. Kompyuter brauzeri orqali ham Render veb portalidan foydalanishingiz mumkin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (renderPortalUrl.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Portal: $renderPortalUrl",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue
                    )
                }
                Spacer(Modifier.height(10.dp))
                ModernSecondaryButton(
                    text = if (isSyncing) "Bulut bilan sinxronlanmoqda..." else "Bulut bilan hozir sinxronlash",
                    icon = Icons.Default.Sync,
                    enabled = !isSyncing,
                    isLoading = isSyncing,
                    onClick = onForceOnlineSync,
                    modifier = Modifier.testTag("settings_force_online_sync_btn")
                )
                Spacer(Modifier.height(8.dp))
                ModernPrimaryButton(
                    text = "Kompyuter / Render veb portalini ochish",
                    icon = Icons.Default.Share,
                    onClick = {
                        if (AppUpdateChecker.isSafeHttpsUrl(renderPortalUrl)) {
                            if (!AppUpdateChecker.openUpdateInBrowser(context, renderPortalUrl)) {
                                clipboardManager.setText(AnnotatedString(renderPortalUrl))
                                onShowMessage("Havola nusxalandi: $renderPortalUrl")
                            }
                        } else {
                            onShowMessage("Render veb portal manzili hali sozlanmagan (Super Admin yoki sozlamalar orqali qo'shing).")
                        }
                    },
                    modifier = Modifier.testTag("settings_open_render_portal_btn")
                )
            }
        }

        // 5. App Version & Update Check (Clean check + download for all roles; config lives in Admin Panel)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                val hasUpdate = availableUpdate?.hasUpdate == true
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = PrimaryBlue)
                        Spacer(Modifier.width(8.dp))
                        Text("Ilova versiyasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    StatusPill(
                        text = if (hasUpdate) "Yangi versiya bor" else "v${BuildConfig.VERSION_NAME}",
                        containerColor = if (hasUpdate) WarningContainer else SuccessContainer,
                        contentColor = if (hasUpdate) WarningAmber else SuccessGreen
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Joriy versiya: v${BuildConfig.VERSION_NAME} (kod: ${BuildConfig.VERSION_CODE}). Yuqori paneldagi quyosh/oy belgisi orqali istalgan payt mavzuni o'zgartirishingiz mumkin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (hasUpdate && availableUpdate != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Yangi versiya: ${availableUpdate.latestVersionName}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                    Text(
                        text = availableUpdate.releaseNotes,
                        style = MaterialTheme.typography.bodySmall
                    )
                    Spacer(Modifier.height(10.dp))
                    ModernPrimaryButton(
                        text = "Yangilash (ilovaning o'zida)",
                        icon = Icons.Default.SystemUpdate,
                        onClick = {
                            if (!AppUpdateChecker.isSafeHttpsUrl(availableUpdate.downloadUrl)) {
                                onShowMessage("Yangilanish havolasi noto'g'ri.")
                            } else {
                                AppUpdateInstaller.startAppUpdate(context, availableUpdate.downloadUrl)
                            }
                        },
                        modifier = Modifier.testTag("settings_download_update_btn")
                    )
                }

                Spacer(Modifier.height(8.dp))
                ModernSecondaryButton(
                    text = if (isCheckingUpdate) "Tekshirilmoqda..." else "Yangilanishni tekshirish",
                    icon = Icons.Default.Refresh,
                    enabled = !isCheckingUpdate,
                    isLoading = isCheckingUpdate,
                    onClick = { onCheckForUpdates(data.center.githubUpdateRepo) },
                    modifier = Modifier.testTag("settings_check_update_btn")
                )
            }
        }

        // 6. Collapsible Accordion Help Guide
        item {
            val guideTopics = listOf(
                "1. Admin va O'qituvchi rollari" to "Administrator barcha o'qituvchilar, guruhlar, moliya, baholash foizlari va markaz xavfsizligini boshqaradi. O'qituvchi esa faqat o'ziga biriktirilgan guruhlar, dars jadvali, jurnal, test va vazifalar bilan ishlaydi.",
                "2. Excel kabi elektron jurnal" to "Jurnal bo'limida guruh va oyni tanlab har bir kun uchun davomat (K/X/CH/S) hamda bahoni (0–100) bitta katakchada kiriting. Bir bosishda barchani Keldi qilish va PDF/Excel ga yuklash mavjud.",
                "3. Testlar, OMR skaner va Rasch" to "Testni qo'lda yoki Excel/Word fayldan yuklang. Qog'oz test uchun OMR varaqasini PDF chiqaring, kamera orqali skanerlang va Rasch tahlilida o'quvchi darajasini ko'ring.",
                "4. Ota-ona va o'quvchi kabineti" to "O'quvchi qo'shilganda login va kirish kodi avtomatik yaratiladi. Ota-ona kabinetidan reyting, davomat, qarzdorlik va onlayn testlarni real vaqtda kuzatish mumkin."
            )
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Foydalanish yo'riqnomasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                guideTopics.forEachIndexed { idx, (title, body) ->
                    val expanded = expandedGuideIdx == idx
                    if (idx > 0) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedGuideIdx = if (expanded) -1 else idx }
                            .padding(vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Yopish" else "Ochish"
                        )
                    }
                    AnimatedVisibility(visible = expanded) {
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }
                }
            }
        }

        // 7. Sign Out
        item {
            ModernDangerButton(
                text = "Tizimdan chiqish",
                icon = Icons.AutoMirrored.Filled.Logout,
                onClick = onSignOut,
                modifier = Modifier.testTag("sign_out_button")
            )
        }
    }

    // PIN oqimlari: o'rnatish, o'zgartirish, o'chirish (klaviaturali ekran dialogda)
    pinMode?.let { mode ->
        Dialog(
            onDismissRequest = { pinMode = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            key(mode) {
                PinLockScreen(
                    title = when (mode) {
                        PinSettingsMode.SET_NEW, PinSettingsMode.CHANGE_NEW -> "Yangi PIN-kod kiriting"
                        PinSettingsMode.SET_CONFIRM, PinSettingsMode.CHANGE_CONFIRM -> "PIN-kodni tasdiqlang"
                        PinSettingsMode.CHANGE_VERIFY, PinSettingsMode.DISABLE_VERIFY -> "Joriy PIN-kodni kiriting"
                    },
                    subtitle = "4 ta raqam",
                    onCancel = { pinMode = null },
                    onComplete = { pin ->
                        when (mode) {
                            PinSettingsMode.SET_NEW, PinSettingsMode.CHANGE_NEW -> {
                                pendingPin = pin
                                pinMode = if (mode == PinSettingsMode.SET_NEW) PinSettingsMode.SET_CONFIRM else PinSettingsMode.CHANGE_CONFIRM
                                null
                            }
                            PinSettingsMode.SET_CONFIRM, PinSettingsMode.CHANGE_CONFIRM -> {
                                if (pin == pendingPin) {
                                    onSetPin(pin)
                                    pinMode = null
                                    onShowMessage("🔐 PIN-kod saqlandi")
                                    null
                                } else {
                                    pinMode = if (mode == PinSettingsMode.SET_CONFIRM) PinSettingsMode.SET_NEW else PinSettingsMode.CHANGE_NEW
                                    "PIN mos kelmadi, qaytadan kiriting"
                                }
                            }
                            PinSettingsMode.CHANGE_VERIFY -> {
                                if (verifyPin(pin)) {
                                    pinMode = PinSettingsMode.CHANGE_NEW
                                    null
                                } else {
                                    "Joriy PIN noto'g'ri"
                                }
                            }
                            PinSettingsMode.DISABLE_VERIFY -> {
                                if (verifyPin(pin)) {
                                    onClearPin()
                                    pinMode = null
                                    onShowMessage("PIN-kod o'chirildi")
                                    null
                                } else {
                                    "Joriy PIN noto'g'ri"
                                }
                            }
                        }
                    }
                )
            }
        }
    }
}

private enum class PinSettingsMode {
    SET_NEW, SET_CONFIRM, CHANGE_VERIFY, CHANGE_NEW, CHANGE_CONFIRM, DISABLE_VERIFY
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    switchTestTag: String? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = if (switchTestTag != null) Modifier.testTag(switchTestTag) else Modifier
        )
    }
}
