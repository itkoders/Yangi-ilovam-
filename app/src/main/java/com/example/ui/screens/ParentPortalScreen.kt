package com.example.ui.screens

import androidx.compose.foundation.border
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.example.data.remote.ChatIdentity
import com.example.data.remote.ChatRepository
import com.example.data.remote.TestBlockRepository
import com.example.data.remote.TestBlockPending
import com.example.data.remote.TestPdfRepository
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.AppThemeMode
import com.example.domain.model.AssessmentTest
import com.example.domain.model.NotificationType
import com.example.domain.model.ParentPortalSnapshot
import com.example.domain.model.PortalAvailableTest
import com.example.domain.model.QuestionType
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestWindowStatus
import com.example.notifications.LocalSoundEngine
import com.example.notifications.NotificationFormatter
import com.example.ui.components.CircularGoalGauge
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiTile
import com.example.ui.components.ModernDangerButton
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.ModernToolbarButton
import com.example.ui.components.ProgressSparklineChart
import com.example.ui.components.StatusPill
import com.example.ui.components.TalimTopBar
import com.example.ui.components.ToolbarButtonTone
import com.example.ui.components.WinterFrostBackdrop
import com.example.ui.components.formatSoum
import com.example.ui.components.sharePlainTextSafely
import com.example.R
import com.example.ui.components.WinterBottomBar
import com.example.ui.components.WinterNavItem
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnPrimaryContainerBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.TertiaryIndigo
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.adaptiveSuccessColor
import com.example.ui.theme.adaptiveWarningColor
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.util.Locale

private data class PortalTestEntry(
    val title: String,
    val mode: String,
    val correct: Long,
    val total: Long,
    val pct: Double,
    val theta: Double,
    val wrong: String
)

private data class PortalAttendanceEntry(
    val date: String,
    val status: String,
    val statusKey: String,
    val note: String
)

private data class PortalHomeworkEntry(
    val date: String,
    val title: String,
    val status: String,
    val statusKey: String,
    val score: Long,
    val comment: String
)

private data class PortalPaymentEntry(
    val date: String,
    val month: String,
    val amount: Double,
    val debt: Double,
    val type: String,
    val note: String
)

private data class PortalAlertEntry(
    val type: String,
    val title: String,
    val message: String
)

@Composable
fun ParentPortalHostScreen(
    portalKey: String = "",
    snapshot: ParentPortalSnapshot?,
    isLoading: Boolean,
    errorMessage: String?,
    isOnline: Boolean,
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onSelectThemeMode: ((AppThemeMode) -> Unit)? = null,
    availableTests: List<PortalAvailableTest> = emptyList(),
    isLoadingTests: Boolean = false,
    isSubmittingTest: Boolean = false,
    testErrorMessage: String? = null,
    onRefreshTests: () -> Unit = {},
    onSubmitPortalTest: suspend (AssessmentTest, List<String>, String) -> Result<TestAttempt> = { _, _, _ ->
        Result.failure(IllegalStateException("Test topshirish xizmati ulanmagan"))
    },
    hasNotificationPermission: Boolean = true,
    portalLiveAlertsEnabled: Boolean = true,
    uiTapSoundsEnabled: Boolean = true,
    initialTab: Int = 0,
    onRequestNotificationPermission: () -> Unit = {},
    onTogglePortalLiveAlerts: (Boolean) -> Unit = {},
    onToggleUiTapSounds: (Boolean) -> Unit = {},
    onSendTestPortalNotification: () -> Unit = {},
    onExitPortal: () -> Unit,
    onRetry: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val soundEngine = LocalSoundEngine.current
    val snackbarHostState = remember { SnackbarHostState() }
    var activePortalTest by remember { mutableStateOf<AssessmentTest?>(null) }
    var testBlockNotice by remember { mutableStateOf<String?>(null) }
    val blockContext = LocalContext.current
    testBlockNotice?.let { notice ->
        AlertDialog(
            onDismissRequest = { testBlockNotice = null },
            title = { Text("Test bloklandi") },
            text = { Text(notice) },
            confirmButton = { TextButton(onClick = { testBlockNotice = null }) { Text("Tushunarli") } }
        )
    }
    var reviewPair by remember { mutableStateOf<Pair<AssessmentTest, TestAttempt>?>(null) }

    if (activePortalTest != null) {
        BackHandler(enabled = !isSubmittingTest) {
            activePortalTest = null
        }
    }

    WinterFrostBackdrop(showSnow = true) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TalimTopBar(
                    title = if (activePortalTest != null) {
                        "Onlayn test: ${activePortalTest!!.title}"
                    } else {
                        "Ota-ona va O'quvchi kabineti"
                    },
                    isOnline = isOnline,
                    onBack = if (activePortalTest != null && !isSubmittingTest) {
                        { activePortalTest = null }
                    } else null,
                    onSyncClick = if (activePortalTest == null && snapshot != null) {
                        {
                            onRetry()
                            onRefreshTests()
                        }
                    } else null,
                    isSyncing = isLoadingTests,
                    themeMode = themeMode,
                    onSelectThemeMode = onSelectThemeMode,
                    actions = {
                        if (activePortalTest == null) {
                            IconButton(
                                onClick = onExitPortal,
                                modifier = Modifier.testTag("portal_exit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Kabinetdan chiqish"
                                )
                            }
                        }
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                when {
                    isLoading && snapshot == null -> {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                CircularProgressIndicator()
                                Spacer(Modifier.height(10.dp))
                                Text("O'quvchi kabineti yuklanmoqda...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }

                    snapshot == null -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Kabinet ma'lumotlari topilmadi",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = errorMessage ?: "Kirish kodi yangilangan yoki markaz tomonidan vaqtincha yopilgan bo'lishi mumkin.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    ModernSecondaryButton(
                                        text = "Qayta yuklash",
                                        icon = Icons.Default.Refresh,
                                        onClick = onRetry,
                                        modifier = Modifier.weight(1f)
                                    )
                                    ModernDangerButton(
                                        text = "Chiqish",
                                        icon = Icons.AutoMirrored.Filled.Logout,
                                        onClick = onExitPortal,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    !snapshot.parentPortalEnabled -> {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "Kabinet vaqtincha o'chirilgan",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "${snapshot.centerName} ma'muriyati tomonidan ota-ona kabineti vaqtincha to'xtatilgan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(14.dp))
                                ModernPrimaryButton(
                                    text = "Kirish sahifasiga qaytish",
                                    onClick = onExitPortal
                                )
                            }
                        }
                    }

                    activePortalTest != null -> {
                        val runningTest = activePortalTest!!
                        PortalOnlineTestRunner(
                            test = runningTest,
                            studentName = snapshot.studentName,
                            isSubmitting = isSubmittingTest,
                            onCancel = { activePortalTest = null },
                            portalKey = portalKey,
                            onLeftApp = {
                                // Test vaqtida ilova fonga o'tdi: serverda blok yoziladi, o'quvchiga sabab ko'rsatiladi
                                activePortalTest = null
                                scope.launch {
                                    val st = TestBlockRepository.reportLeftApp(portalKey, runningTest.id).getOrNull()
                                    if (st != null) TestBlockPending.clear(blockContext, portalKey, runningTest.id)
                                    val message = st?.message?.ifBlank { null }
                                        ?: "Siz testni topshirish vaqtida ilovadan chiqqansiz, shu sababli bu testdan bloklandingiz."
                                    val reason = st?.reason?.ifBlank { null } ?: "Test vaqtida ilovadan chiqildi."
                                    testBlockNotice = "$message\n\nSabab: $reason"
                                }
                            },
                            onSubmit = { attemptKey, answers ->
                                scope.launch {
                                    val res = onSubmitPortalTest(runningTest, answers, attemptKey)
                                    res.onSuccess { attempt ->
                                        soundEngine?.playSuccess()
                                        activePortalTest = null
                                        reviewPair = runningTest to attempt
                                        onRefreshTests()
                                        onRetry()
                                    }.onFailure { err ->
                                        snackbarHostState.showSnackbar(
                                            err.localizedMessage ?: "Test natijasini saqlashda xatolik yuz berdi."
                                        )
                                    }
                                }
                            }
                        )
                    }

                    else -> {
                        ParentPortalContent(
                            snapshot = snapshot,
                            portalKey = portalKey,
                            isPreviewMode = false,
                            availableTests = availableTests,
                            isLoadingTests = isLoadingTests,
                            testErrorMessage = testErrorMessage,
                            onRefreshTests = onRefreshTests,
                            onStartPortalTest = { test ->
                                scope.launch {
                                    // Avval kutilayotgan (serverga yetmagan) bloklarni yuboramiz
                                    TestBlockRepository.flushPending(blockContext, portalKey)
                                    val st = TestBlockRepository.fetchStudentBlock(portalKey, test.id).getOrNull()
                                    if (st != null && st.blocked) {
                                        testBlockNotice = "${st.message}\n\nSabab: ${st.reason}"
                                    } else {
                                        activePortalTest = test
                                    }
                                }
                            },
                            hasNotificationPermission = hasNotificationPermission,
                            portalLiveAlertsEnabled = portalLiveAlertsEnabled,
                            uiTapSoundsEnabled = uiTapSoundsEnabled,
                            initialTab = initialTab,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onTogglePortalLiveAlerts = onTogglePortalLiveAlerts,
                            onToggleUiTapSounds = onToggleUiTapSounds,
                            onSendTestPortalNotification = onSendTestPortalNotification,
                            onExitPortal = onExitPortal,
                            onShowMessage = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            }
                        )
                    }
                }
            }
        }
    }

    reviewPair?.let { (test, attempt) ->
        PortalTestResultReviewDialog(
            test = test,
            attempt = attempt,
            onDismiss = { reviewPair = null }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentPortalContent(
    portalKey: String = "",
    snapshot: ParentPortalSnapshot,
    isPreviewMode: Boolean = false,
    availableTests: List<PortalAvailableTest> = emptyList(),
    isLoadingTests: Boolean = false,
    testErrorMessage: String? = null,
    onRefreshTests: () -> Unit = {},
    onStartPortalTest: (AssessmentTest) -> Unit = {},
    hasNotificationPermission: Boolean = true,
    portalLiveAlertsEnabled: Boolean = true,
    uiTapSoundsEnabled: Boolean = true,
    initialTab: Int = 0,
    onRequestNotificationPermission: () -> Unit = {},
    onTogglePortalLiveAlerts: (Boolean) -> Unit = {},
    onToggleUiTapSounds: (Boolean) -> Unit = {},
    onSendTestPortalNotification: () -> Unit = {},
    onExitPortal: (() -> Unit)? = null,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val soundEngine = LocalSoundEngine.current
    val clipboardManager = LocalClipboardManager.current
    var selectedTab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 6)) }
    // Navigatsiya: 0=Bosh sahifa, 1=Testlar, 2=Natijalar, 3=To'lovlar, 4=Xabarlar (faqat bildirishnomalar), 5=Chat
    val legacyTab = when (selectedTab) {
        0 -> 2
        1 -> 0
        2 -> 1
        3 -> 3
        4 -> 4
        else -> -1
    }
    val pendingTests = remember(availableTests) { availableTests.filter { it.latestAttempt == null } }
    val completedTests = remember(availableTests) { availableTests.filter { it.latestAttempt != null } }

    val tabs = listOf(
        if (pendingTests.isNotEmpty()) "Onlayn testlar (${pendingTests.size})" else "Onlayn testlar",
        "Natijalar & Rasch",
        "Davomat & Vazifa",
        "To'lovlar",
        "Xabarlar"
    )

    val testEntries = remember(snapshot.recentTestsJson) { parsePortalTests(snapshot.recentTestsJson) }
    val attendanceEntries = remember(snapshot.recentAttendanceJson) { parsePortalAttendance(snapshot.recentAttendanceJson) }
    val homeworkEntries = remember(snapshot.recentHomeworkJson) { parsePortalHomework(snapshot.recentHomeworkJson) }
    val paymentEntries = remember(snapshot.recentPaymentsJson) { parsePortalPayments(snapshot.recentPaymentsJson) }
    val alertEntries = remember(snapshot.recentAlertsJson) { parsePortalAlerts(snapshot.recentAlertsJson) }
    val recommendations = remember(snapshot) { buildParentRecommendations(snapshot) }

    var reviewingAttemptPair by remember { mutableStateOf<Pair<AssessmentTest, TestAttempt>?>(null) }
    var nowEpochSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowEpochSec = System.currentTimeMillis() / 1000L
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
    if (!isPreviewMode && portalKey.isNotBlank() && selectedTab != 5) {
        SupportStrip(
            accent = Color(0xFF0D9488),
            onClick = {
                SupportChatBus.pending = true
                selectedTab = 5
            }
        )
    }
    LazyColumn(
        modifier = Modifier
            .weight(1f)
            .testTag("parent_portal_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Nastroyka tabi: telefon bildirishnomalari va ovoz sozlamalari
        if (selectedTab == 6) {
            if (portalKey.isNotBlank() && !isPreviewMode) {
                item { PushPreferencesCard(portalKey = portalKey) }
            }
                if (!isPreviewMode) {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Telefon bildirishnomalari",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "To'lov, ball, uy vazifasi va test natijalari ilova bildirishnomalariga ham keladi.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = portalLiveAlertsEnabled,
                                    onCheckedChange = { checked ->
                                        if (checked && !hasNotificationPermission) {
                                            onRequestNotificationPermission()
                                        }
                                        onTogglePortalLiveAlerts(checked)
                                    }
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.TouchApp, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tugma bosish ovozlari", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                                Switch(
                                    checked = uiTapSoundsEnabled,
                                    onCheckedChange = { enabled ->
                                        onToggleUiTapSounds(enabled)
                                        if (enabled) soundEngine?.playTap(forcePreview = true)
                                    },
                                    modifier = Modifier.testTag("portal_ui_sound_switch")
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth().testTag("portal_notif_sound_locked"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Lock, contentDescription = "O'chirilmaydi", tint = SuccessGreen, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Bildirishnoma ovozi", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                }
                                StatusPill("Doim yoniq", SuccessContainer, SuccessGreen)
                            }
                            Spacer(Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!hasNotificationPermission) {
                                    ModernToolbarButton(
                                        text = "Ruxsat berish",
                                        icon = Icons.Default.NotificationsActive,
                                        tone = ToolbarButtonTone.PRIMARY,
                                        onClick = onRequestNotificationPermission
                                    )
                                }
                                ModernToolbarButton(
                                    text = "Sinov xabari",
                                    icon = Icons.Default.NotificationsActive,
                                    tone = ToolbarButtonTone.TONAL,
                                    onClick = onSendTestPortalNotification
                                )
                            }
                        }
                    }
                }
        }
        if (selectedTab == 5 && portalKey.isNotBlank()) {
            item {
                ChatHomeScreen(
                    identity = ChatIdentity(portalKey = portalKey),
                    isStaff = false,
                    modifier = Modifier.height(560.dp)
                )
            }
        }
        if (selectedTab == 0) {
        // 1. Hero Student Card with Gauge & Achievement Badge
        item {
            val badgeText = when {
                snapshot.overallRatingScore >= 85.0 -> "Oltin daraja"
                snapshot.overallRatingScore >= 70.0 -> "Faol o'quvchi"
                else -> "Rivojlanmoqda"
            }
            val (badgeBg, badgeFg) = when {
                snapshot.overallRatingScore >= 85.0 -> SuccessContainer to SuccessGreen
                snapshot.overallRatingScore >= 70.0 -> PrimaryContainerBlue to PrimaryBlue
                else -> WarningContainer to WarningAmber
            }
            CleanCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = PrimaryBlue
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusPill(
                        text = if (isPreviewMode) "Kabinet ko'rinishi (Ustoz)" else snapshot.centerName,
                        containerColor = PrimaryContainerBlue,
                        contentColor = PrimaryBlue
                    )
                    StatusPill(
                        text = badgeText,
                        containerColor = badgeBg,
                        contentColor = badgeFg
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PrimaryContainerBlue,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Person, contentDescription = null, tint = PrimaryBlue)
                                }
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = snapshot.studentName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${snapshot.groupName} • ${snapshot.subject}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.School,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Ustoz: ${snapshot.teacherName.ifBlank { "Belgilanmagan" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (snapshot.teacherVerified) {
                                Spacer(Modifier.width(4.dp))
                                com.example.ui.components.VerifiedBadge(size = 14.dp)
                            }
                        }
                        Text(
                            text = "@${snapshot.portalLogin}" +
                                if (snapshot.enrolledDate.isNotBlank()) " • ${snapshot.enrolledDate}" else "",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    CircularGoalGauge(
                        progress = (snapshot.overallRatingScore / 100.0).toFloat(),
                        valueText = String.format(Locale.US, "%.0f", snapshot.overallRatingScore),
                        label = "Bugun",
                        accentColor = PrimaryBlue,
                        modifier = Modifier.size(82.dp)
                    )
                }
                Spacer(Modifier.height(12.dp))
                TodayResultsCard(snapshot)
                Spacer(Modifier.height(12.dp))
                ParentRankingBlock(snapshot)
                Spacer(Modifier.height(12.dp))
                ModernSecondaryButton(
                    text = "Natijalar kartasini ulashish",
                    icon = Icons.Default.Share,
                    tonal = true,
                    onClick = {
                        val summary = buildString {
                            appendLine("TA'LIM NAZORATI — O'quvchi natijalari")
                            appendLine("Markaz: ${snapshot.centerName}")
                            appendLine("O'quvchi: ${snapshot.studentName} (${snapshot.groupName})")
                            appendLine("Bugungi natijalar (${snapshot.todayDate.ifBlank { "bugun" }}, 00:00 dan): reyting ${String.format(Locale.US, "%.1f", snapshot.overallRatingScore)} / 100 ($badgeText)")
                            appendLine("O'rtacha test: ${String.format(Locale.US, "%.1f%%", snapshot.averageTestPercent)} | Daraja: ${snapshot.raschLevelUz}")
                            appendLine("Davomat: ${String.format(Locale.US, "%.0f%%", snapshot.attendancePercent)} | Vazifa: ${String.format(Locale.US, "%.0f%%", snapshot.homeworkCompletionPercent)}")
                        }
                        val ok = sharePlainTextSafely(
                            context = context,
                            subject = "${snapshot.studentName} — natijalar kartasi",
                            chooserTitle = "Natijalarni ulashish",
                            text = summary
                        )
                        if (!ok) {
                            clipboardManager.setText(AnnotatedString(summary))
                            onShowMessage("Natijalar buferga nusxalandi.")
                        }
                    },
                    modifier = Modifier.testTag("portal_share_summary_button")
                )
            }
        }

        // 2. 4 KPI Cards
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiTile(
                    label = "O'rtacha test",
                    value = String.format(Locale.US, "%.1f%%", snapshot.averageTestPercent),
                    icon = Icons.Default.Quiz,
                    accentColor = PrimaryBlue,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = "Oylik davomat",
                    value = String.format(Locale.US, "%.0f%%", snapshot.attendancePercent),
                    icon = Icons.Default.EventAvailable,
                    accentColor = SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiTile(
                    label = "Uy vazifalari",
                    value = String.format(Locale.US, "%.0f%%", snapshot.homeworkCompletionPercent),
                    icon = Icons.Default.AssignmentTurnedIn,
                    accentColor = TertiaryIndigo,
                    modifier = Modifier.weight(1f)
                )
                KpiTile(
                    label = if (snapshot.currentMonthDebt > 0) "Joriy qarzdorlik" else "To'lov holati",
                    value = if (snapshot.currentMonthDebt > 0) formatSoum(snapshot.currentMonthDebt) else "To'langan",
                    icon = Icons.Default.Payments,
                    accentColor = if (snapshot.currentMonthDebt > 0) ErrorRed else SuccessGreen,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 3. Aqlli tavsiyalar (Smart Parent Insights)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Ota-ona uchun aqlli tavsiyalar",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.height(8.dp))
                recommendations.forEach { (title, isAlert) ->
                    Row(
                        modifier = Modifier.padding(vertical = 3.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = if (isAlert) "• " else "✓ ",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isAlert) adaptiveWarningColor() else adaptiveSuccessColor(),
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 4. Progress Chart
        if (snapshot.testScoresHistory.isNotEmpty()) {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "O'zlashtirish dinamikasi",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    ProgressSparklineChart(values = snapshot.testScoresHistory)
                }
            }
        }

        }

        // 6. Selected Tab Content (Chat tabida bu bo'lim chizilmaydi: chat va bildirishnomalar alohida)
        if (selectedTab != 5) when (legacyTab) {
            0 -> {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mavjud onlayn testlar (${availableTests.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (!isPreviewMode) {
                            ModernToolbarButton(
                                text = "Yangilash",
                                icon = Icons.Default.Refresh,
                                tone = ToolbarButtonTone.OUTLINED,
                                enabled = !isLoadingTests,
                                isLoading = isLoadingTests,
                                onClick = onRefreshTests,
                                modifier = Modifier.testTag("portal_refresh_tests_button")
                            )
                        }
                    }
                }

                if (!testErrorMessage.isNullOrBlank()) {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = ErrorRed) {
                            Text(
                                text = testErrorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = ErrorRed
                            )
                        }
                    }
                }

                if (isLoadingTests && availableTests.isEmpty()) {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text("Onlayn testlar yuklanmoqda...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                } else if (availableTests.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Hozircha faol testlar yo'q",
                            subtitle = "Ustoz guruhingiz uchun yangi onlayn test yaratganda, bu yerda darhol ko'rinadi."
                        )
                    }
                } else {
                    if (pendingTests.isNotEmpty()) {
                        item {
                            Text(
                                text = "Ishlanishi kutilayotgan testlar (${pendingTests.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(pendingTests, key = { "pending_${it.test.id}" }) { item ->
                            val t = item.test
                            val windowStatus = t.windowStatusAt(nowEpochSec)
                            val isOpenNow = windowStatus == TestWindowStatus.OPEN
                            CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${t.subject} • ${t.questions.size} savol • ${t.durationMinutes} daqiqa",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = t.formatScheduleSummaryUz(nowEpochSec),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = when (windowStatus) {
                                                TestWindowStatus.OPEN -> adaptiveSuccessColor()
                                                TestWindowStatus.UPCOMING -> WarningAmber
                                                TestWindowStatus.EXPIRED -> ErrorRed
                                            }
                                        )
                                    }
                                    when {
                                        !t.isTimeLimited() -> StatusPill("Doimiy", PrimaryContainerBlue, PrimaryBlue)
                                        windowStatus == TestWindowStatus.OPEN -> StatusPill("Hozir ochiq", SuccessContainer, SuccessGreen)
                                        windowStatus == TestWindowStatus.UPCOMING -> StatusPill("Kutilmoqda", WarningContainer, WarningAmber)
                                        else -> StatusPill("Tugagan", ErrorContainer, ErrorRed)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                ModernPrimaryButton(
                                    text = when {
                                        isOpenNow || isPreviewMode -> "Testni boshlash"
                                        windowStatus == TestWindowStatus.UPCOMING -> "Hali boshlanmagan"
                                        else -> "Muddati tugagan"
                                    },
                                    icon = Icons.Default.PlayArrow,
                                    enabled = isPreviewMode || isOpenNow,
                                    onClick = {
                                        if (isPreviewMode) {
                                            onShowMessage("Ustoz ko'rinishi: o'quvchi o'z kabinetidan ushbu testni topshira oladi.")
                                        } else {
                                            onStartPortalTest(t)
                                        }
                                    },
                                    modifier = Modifier.testTag("portal_start_test_${t.id}")
                                )
                            }
                        }
                    }

                    if (completedTests.isNotEmpty()) {
                        item {
                            Text(
                                text = "Topshirilgan testlar (${completedTests.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = adaptiveSuccessColor()
                            )
                        }
                        items(completedTests, key = { "done_${it.test.id}" }) { item ->
                            val t = item.test
                            val att = item.latestAttempt!!
                            val windowStatus = t.windowStatusAt(nowEpochSec)
                            val isOpenNow = windowStatus == TestWindowStatus.OPEN
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(t.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${t.subject} • To'g'ri: ${att.correctCount}/${att.correctCount + att.wrongCount}",
                                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = t.formatScheduleSummaryUz(nowEpochSec),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    StatusPill(
                                        text = String.format(Locale.US, "%.1f%%", att.percentage),
                                        containerColor = if (att.percentage >= 70.0) SuccessContainer else WarningContainer,
                                        contentColor = if (att.percentage >= 70.0) SuccessGreen else WarningAmber
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ModernToolbarButton(
                                        text = "Xatolarni ko'rish",
                                        icon = Icons.Default.Visibility,
                                        tone = ToolbarButtonTone.OUTLINED,
                                        onClick = { reviewingAttemptPair = t to att },
                                        modifier = Modifier.testTag("portal_review_test_${t.id}")
                                    )
                                    ModernToolbarButton(
                                        text = when {
                                            isOpenNow || isPreviewMode -> "Qayta ishlash"
                                            windowStatus == TestWindowStatus.UPCOMING -> "Hali boshlanmagan"
                                            else -> "Muddati tugagan"
                                        },
                                        icon = Icons.Default.Refresh,
                                        tone = ToolbarButtonTone.PRIMARY,
                                        enabled = isPreviewMode || isOpenNow,
                                        onClick = {
                                            if (isPreviewMode) {
                                                onShowMessage("Ustoz ko'rinishi: qayta topshirish o'quvchi kabinetidan bajariladi.")
                                            } else {
                                                onStartPortalTest(t)
                                            }
                                        },
                                        modifier = Modifier.testTag("portal_retake_test_${t.id}")
                                    )
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text("Rasch 1PL IRT bilim ko'rsatkichi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = if (snapshot.hasRaschTheta) String.format(Locale.US, "Theta: %.2f logit", snapshot.raschTheta) else "Theta: Hali hisoblanmagan",
                                    style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tayyorgarlik darajasi: ${String.format(Locale.US, "%.0f/100", snapshot.averageReadinessScore)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = snapshot.raschLevelUz.ifBlank { "Baholanmoqda" },
                                containerColor = PrimaryContainerBlue,
                                contentColor = PrimaryBlue
                            )
                        }
                    }
                }
                if (testEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Test natijalari hali yo'q",
                            subtitle = "Farzandingiz test topshirganda natijalar bu yerda avtomatik ko'rinadi."
                        )
                    }
                } else {
                    items(testEntries) { item ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    text = String.format(Locale.US, "%.1f%%", item.pct),
                                    containerColor = if (item.pct >= 70.0) SuccessContainer else WarningContainer,
                                    contentColor = if (item.pct >= 70.0) SuccessGreen else WarningAmber
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${item.mode} • To'g'ri: ${item.correct}/${item.total} • Rasch Theta: ${String.format(Locale.US, "%.2f", item.theta)}",
                                style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (item.wrong.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Xato qilingan savollar: ${item.wrong}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Barcha savollar to'g'ri ishlangan!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = adaptiveSuccessColor()
                                )
                            }
                        }
                    }
                }
            }

            2 -> {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Davomat statistikasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Keldi: ${snapshot.presentCount}  •  Kechikdi: ${snapshot.lateCount}  •  Kelmadi: ${snapshot.absentCount}  •  Sababli: ${snapshot.excusedCount}",
                            style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle)
                        )
                        if (attendanceEntries.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            attendanceEntries.take(8).forEach { att ->
                                val statusColor = when (att.statusKey) {
                                    "KELDI" -> adaptiveSuccessColor()
                                    "KELMADI" -> MaterialTheme.colorScheme.error
                                    "KECHIKDI" -> adaptiveWarningColor()
                                    else -> MaterialTheme.colorScheme.primary
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(att.date, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = if (att.note.isNotBlank()) "${att.status} (${att.note})" else att.status,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = statusColor
                                    )
                                }
                            }
                        }
                    }
                }
                if (homeworkEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Uy vazifalari yozuvi yo'q",
                            subtitle = "O'qituvchi vazifa baholaganda bu yerda ko'rinadi."
                        )
                    }
                } else {
                    items(homeworkEntries) { hw ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hw.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(hw.date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(
                                    text = "${hw.status} (${hw.score}/100)",
                                    containerColor = if (hw.statusKey == "BAJARILDI") SuccessContainer else WarningContainer,
                                    contentColor = if (hw.statusKey == "BAJARILDI") SuccessGreen else WarningAmber
                                )
                            }
                            if (hw.comment.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "O'qituvchi izohi: ${hw.comment}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            3 -> {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Joriy oylik hisob-kitob", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Belgilangan oylik to'lov: ${formatSoum(snapshot.currentMonthDue)}", style = MaterialTheme.typography.bodyMedium)
                        Text("To'langan summa: ${formatSoum(snapshot.currentMonthPaid)}", style = MaterialTheme.typography.bodyMedium, color = adaptiveSuccessColor())
                        Text(
                            text = "Qolgan qarzdorlik: ${formatSoum(snapshot.currentMonthDebt)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (snapshot.currentMonthDebt > 0) MaterialTheme.colorScheme.error else adaptiveSuccessColor()
                        )
                    }
                }
                if (paymentEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "To'lovlar tarixi bo'sh",
                            subtitle = "To'lov qabul qilinganda kvitansiya tafsilotlari bu yerda chiqadi."
                        )
                    }
                } else {
                    items(paymentEntries) { p ->
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(formatSoum(p.amount), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, color = adaptiveSuccessColor())
                                    Text("${p.date} • Oy: ${p.month}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                StatusPill(p.type, PrimaryContainerBlue, PrimaryBlue)
                            }
                            if (p.note.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(p.note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            else -> {
                if (alertEntries.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "Yangi xabarlar yo'q",
                            subtitle = "Davomat, test natijasi, ball va to'lov eslatmalari shu yerda ko'rinadi."
                        )
                    }
                } else {
                    items(alertEntries) { alert ->
                        val guessedType = remember(alert.type, alert.title, alert.message) {
                            val combined = "${alert.type} ${alert.title} ${alert.message}".lowercase(Locale.ROOT)
                            when {
                                "qarz" in combined -> NotificationType.QARZDORLIK
                                "to'lov" in combined || "tolov" in combined || "oylik" in combined -> NotificationType.TOLOV_MUDDAT
                                "vazifa" in combined || "baho" in combined || "ball" in combined -> NotificationType.VAZIFA
                                "davomat" in combined || "kelmadi" in combined || "kechik" in combined -> NotificationType.DAVOMAT
                                else -> NotificationType.TEST
                            }
                        }
                        val emoji = NotificationFormatter.emojiForType(guessedType, alert.title, alert.message)
                        val title = NotificationFormatter.decorateTitle(guessedType, alert.title, alert.message)
                        val accentColor = when (guessedType) {
                            NotificationType.TEST -> SuccessGreen
                            NotificationType.TOLOV_MUDDAT -> PrimaryBlue
                            NotificationType.QARZDORLIK -> ErrorRed
                            NotificationType.VAZIFA -> TertiaryIndigo
                            NotificationType.DAVOMAT -> WarningAmber
                        }
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = accentColor) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(accentColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(emoji, style = MaterialTheme.typography.titleMedium)
                                }
                                Spacer(Modifier.width(8.dp))
                                StatusPill(alert.type, PrimaryContainerBlue, PrimaryBlue)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(alert.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        if (onExitPortal != null && !isPreviewMode) {
            item {
                Spacer(Modifier.height(4.dp))
                ModernDangerButton(
                    text = "Kabinetdan chiqish",
                    icon = Icons.AutoMirrored.Filled.Logout,
                    onClick = onExitPortal
                )
            }
        }
    }

    WinterBottomBar(
        items = listOf(
            WinterNavItem("Bosh sahifa", R.drawable.nav_icon_home, selectedTab == 0, 0) { selectedTab = 0 },
            WinterNavItem("Testlar", R.drawable.nav_icon_trophy, selectedTab == 1, 0) { selectedTab = 1 },
            WinterNavItem("Natijalar", R.drawable.nav_icon_chart, selectedTab == 2, 0) { selectedTab = 2 },
            WinterNavItem("To'lovlar", R.drawable.nav_icon_coins, selectedTab == 3, 0) { selectedTab = 3 },
            WinterNavItem("Xabarlar", R.drawable.nav_icon_bell, selectedTab == 4, alertEntries.size) { selectedTab = 4 },
            WinterNavItem("Chat", R.drawable.nav_icon_chat, selectedTab == 5, 0) { selectedTab = 5 },
            WinterNavItem("Nastroyka", R.drawable.nav_icon_settings, selectedTab == 6, 0) { selectedTab = 6 }
        )
    )
    }

    reviewingAttemptPair?.let { (test, attempt) ->
        PortalTestResultReviewDialog(
            test = test,
            attempt = attempt,
            onDismiss = { reviewingAttemptPair = null }
        )
    }
}

@Composable
private fun PortalOnlineTestRunner(
    test: AssessmentTest,
    studentName: String,
    isSubmitting: Boolean,
    onCancel: () -> Unit,
    onLeftApp: () -> Unit = {},
    portalKey: String = "",
    onSubmit: (attemptKey: String, answers: List<String>) -> Unit
) {
    val questions = remember(test.id) { test.questions.sortedBy { it.index } }
    val attemptKey = remember(test.id, studentName) { MainViewModel.newAttemptKey() }
    val selectedAnswers = remember(test.id) { mutableStateMapOf<Int, String>() }
    var remainingSeconds by remember(test.id) { mutableIntStateOf(test.effectiveDurationSeconds()) }
    var submitted by remember { mutableStateOf(false) }
    var showConfirmUnanswered by remember { mutableStateOf(false) }
    var focusedQuestionIdx by remember { mutableIntStateOf(0) }

    // Ilova fonga o'tsa (ON_STOP) va test hali topshirilmagan bo'lsa: bloklash
    val lifecycleOwner = LocalLifecycleOwner.current
    val runnerContext = LocalContext.current
    val currentOnLeftApp by rememberUpdatedState(onLeftApp)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !submitted) {
                // Belgi telefonda darhol yoziladi, server so'rovi uzilsa ham keyingi ochilishda yuboriladi
                TestBlockPending.mark(runnerContext, portalKey, test.id)
                currentOnLeftApp()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(test.id, submitted) {
        while (remainingSeconds > 0 && !submitted) {
            delay(1000L)
            remainingSeconds--
        }
        if (remainingSeconds <= 0 && !submitted) {
            submitted = true
            val ans = questions.indices.map { idx -> selectedAnswers[idx].orEmpty() }
            onSubmit(attemptKey, ans)
        }
    }

    // Testga biriktirilgan savollar PDF'i (o'qituvchi yuklagan bo'lsa)
    var pdfLoading by remember { mutableStateOf(false) }
    var pdfOpen by remember { mutableStateOf<TestPdfRepository.StoredPdf?>(null) }
    var pdfNotice by remember { mutableStateOf<String?>(null) }
    val pdfScope = rememberCoroutineScope()
    val context = LocalContext.current
    pdfOpen?.let { doc ->
        TestPdfDialog(
            dataBase64 = doc.dataBase64,
            title = doc.fileName.ifBlank { "Savollar" },
            onDismiss = { pdfOpen = null }
        )
    }
    pdfNotice?.let { notice ->
        AlertDialog(
            onDismissRequest = { pdfNotice = null },
            text = { Text(notice) },
            confirmButton = { TextButton(onClick = { pdfNotice = null }) { Text("Tushunarli") } }
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedButton(
            onClick = {
                if (!pdfLoading) {
                    pdfLoading = true
                    pdfScope.launch {
                        TestPdfRepository.fetch(context, portalKey, test.id)
                            .onSuccess { pdfOpen = it }
                            .onFailure { pdfNotice = it.localizedMessage ?: "PDF yuklab bo'lmadi." }
                        pdfLoading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(if (pdfLoading) "Yuklanmoqda..." else "Savollar PDF")
        }
        Surface(
            color = PrimaryContainerBlue,
            contentColor = OnPrimaryContainerBlue,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(test.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "$studentName • ${selectedAnswers.size}/${questions.size} ta javob belgilandi",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.Timer,
                            contentDescription = null,
                            tint = if (remainingSeconds < 60) ErrorRed else PrimaryBlue
                        )
                        Spacer(Modifier.width(4.dp))
                        val mins = remainingSeconds / 60
                        val secs = remainingSeconds % 60
                        Text(
                            text = String.format(Locale.US, "%02d:%02d", mins, secs),
                            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                            fontWeight = FontWeight.Bold,
                            color = if (remainingSeconds < 60) ErrorRed else PrimaryBlue
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                // Question jump chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    questions.forEachIndexed { idx, q ->
                        val isAnswered = !selectedAnswers[idx].isNullOrBlank()
                        val isFocused = focusedQuestionIdx == idx
                        Surface(
                            shape = CircleShape,
                            color = when {
                                isAnswered -> SuccessGreen
                                isFocused -> PrimaryBlue
                                else -> MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                1.dp,
                                when {
                                    isAnswered -> SuccessGreen
                                    isFocused -> PrimaryBlue
                                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                }
                            ),
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .clickable { focusedQuestionIdx = idx }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "${q.index}",
                                    style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                    color = if (isAnswered || isFocused) Color.White else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        LinearProgressIndicator(
            progress = {
                if (questions.isEmpty()) 0f else selectedAnswers.size.toFloat() / questions.size.toFloat()
            },
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(questions) { idx, q ->
                CleanCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = if (!selectedAnswers[idx].isNullOrBlank()) SuccessGreen else null
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${q.index}-savol",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            StatusPill(
                                text = q.typeEnum().shortBadgeUz,
                                containerColor = if (q.typeEnum() == QuestionType.OCHIQ) WarningContainer else PrimaryContainerBlue,
                                contentColor = if (q.typeEnum() == QuestionType.OCHIQ) WarningAmber else PrimaryBlue
                            )
                        }
                        if (!selectedAnswers[idx].isNullOrBlank()) {
                            StatusPill("Kiritildi: ${selectedAnswers[idx]?.take(16)}", SuccessContainer, SuccessGreen)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = q.text.ifBlank { "${q.index}-savol" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    if (q.typeEnum() == QuestionType.OCHIQ) {
                        OutlinedTextField(
                            value = selectedAnswers[idx].orEmpty(),
                            onValueChange = {
                                selectedAnswers[idx] = it
                                focusedQuestionIdx = idx
                            },
                            enabled = !isSubmitting,
                            label = { Text("Yozma javobingizni kiriting") },
                            placeholder = { Text("Masalan: 42 yoki so'z") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("portal_open_answer_$idx")
                        )
                    } else {
                        val opts = q.availableOptions()
                        opts.forEach { (key, label) ->
                            val isSelected = selectedAnswers[idx] == key
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (isSelected) PrimaryBlue.copy(alpha = 0.14f)
                                        else Color.Transparent
                                    )
                                    .then(
                                        if (isSelected) Modifier.border(1.5.dp, PrimaryBlue, RoundedCornerShape(10.dp))
                                        else Modifier
                                    )
                                    .selectable(
                                        selected = isSelected,
                                        enabled = !isSubmitting,
                                        onClick = {
                                            selectedAnswers[idx] = key
                                            focusedQuestionIdx = idx
                                        },
                                        role = Role.RadioButton
                                    )
                                    .padding(horizontal = 6.dp, vertical = 6.dp)
                            ) {
                                RadioButton(selected = isSelected, onClick = null)
                                Spacer(Modifier.width(8.dp))
                                Text("$key) $label", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        Surface(shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModernSecondaryButton(
                    text = "Bekor",
                    enabled = !isSubmitting,
                    onClick = onCancel,
                    height = 52.dp,
                    modifier = Modifier.weight(0.36f)
                )
                ModernPrimaryButton(
                    text = if (isSubmitting) "Yuborilmoqda..." else "Testni yakunlash",
                    icon = Icons.Default.CheckCircle,
                    enabled = !isSubmitting,
                    isLoading = isSubmitting,
                    onClick = {
                        val unansweredCount = questions.indices.count { selectedAnswers[it].isNullOrBlank() }
                        if (unansweredCount > 0) {
                            showConfirmUnanswered = true
                        } else if (!submitted) {
                            submitted = true
                            val ans = questions.indices.map { idx -> selectedAnswers[idx].orEmpty() }
                            onSubmit(attemptKey, ans)
                        }
                    },
                    modifier = Modifier
                        .weight(0.64f)
                        .testTag("portal_submit_test_button")
                )
            }
        }
    }

    if (showConfirmUnanswered) {
        val unansweredCount = questions.indices.count { selectedAnswers[it].isNullOrBlank() }
        AlertDialog(
            onDismissRequest = { showConfirmUnanswered = false },
            title = { Text("Belgilanmagan savollar bor") },
            text = {
                Text(
                    "Sizda hali $unansweredCount ta savolga javob tanlanmagan. Baribir testni yakunlaysizmi?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmUnanswered = false
                        if (!submitted) {
                            submitted = true
                            val ans = questions.indices.map { idx -> selectedAnswers[idx].orEmpty() }
                            onSubmit(attemptKey, ans)
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Ha, yakunlash") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showConfirmUnanswered = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Savollarga qaytish") }
            }
        )
    }
}

@Composable
fun PortalTestResultReviewDialog(
    test: AssessmentTest,
    attempt: TestAttempt,
    onDismiss: () -> Unit
) {
    val questions = remember(test.id) { test.questions.sortedBy { it.index } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = PrimaryBlue)
                    Spacer(Modifier.width(6.dp))
                    Text("Test natijasi va tahlili", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(test.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (attempt.percentage >= 70.0) SuccessContainer else WarningContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        val badgeEmoji = when {
                            attempt.percentage >= 90.0 -> "🏆 A'lo! Barakalla!"
                            attempt.percentage >= 70.0 -> "🎯 Yaxshi natija!"
                            else -> "💪 Yana mashq qilaylik!"
                        }
                        Text(
                            text = "$badgeEmoji • ${String.format(Locale.US, "%.1f%%", attempt.percentage)} (${attempt.correctCount}/${attempt.correctCount + attempt.wrongCount})",
                            style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                            color = if (attempt.percentage >= 70.0) SuccessGreen else WarningAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "📈 Rasch Theta: ${String.format(Locale.US, "%.2f", attempt.raschTheta)} (SE: ${String.format(Locale.US, "%.2f", attempt.raschSe)})",
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                questions.forEachIndexed { idx, q ->
                    val chosen = attempt.answers.getOrNull(idx).orEmpty().trim()
                    val isRight = q.isAnswerCorrect(chosen)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isRight) SuccessContainer.copy(alpha = 0.45f) else ErrorContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, if (isRight) SuccessGreen.copy(alpha = 0.5f) else ErrorRed.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${q.index}-savol",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "(${q.typeEnum().shortBadgeUz})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = if (isRight) Icons.Default.CheckCircle else Icons.Default.Close,
                                    contentDescription = if (isRight) "To'g'ri" else "Xato",
                                    tint = if (isRight) SuccessGreen else ErrorRed,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            if (q.text.isNotBlank()) {
                                Text(q.text, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(4.dp))
                            }
                            Text(
                                text = if (isRight) {
                                    "Sizning javobingiz: ${chosen.uppercase()} (To'g'ri)"
                                } else {
                                    "Sizning javobingiz: ${chosen.ifBlank { "Belgilanmagan" }} • To'g'ri javob: ${q.correctOption}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isRight) SuccessGreen else ErrorRed
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Yopish") }
        }
    )
}

private fun buildParentRecommendations(s: ParentPortalSnapshot): List<Pair<String, Boolean>> {
    val list = mutableListOf<Pair<String, Boolean>>()
    if (s.absentCount >= 2 || (s.attendancePercent in 0.1..79.9)) {
        list += "Davomatga alohida e'tibor bering: ${s.absentCount} marta dars qoldirilgan, ${s.lateCount} marta kechikilgan." to true
    }
    if (s.averageTestPercent >= 85.0) {
        list += "A'lo ko'rsatkich! Test natijasi ${String.format(Locale.US, "%.0f%%", s.averageTestPercent)} — murakkabroq bosqichga tayyor." to false
    } else if (s.averageTestPercent in 1.0..69.9) {
        list += "Test ko'rsatkichi ${String.format(Locale.US, "%.0f%%", s.averageTestPercent)} — xato qilingan savollarni takrorlash tavsiya etiladi." to true
    }
    if (s.homeworkCompletionPercent in 0.1..74.9) {
        list += "Uy vazifalari bajarilishi ${String.format(Locale.US, "%.0f%%", s.homeworkCompletionPercent)} — uy nazoratini kuchaytirish foydali bo'ladi." to true
    } else if (s.homeworkCompletionPercent >= 85.0) {
        list += "Uy vazifalariga mas'uliyati yuqori (${String.format(Locale.US, "%.0f%%", s.homeworkCompletionPercent)})." to false
    }
    if (s.currentMonthDebt > 0.0) {
        list += "Joriy oy uchun ${formatSoum(s.currentMonthDebt)} to'lov qarzdorligi mavjud." to true
    } else if (s.currentMonthDue > 0.0) {
        list += "Oylik to'lov to'liq amalga oshirilgan." to false
    }
    if (list.isEmpty()) {
        list += "Barcha ko'rsatkichlar barqaror! Farzandingiz darslarga faol qatnashmoqda." to false
    }
    return list
}

private fun parsePortalTests(json: String): List<PortalTestEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalTestEntry(
                title = o.optString("title", "Test"),
                mode = o.optString("mode", "Onlayn"),
                correct = o.optLong("correct", 0L),
                total = o.optLong("total", 0L),
                pct = o.optDouble("pct", 0.0),
                theta = o.optDouble("theta", 0.0),
                wrong = o.optString("wrong", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalAttendance(json: String): List<PortalAttendanceEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalAttendanceEntry(
                date = o.optString("date", ""),
                status = o.optString("status", ""),
                statusKey = o.optString("statusKey", ""),
                note = o.optString("note", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalHomework(json: String): List<PortalHomeworkEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalHomeworkEntry(
                date = o.optString("date", ""),
                title = o.optString("title", ""),
                status = o.optString("status", ""),
                statusKey = o.optString("statusKey", ""),
                score = o.optLong("score", 0L),
                comment = o.optString("comment", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalPayments(json: String): List<PortalPaymentEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalPaymentEntry(
                date = o.optString("date", ""),
                month = o.optString("month", ""),
                amount = o.optDouble("amount", 0.0),
                debt = o.optDouble("debt", 0.0),
                type = o.optString("type", ""),
                note = o.optString("note", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

private fun parsePortalAlerts(json: String): List<PortalAlertEntry> {
    return try {
        val arr = JSONArray(json.ifBlank { "[]" })
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            PortalAlertEntry(
                type = o.optString("type", "Xabar"),
                title = o.optString("title", ""),
                message = o.optString("message", "")
            )
        }
    } catch (_: Exception) {
        emptyList()
    }
}

/** Guruh reytingi: o'quvchi o'rni (gradient karta) va guruhning eng yaxshi uchtasi (ismlar yashirin). */
@Composable
private fun ParentRankingBlock(snapshot: ParentPortalSnapshot) {
    if (snapshot.groupSize <= 0L || snapshot.groupRank <= 0L) {
        // Bugun hali faollik bo'lmasa o'rin hisoblanmaydi; "Reyting nima?" tugmasi doim ko'rinadi
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Bugun hali natija yo'q. Test, davomat yoki vazifa kiritilgach reyting hisoblanadi.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            RatingExplainer()
        }
        return
    }
    val top = remember(snapshot.groupTopJson) { parseGroupTopJson(snapshot.groupTopJson) }
    val medal = listOf(Color(0xFFF5B301), Color(0xFFA7B1BC), Color(0xFFC27C4E))
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF0B2A6F), Color(0xFF2563EB), Color(0xFF22D3EE))
                    )
                )
                .padding(16.dp)
        ) {
            Column {
                Text(
                    text = "Sizning o'rningiz",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.85f)
                )
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "${snapshot.groupRank}",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = " / ${snapshot.groupSize}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }
            }
        }
        Text(
            text = "Guruhning eng yaxshi uchtasi",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        top.forEach { (place, label, score) ->
            val color = medal.getOrElse(place - 1) { Color.Gray }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(30.dp).clip(CircleShape).background(color),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "$place",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1F2937)
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                    maxLines = 1
                )
                Text(
                    text = String.format(Locale.US, "%.1f ball", score),
                    style = MaterialTheme.typography.bodyMedium.merge(TabularNumberStyle),
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Text(
            text = "Ballar guruhdagi o'quvchilar orasida hisoblanadi.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        RatingExplainer()
    }
}

/** Bugungi natijalar: har kuni 00:00 da 0 dan boshlanadi. Tarix saqlanadi. */
@Composable
private fun TodayResultsCard(snapshot: ParentPortalSnapshot) {
    val att = snapshot.todayAttendanceLabel.ifBlank { "—" }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(14.dp)
            .testTag("parent_today_results"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Bugungi natijalar (${snapshot.todayDate.ifBlank { "bugun" }}, 00:00 dan)",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TodayStat("Davomat", att)
            TodayStat("Test", String.format(Locale.US, "%.0f%%", snapshot.todayTestPercent))
            TodayStat("Vazifa", String.format(Locale.US, "%.0f", snapshot.todayHomeworkScore))
            TodayStat("Reyting", String.format(Locale.US, "%.0f", snapshot.todayRating))
        }
    }
}

@Composable
private fun TodayStat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "Reyting nima?" tugmasi: reyting qanday hisoblanishini oddiy tilda tushuntiradi. */
@Composable
private fun RatingExplainer() {
    var open by remember { mutableStateOf(false) }
    TextButton(
        onClick = { open = true },
        modifier = Modifier.testTag("portal_rating_explainer")
    ) {
        Text("Reyting nima?")
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton(onClick = { open = false }) { Text("Tushunarli") }
            },
            title = { Text("Reyting qanday hisoblanadi?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Umumiy reyting 100 ballik shkala bo'yicha, quyidagi qismlar og'irligi bilan hisoblanadi. Og'irliklarni markaz belgilaydi:")
                    Text("Davomat ballga kirmaydi: u faqat ko'rsatiladi.")
                    Text("• Testlar: topshirilgan testlar foizining o'rtachasi.")
                                        Text("• Uy vazifasi: bajarilish holati (50%) va tayyorgarlik balli (50%).")
                    Text("• Baholar: kiritilgan baholarning o'rtachasi (25% og'irlik).")
                    Text("Faqat hisoblangan qismlar olinadi: masalan, baho qo'yilmagan bo'lsa, qolgan qismlar o'zaro teng taqsimlanadi.")
                    Text("Guruh o'rni shu reyting bo'yicha belgilanadi.")
                }
            }
        )
    }
}

private fun parseGroupTopJson(json: String): List<Triple<Int, String, Double>> = runCatching {
    val arr = org.json.JSONArray(json)
    (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        Triple(o.optInt("place"), o.optString("label"), o.optDouble("score"))
    }
}.getOrDefault(emptyList())

/** Ota-ona: qaysi turdagi bildirishnomalar telefonga kelsin. */
@Composable
fun PushPreferencesCard(portalKey: String) {
    val identity = remember(portalKey) { ChatIdentity(portalKey = portalKey) }
    val scope = rememberCoroutineScope()
    var disabled by remember { mutableStateOf<Set<String>>(emptySet()) }
    var loaded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(portalKey) {
        ChatRepository.getPushDisabledKinds(identity).onSuccess { disabled = it }
        loaded = true
    }

    val options = listOf(
        "score" to "Test natijalari",
        "payment" to "To'lovlar",
        "absent" to "Darsga kelmadi",
        "debt" to "Qarz eslatmasi",
        "due" to "To'lov muddati eslatmasi"
    )
    CleanCard(modifier = Modifier.fillMaxWidth()) {
        Text("Bildirishnomalar", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Text(
            text = "Qaysi xabarlar telefoningizga kelishini tanlang.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        options.forEach { (kind, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(label, modifier = Modifier.weight(1f))
                Switch(
                    checked = kind !in disabled,
                    enabled = loaded && !busy,
                    onCheckedChange = { on ->
                        busy = true
                        scope.launch {
                            ChatRepository.setPushPreference(identity, kind, on).onSuccess {
                                disabled = if (on) disabled - kind else disabled + kind
                            }
                            busy = false
                        }
                    }
                )
            }
        }
    }
}
