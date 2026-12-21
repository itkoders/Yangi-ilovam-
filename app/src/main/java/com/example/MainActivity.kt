package com.example

import com.example.domain.update.AppUpdateInfo
import com.example.ui.components.IntroAdGate
import com.example.ui.components.BatteryAccessGate
import com.example.ui.components.WhatsNewGate
import com.example.ui.components.BatteryOptimizationGate
import com.example.ui.screens.ForcedUpdateScreen
import kotlinx.coroutines.cancel
import androidx.compose.foundation.background
import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ActiveAuthSession
import com.example.data.local.ActivePortalSession
import com.example.data.local.AppThemeMode
import com.example.data.local.PreferencesStore
import com.example.security.AppPinGate
import com.example.security.PinSecurity
import com.example.data.remote.CenterRepository
import com.example.data.remote.GoogleSignInHelper
import com.example.ui.screens.SupportChatBus
import com.example.ui.screens.SupportStrip
import com.example.data.remote.PortalApi
import com.example.domain.model.AssessmentTest
import com.example.domain.model.ParentPortalSnapshot
import com.example.domain.model.PortalAvailableTest
import com.example.domain.model.PortalTestsBundle
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.TestMode
import com.example.domain.model.NotificationType
import com.example.domain.update.AppUpdateChecker
import com.example.domain.update.AppUpdateInstaller
import com.example.notifications.AppNotificationHelper
import com.example.notifications.currentFcmToken
import com.example.data.remote.ChatIdentity
import com.example.data.remote.ChatRepository
import com.example.notifications.AppSoundEngine
import com.example.notifications.LocalSoundEngine
import com.example.notifications.NotificationFormatter
import com.example.notifications.NotificationSettings
import com.example.notifications.SoundAwareIndication
import com.example.sync.BackgroundSyncService
import com.example.ui.components.AnimatedOfflineBlockerOverlay
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InAppNotificationBanner
import com.example.ui.components.InAppNotificationData
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.TalimTopBar
import com.example.ui.components.WinterFrostBackdrop
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.CenterProfileScreen
import com.example.ui.screens.staffChatIdentity
import com.example.ui.screens.AttendanceScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GroupsScreen
import com.example.ui.screens.HomeworkScreen
import com.example.ui.screens.JournalScreen
import com.example.ui.screens.MenuDestination
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ChatHomeScreen
import com.example.ui.screens.OmrScannerScreen
import com.example.ui.screens.OnlineTestRunnerScreen
import com.example.ui.screens.ParentPortalContent
import com.example.ui.screens.ParentPortalHostScreen
import com.example.ui.screens.PaymentsScreen
import com.example.ui.screens.RankingScreen
import com.example.ui.screens.RaschAnalysisScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentDetailScreen
import com.example.ui.screens.StudentsScreen
import com.example.ui.screens.SuperAdminHostScreen
import com.example.ui.screens.TestsScreen
import com.example.ui.theme.TalimNazoratiTheme
import com.example.ui.theme.AppBackground
import com.example.ui.theme.PrimaryBlue
import com.example.ui.components.WinterBottomBar
import com.example.ui.components.WinterNavItem
import com.example.ui.components.AppLaunchGate
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import com.example.ui.viewmodel.UiState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

const val CENTER_PROFILE_ROUTE = "tab_center_profile"

enum class BottomTab(
    val route: String,
    val labelUz: String,
    val icon: ImageVector
) {
    HOME("tab_home", "Boş sahifa", Icons.Default.Home),
    PROFILE("tab_profile", "Profil", Icons.Default.Person),
    RANKING("tab_ranking", "Reyting", Icons.Default.EmojiEvents),
    MESSAGES("tab_messages", "Xabarlar", Icons.Default.Notifications),
    CHAT("tab_chat", "Chat", Icons.AutoMirrored.Filled.Send),
    REPORT("tab_report", "Hisobot", Icons.Default.Assessment),
    /** Barcha sozlamalar (bildirishnoma, Telegram, yangilanish, jurnal ruxsatlari, chiqish) shu yerda */
    SETTINGS("tab_settings", "Nastroyka", Icons.Default.Settings);

    /** Admin uchun "Profil" tabi markaz profilini ochadi. */
    fun routeFor(isAdmin: Boolean): String =
        if (this == PROFILE && isAdmin) CENTER_PROFILE_ROUTE else route
}

private fun BottomTab.navIconRes(): Int = when (this) {
    BottomTab.HOME -> R.drawable.nav_icon_home
    BottomTab.PROFILE -> R.drawable.nav_icon_profile
    BottomTab.RANKING -> R.drawable.nav_icon_trophy
    BottomTab.MESSAGES -> R.drawable.nav_icon_bell
    BottomTab.CHAT -> R.drawable.nav_icon_chat
    BottomTab.REPORT -> R.drawable.nav_icon_chart
    BottomTab.SETTINGS -> R.drawable.nav_icon_settings
}

class MainActivity : androidx.fragment.app.FragmentActivity() {
    // Majburiy yangilanish: yangi versiya bo'lsa, ilova ochilmaydi (to'liq ekran yangilanish oynasi)
    private val forcedUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    private val updateCheckDone = MutableStateFlow(false)
    private val updateScope = kotlinx.coroutines.MainScope()

    private fun checkForcedUpdate() {
        updateScope.launch {
            val info = kotlinx.coroutines.withTimeoutOrNull(8_000L) {
                AppUpdateChecker.checkGithubLatestRelease(
                    AppUpdateChecker.DEFAULT_UPDATE_REPO,
                    BuildConfig.VERSION_CODE,
                    BuildConfig.VERSION_NAME
                ).getOrNull()
            }
            // Tarmoq xatosida oldingi holat saqlanadi (yangilanish bo'lsa blok davom etadi)
            if (info != null) forcedUpdate.value = if (info.hasUpdate) info else null
            updateCheckDone.value = true
        }
    }

    override fun onResume() {
        super.onResume()
        // Ilova sozlamadan (o'rnatish ruxsati) qaytganda, to'xtatilgan o'rnatishni davom ettiradi
        AppUpdateInstaller.resumePendingInstall(this)
        checkForcedUpdate()
    }

    override fun onDestroy() {
        updateScope.cancel()
        super.onDestroy()
    }
    private val pendingOpenTab = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AppNotificationHelper.ensureChannels(this)
        com.example.notifications.PushIdentityStore.appContext = applicationContext
        pendingOpenTab.value = intent?.getStringExtra(AppNotificationHelper.EXTRA_OPEN_TAB)
        setContent {
            val context = LocalContext.current
            val prefs = remember(context) { PreferencesStore(context.applicationContext) }
            val scope = rememberCoroutineScope()
            val themeMode by prefs.themeMode.collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
            val openTab by pendingOpenTab.collectAsStateWithLifecycle()
            val forced by forcedUpdate.collectAsStateWithLifecycle()
            val updateChecked by updateCheckDone.collectAsStateWithLifecycle()
            val updateProgress by AppUpdateInstaller.progress.collectAsStateWithLifecycle()
            TalimNazoratiTheme(themeMode = themeMode) {
                val pendingForced = forced
                when {
                    !updateChecked -> Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF060C2A)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = Color.White)
                    }
                    pendingForced != null -> ForcedUpdateScreen(
                        info = pendingForced,
                        progress = updateProgress,
                        onUpdate = { AppUpdateInstaller.onUserTap(context, pendingForced.downloadUrl, pendingForced.apkSha256) }
                    )
                    else -> BatteryAccessGate { AppBackground {
                        IntroAdGate {
                            AppLaunchGate {
                                AppPinGate {
                                    AppContent(
                                        themeMode = themeMode,
                                        onSelectThemeMode = { mode -> scope.launch { prefs.saveThemeMode(mode) } },
                                        pendingOpenTab = openTab,
                                        onConsumeOpenTab = { pendingOpenTab.value = null }
                                    )
                                }
                            }
                        }
                    } }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingOpenTab.value = intent.getStringExtra(AppNotificationHelper.EXTRA_OPEN_TAB)
    }
}

@Composable
fun AppContent(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    onSelectThemeMode: (AppThemeMode) -> Unit = {},
    pendingOpenTab: String? = null,
    onConsumeOpenTab: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesStore(context.applicationContext) }
    val repository = remember(context) { CenterRepository(context.applicationContext) }

    var hasNotifPermission by remember {
        mutableStateOf(AppNotificationHelper.hasNotificationPermission(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotifPermission = AppNotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPermission = granted || AppNotificationHelper.hasNotificationPermission(context)
    }
    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotifPermission = true
        }
    }

    val portalSession by prefs.activePortalSession.collectAsStateWithLifecycle(initialValue = ActivePortalSession())
    val authSession by prefs.activeAuthSession.collectAsStateWithLifecycle(initialValue = ActiveAuthSession())
    val notificationSettings by prefs.notificationSettings.collectAsStateWithLifecycle(initialValue = NotificationSettings())
    var parentAuthFlowInFlight by remember { mutableStateOf(false) }

    val soundEngine = remember(context) { AppSoundEngine(context.applicationContext) }
    DisposableEffect(soundEngine) {
        onDispose { soundEngine.release() }
    }
    LaunchedEffect(notificationSettings.uiTapSoundsEnabled) {
        soundEngine.setUiTapSoundsEnabled(notificationSettings.uiTapSoundsEnabled)
    }
    val baseRipple = remember { ripple() }
    val soundIndication = remember(baseRipple, soundEngine) {
        SoundAwareIndication(baseRipple, soundEngine)
    }

    var activeBanner by remember { mutableStateOf<InAppNotificationData?>(null) }
    var bannerOpenNonce by remember { mutableIntStateOf(0) }
    LaunchedEffect(activeBanner?.id) {
        if (activeBanner != null) {
            delay(4500L)
            activeBanner = null
        }
    }

    var isOnline by remember { mutableStateOf(MainViewModel.isDeviceOnline(context)) }
    var offlineRetryFeedback by remember { mutableStateOf<String?>(null) }
    var isRecheckingNetwork by remember { mutableStateOf(false) }
    DisposableEffect(context) {
        isOnline = MainViewModel.isDeviceOnline(context)
        val unregister = MainViewModel.registerNetworkMonitor(context) { online ->
            isOnline = online
            if (online) offlineRetryFeedback = null
        }
        onDispose { unregister() }
    }

    val hasPortalSession = portalSession.portalKey.isNotBlank()
    val hasSuperAdminSession = authSession.role == "SUPER_ADMIN" && authSession.accessKey.isNotBlank()
    val hasRoleSession = (authSession.role == "ADMIN" || authSession.role == "TEACHER") &&
        authSession.centerId.isNotBlank()

    LaunchedEffect(
        notificationSettings.backgroundSyncEnabled,
        notificationSettings.enabled,
        hasNotifPermission,
        hasRoleSession,
        hasPortalSession
    ) {
        // Kirish shart emas: yangi versiya haqidagi tekshiruv ham ishlashi kerak
        val shouldRun = notificationSettings.enabled &&
            notificationSettings.backgroundSyncEnabled &&
            hasNotifPermission
        if (shouldRun) {
            BackgroundSyncService.startIfPermitted(context)
        } else {
            BackgroundSyncService.stop(context)
        }
    }

    CompositionLocalProvider(
        LocalSoundEngine provides soundEngine,
        LocalIndication provides soundIndication
    ) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (parentAuthFlowInFlight || (!hasPortalSession && !hasRoleSession && !hasSuperAdminSession)) {
            AuthScreen(
                isOnline = isOnline,
                themeMode = themeMode,
                onSelectThemeMode = onSelectThemeMode,
                onBeforeTeacherSignIn = { prefs.clearParentPortalSession() },
                onAuthSuccess = {},
                onParentAuthFlowStateChanged = { inFlight -> parentAuthFlowInFlight = inFlight },
                onVerifyAdminCode = { code, newCenterName ->
                    // Yangi markaz faqat Google hisobi bilan: avval token olinadi.
                    val googleToken = if (newCenterName.isNullOrBlank()) {
                        null
                    } else {
                        val activity = context as? android.app.Activity
                            ?: return@AuthScreen Result.failure(IllegalStateException("Google kiriş mumkin emas."))
                        GoogleSignInHelper.fetchIdToken(activity).getOrElse {
                            return@AuthScreen Result.failure(it)
                        }
                    }
                    val result = repository.verifyOrCreateAdminAccess(code, newCenterName, googleToken)
                    if (result.isSuccess) {
                        val (centerId, adminKey) = result.getOrThrow()
                        prefs.saveAdminSession(centerId, adminKey)
                        Result.success(Unit)
                    } else {
                        Result.failure(result.exceptionOrNull() ?: IllegalStateException("Kiriş amalga oşmadi"))
                    }
                },
                onVerifyParentPortal = { login, code ->
                    val result = repository.verifyParentPortal(login, code)
                    if (result.isSuccess) {
                        val (portalKey, snapshot) = result.getOrThrow()
                        prefs.saveParentPortalSession(portalKey, snapshot.portalLogin)
                        Result.success(Unit)
                    } else {
                        Result.failure(result.exceptionOrNull() ?: IllegalStateException("Kiriş amalga oşmadi"))
                    }
                },
                onVerifyTeacherInvite = { login, code ->
                    val result = repository.verifyAndClaimTeacherInvite(login, code)
                    if (result.isSuccess) {
                        val invite = result.getOrThrow()
                        prefs.saveTeacherSession(invite.centerId, invite.claimedUid)
                        Result.success(Unit)
                    } else {
                        Result.failure(result.exceptionOrNull() ?: IllegalStateException("Kiriş amalga oşmadi"))
                    }
                },
                onCheckSuperAdminConfigured = {
                    repository.isSuperAdminConfiguredInCloudOrEnv().getOrDefault(true)
                },
                onVerifySuperAdmin = { code, setupFirstTime ->
                    val result = repository.verifyOrClaimSuperAdmin(code, setupFirstTime)
                    if (result.isSuccess) {
                        prefs.saveSuperAdminSession(result.getOrThrow())
                        Result.success(Unit)
                    } else {
                        Result.failure(result.exceptionOrNull() ?: IllegalStateException("Kiriş amalga oşmadi"))
                    }
                }
            )
        } else if (hasSuperAdminSession) {
            // Saqlangan token qayta tiklanadi (server tokeni 12 soat amal qiladi)
            PortalApi.superToken = authSession.accessKey
            SuperAdminHostScreen(
                repository = repository,
                isOnline = isOnline,
                themeMode = themeMode,
                onSelectThemeMode = onSelectThemeMode,
                onSignOut = {
                    scope.launch { prefs.clearAllRoleSessions() }
                }
            )
        } else if (hasPortalSession) {
            key(portalSession.portalKey) {
                var didPromptPortalPerm by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    if (!didPromptPortalPerm && !hasNotifPermission && notificationSettings.enabled) {
                        didPromptPortalPerm = true
                        requestNotificationPermission()
                    }
                }
                // Ilova yopiq bo'lsa ham bildirishnoma kelishi uchun ota-ona tokenini darhol ro'yxatdan o'tkazamiz
                LaunchedEffect(portalSession.portalKey) {
                    if (portalSession.portalKey.isNotBlank()) {
                        currentFcmToken()?.let { ChatRepository.registerPushToken(ChatIdentity(portalKey = portalSession.portalKey), it) }
                    }
                }
                var retryTrigger by remember { mutableStateOf(0) }
                var portalError by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(isOnline) {
                    if (isOnline && portalError != null) {
                        portalError = null
                        retryTrigger++
                    }
                }
                val portalFlow = remember(portalSession.portalKey, retryTrigger, isOnline) {
                    if (!isOnline) {
                        kotlinx.coroutines.flow.flowOf<ParentPortalSnapshot?>(null)
                    } else {
                        repository.observeParentPortal(portalSession.portalKey)
                            .catch { err ->
                                portalError = err.localizedMessage ?: "Kabinet malumotlarini öqişda xatolik"
                                emit(null)
                            }
                    }
                }
                val snapshot by portalFlow.collectAsStateWithLifecycle(initialValue = null)

                LaunchedEffect(snapshot, notificationSettings.enabled, notificationSettings.portalLiveAlertsEnabled) {
                    val snap = snapshot ?: return@LaunchedEffect
                    val digest = AppNotificationHelper.computePortalDigest(snap)
                    val previous = notificationSettings.lastPortalDigest
                    if (previous.isBlank()) {
                        prefs.updateLastPortalDigest(digest)
                    } else if (digest != previous) {
                        if (notificationSettings.enabled && notificationSettings.portalLiveAlertsEnabled) {
                            val change = AppNotificationHelper.extractPortalChangeNotification(previous, snap)
                            if (change != null) {
                                val (title, body, type) = change
                                val urgent = type == NotificationType.QARZDORLIK ||
                                    type == NotificationType.TOLOV_MUDDAT ||
                                    type == NotificationType.DAVOMAT
                                soundEngine.playNotificationChime(urgent = urgent)
                                activeBanner = InAppNotificationData(
                                    id = "${snap.id}_${digest.hashCode()}",
                                    type = type,
                                    title = title,
                                    message = body
                                )
                                AppNotificationHelper.showCustomNotification(
                                    context = context,
                                    notificationId = (snap.id + digest).hashCode().let { kotlin.math.abs(it) % 800000 + 2000 },
                                    channelId = AppNotificationHelper.channelIdForType(type),
                                    title = title,
                                    body = body,
                                    categoryLabel = "${NotificationFormatter.emojiForType(type, title, body)} ${type.labelUz}",
                                    openTabRoute = AppNotificationHelper.TAB_PORTAL_ALERTS,
                                    postSummary = false
                                )
                            }
                        }
                        prefs.updateLastPortalDigest(digest)
                    }
                }

                var portalInitialTab by remember { mutableIntStateOf(0) }
                LaunchedEffect(pendingOpenTab, bannerOpenNonce) {
                    if (pendingOpenTab == AppNotificationHelper.TAB_PORTAL_ALERTS || bannerOpenNonce > 0) {
                        portalInitialTab = 4
                        onConsumeOpenTab()
                    }
                }

                var portalTestsBundle by remember { mutableStateOf<PortalTestsBundle?>(null) }
                var isLoadingPortalTests by remember { mutableStateOf(false) }
                var isSubmittingPortalTest by remember { mutableStateOf(false) }
                var portalTestError by remember { mutableStateOf<String?>(null) }
                var portalTestRefreshTick by remember { mutableIntStateOf(0) }

                LaunchedEffect(
                    portalSession.portalKey,
                    snapshot?.centerId,
                    snapshot?.studentId,
                    isOnline,
                    portalTestRefreshTick
                ) {
                    val snap = snapshot
                    if (!isOnline || snap == null || snap.centerId.isBlank() || snap.studentId.isBlank()) {
                        return@LaunchedEffect
                    }
                    isLoadingPortalTests = true
                    portalTestError = null
                    val res = repository.fetchParentPortalTests(
                        portalKey = portalSession.portalKey
                    )
                    res.onSuccess { bundle ->
                        portalTestsBundle = bundle
                    }.onFailure { err ->
                        portalTestError = err.localizedMessage ?: "Testlarni yuklaşda xatolik"
                    }
                    isLoadingPortalTests = false
                }

                ParentPortalHostScreen(
                    snapshot = snapshot,
                    portalKey = portalSession.portalKey,
                    isLoading = isOnline && snapshot == null && portalError == null,
                    errorMessage = portalError,
                    isOnline = isOnline,
                    themeMode = themeMode,
                    onSelectThemeMode = onSelectThemeMode,
                    availableTests = portalTestsBundle?.items.orEmpty(),
                    isLoadingTests = isLoadingPortalTests,
                    isSubmittingTest = isSubmittingPortalTest,
                    testErrorMessage = portalTestError,
                    onRefreshTests = { portalTestRefreshTick++ },
                    onSubmitPortalTest = { test, answers, attemptKey ->
                        isSubmittingPortalTest = true
                        try {
                            val submitRes = repository.submitParentPortalTestAttempt(
                                portalKey = portalSession.portalKey,
                                test = test,
                                answers = answers,
                                attemptKey = attemptKey
                            )
                            if (submitRes.isSuccess) {
                                portalTestRefreshTick++
                                retryTrigger++
                            }
                            submitRes
                        } finally {
                            isSubmittingPortalTest = false
                        }
                    },
                    hasNotificationPermission = hasNotifPermission,
                    portalLiveAlertsEnabled = notificationSettings.portalLiveAlertsEnabled,
                    uiTapSoundsEnabled = notificationSettings.uiTapSoundsEnabled,
                    initialTab = portalInitialTab,
                    onRequestNotificationPermission = requestNotificationPermission,
                    onTogglePortalLiveAlerts = { enabled ->
                        scope.launch {
                            prefs.saveNotificationSettings(notificationSettings.copy(portalLiveAlertsEnabled = enabled))
                        }
                    },
                    onToggleUiTapSounds = { enabled ->
                        scope.launch {
                            prefs.saveNotificationSettings(notificationSettings.copy(uiTapSoundsEnabled = enabled))
                        }
                    },
                    onSendTestPortalNotification = {
                        soundEngine.playNotificationChime(urgent = false)
                        activeBanner = InAppNotificationData(
                            type = NotificationType.TEST,
                            title = "🔔 Bildirişnoma ovozi va körinişi faol!",
                            message = "🌟 Ball: 95/100 • 📝 Test: 92% • 💳 Oylik tölov: qabul qilindi."
                        )
                        if (!hasNotifPermission) {
                            requestNotificationPermission()
                        } else {
                            AppNotificationHelper.showTestNotification(context)
                        }
                    },
                    onExitPortal = {
                        scope.launch { prefs.clearAllRoleSessions() }
                    },
                    onRetry = {
                        portalError = null
                        retryTrigger++
                        portalTestRefreshTick++
                    }
                )
            }
        } else {
            val sessionUserId = if (authSession.role == "TEACHER") {
                authSession.accessKey.ifBlank { "claimed_teacher" }
            } else {
                "admin_${authSession.centerId}"
            }
            key(authSession.centerId, authSession.role, sessionUserId) {
                AuthenticatedAppShell(
                    currentUserId = sessionUserId,
                    isOnline = isOnline,
                    hasNotificationPermission = hasNotifPermission,
                    soundEngine = soundEngine,
                    onShowBanner = { banner -> activeBanner = banner },
                    openMessagesNonce = bannerOpenNonce,
                    onRequestNotificationPermission = requestNotificationPermission,
                    pendingOpenTab = pendingOpenTab,
                    onConsumeOpenTab = onConsumeOpenTab
                )
            }
        }

        InAppNotificationBanner(
            banner = activeBanner,
            onDismiss = { activeBanner = null },
            onOpen = {
                activeBanner = null
                bannerOpenNonce++
            },
            modifier = Modifier.align(Alignment.TopCenter)
        )

        AnimatedOfflineBlockerOverlay(
            visible = !isOnline,
            isRetrying = isRecheckingNetwork,
            retryFeedback = offlineRetryFeedback,
            onRetryConnection = {
                scope.launch {
                    isRecheckingNetwork = true
                    kotlinx.coroutines.delay(250)
                    val onlineNow = MainViewModel.isDeviceOnline(context)
                    isOnline = onlineNow
                    offlineRetryFeedback = if (onlineNow) {
                        null
                    } else {
                        "Internet aloqasi hali ham yöq. Wi-Fi yoki mobil internetni yoqing."
                    }
                    isRecheckingNetwork = false
                }
            }
        )
    }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    isOnline: Boolean,
    hasNotificationPermission: Boolean,
    soundEngine: AppSoundEngine,
    onShowBanner: (InAppNotificationData) -> Unit,
    openMessagesNonce: Int,
    onRequestNotificationPermission: () -> Unit,
    pendingOpenTab: String? = null,
    onConsumeOpenTab: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesStore(context.applicationContext) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                MainViewModel(
                    repository = CenterRepository(app),
                    preferencesStore = PreferencesStore(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    LaunchedEffect(isOnline) {
        viewModel.updateNetworkStatus(isOnline)
    }

    WhatsNewGate()
    BatteryOptimizationGate()

    val uiState by viewModel.sessionState.collectAsStateWithLifecycle()
    val vmIsOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val omrScanResult by viewModel.omrScanResult.collectAsStateWithLifecycle()
    val omrScannedBitmap by viewModel.omrScannedBitmap.collectAsStateWithLifecycle()
    val lastAttempt by viewModel.lastAttemptResult.collectAsStateWithLifecycle()
    val telegramConfig by viewModel.telegramConfig.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val notificationSettings by viewModel.notificationSettings.collectAsStateWithLifecycle()
    val appPinHash by prefs.appPinHash.collectAsStateWithLifecycle(initialValue = "")
    val appPinLockDelay by prefs.appPinLockDelaySec.collectAsStateWithLifecycle(initialValue = 0)
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val journalLock by viewModel.journalLock.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val uiSuccessSoundEvent by viewModel.uiSuccessSoundEvent.collectAsStateWithLifecycle()

    LaunchedEffect(uiSuccessSoundEvent) {
        if (uiSuccessSoundEvent > 0) {
            soundEngine.playSuccess()
        }
    }

    var didPromptPermission by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!didPromptPermission && !hasNotificationPermission && notificationSettings.enabled) {
            didPromptPermission = true
            onRequestNotificationPermission()
        }
    }

    val dispatchedNotificationIds = remember { mutableSetOf<String>() }
    var baselineInitialized by remember { mutableStateOf(false) }
    LaunchedEffect(uiState, notificationSettings) {
        val success = uiState as? UiState.Success ?: return@LaunchedEffect
        val list = success.data.notifications
        if (!baselineInitialized) {
            baselineInitialized = true
            if (notificationSettings.lastSeenNotificationEpoch == 0L) {
                val baseline = list.maxOfOrNull { it.createdAtEpoch } ?: 1L
                viewModel.recordLastSeenNotificationEpoch(baseline)
                return@LaunchedEffect
            }
        }
        val fresh = AppNotificationHelper.filterNewUnreadNotifications(
            notifications = list,
            lastSeenEpoch = notificationSettings.lastSeenNotificationEpoch,
            alreadyDispatchedIds = dispatchedNotificationIds,
            settings = notificationSettings
        )
        if (fresh.isNotEmpty()) {
            val isUrgent = fresh.any {
                val t = it.typeEnum()
                t == NotificationType.QARZDORLIK || t == NotificationType.TOLOV_MUDDAT || t == NotificationType.DAVOMAT
            }
            soundEngine.playNotificationChime(urgent = isUrgent)
            val latest = fresh.last()
            onShowBanner(
                InAppNotificationData(
                    id = latest.id,
                    type = latest.typeEnum(),
                    title = latest.title,
                    message = latest.message
                )
            )
            fresh.takeLast(4).forEach { record ->
                AppNotificationHelper.showRecordNotification(context, record, notificationSettings)
            }
            fresh.forEach { dispatchedNotificationIds.add(it.id) }
            viewModel.recordLastSeenNotificationEpoch(fresh.maxOf { it.createdAtEpoch })
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: BottomTab.HOME.route

    var activeOnlineTest by remember { mutableStateOf<Pair<AssessmentTest, StudentRecord>?>(null) }
    var activeStudentDetailId by remember { mutableStateOf<String?>(null) }
    var activePortalPreview by remember { mutableStateOf<StudentAnalytics?>(null) }
    var activeOmrTestId by remember { mutableStateOf<String?>(null) }

    fun navigateToMenu(dest: MenuDestination) {
        activeOnlineTest = null
        activePortalPreview = null
        activeStudentDetailId = null
        val target = when (dest) {
            MenuDestination.STUDENTS -> BottomTab.PROFILE.route
            MenuDestination.REPORTS -> BottomTab.REPORT.route
            MenuDestination.SETTINGS -> BottomTab.SETTINGS.route
            else -> dest.route
        }
        navController.navigate(target) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun navigateBottomTab(tab: BottomTab) {
        activeOnlineTest = null
        activePortalPreview = null
        activeStudentDetailId = null
        val isAdminNow = (uiState as? UiState.Success)?.data?.isAdmin == true
        navController.navigate(tab.routeFor(isAdminNow)) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(pendingOpenTab, openMessagesNonce) {
        if (pendingOpenTab == AppNotificationHelper.TAB_MESSAGES || openMessagesNonce > 0) {
            navigateBottomTab(BottomTab.MESSAGES)
            onConsumeOpenTab()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        val isDesktop = maxWidth >= 840.dp
        val sessionSuccessData = (uiState as? UiState.Success)?.data
        val isAdminRole = sessionSuccessData?.isAdmin == true
        val supportAccent = if (isAdminRole) Color(0xFF1D4ED8) else Color(0xFF0D9488)

        val isTopLevelTab = (BottomTab.entries.any { it.route == currentRoute } || currentRoute == CENTER_PROFILE_ROUTE) &&
            activeOnlineTest == null &&
            activePortalPreview == null &&
            (useRail || activeStudentDetailId == null)

        val screenTitle = when {
            activeOnlineTest != null -> "Onlayn test: ${activeOnlineTest!!.first.title}"
            activePortalPreview != null -> "Ota-ona kabineti (körib çiqiş)"
            !useRail && activeStudentDetailId != null -> "Öquvçi şaxsiy profili"
            currentRoute == BottomTab.HOME.route -> "TALIM NAZORATI"
            currentRoute == CENTER_PROFILE_ROUTE -> "Markaz profili"
            currentRoute == BottomTab.PROFILE.route -> "Öquvçilar va Profillar"
            currentRoute == BottomTab.RANKING.route -> "Umumiy Reyting"
            currentRoute == BottomTab.MESSAGES.route -> "Xabarlar"
            currentRoute == BottomTab.CHAT.route -> "Chat"
            currentRoute == BottomTab.REPORT.route -> "Hisobotlar"
            else -> MenuDestination.entries.firstOrNull { it.route == currentRoute }?.titleUz ?: "TALIM NAZORATI"
        }

        val unreadCount = sessionSuccessData?.dashboard?.unreadNotifications ?: 0

        WinterFrostBackdrop(showSnow = true) {
            Scaffold(
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column {
                    TalimTopBar(
                        title = screenTitle,
                        isOnline = vmIsOnline,
                        onSyncClick = viewModel::forceOnlineSync,
                        isSyncing = isSyncing,
                        themeMode = themeMode,
                        onSelectThemeMode = viewModel::saveThemeMode,
                        onBack = if (!isTopLevelTab) {
                            {
                                when {
                                    activeOnlineTest != null -> activeOnlineTest = null
                                    activePortalPreview != null -> activePortalPreview = null
                                    !useRail && activeStudentDetailId != null -> activeStudentDetailId = null
                                    else -> navController.popBackStack()
                                }
                            }
                        } else null
                    )
                    if (!useRail && activeOnlineTest == null) {
                        SupportStrip(
                            accent = supportAccent,
                            onClick = {
                                SupportChatBus.pending = true
                                // Pastki menyu bilan bir xil navigatsiya: orqaga/uyga qaytish buzilmaydi
                                navigateBottomTab(BottomTab.CHAT)
                            }
                        )
                    }
                    }
                },
                bottomBar = {
                    if (!useRail && activeOnlineTest == null) {
                        WinterBottomBar(
                            items = BottomTab.entries.map { tab ->
                                WinterNavItem(
                                    label = tab.labelUz,
                                    icon = tab.navIconRes(),
                                    selected = currentRoute == tab.routeFor(isAdminRole),
                                    badgeCount = if (tab == BottomTab.MESSAGES) unreadCount else 0,
                                    onClick = { navigateBottomTab(tab) }
                                )
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && activeOnlineTest == null) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Column(
                                modifier = Modifier
                                    .verticalScroll(rememberScrollState())
                                    .padding(vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                BottomTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.routeFor(isAdminRole)
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateBottomTab(tab) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        icon = {
                                            if (tab == BottomTab.MESSAGES && unreadCount > 0) {
                                                BadgedBox(badge = { Badge { Text(unreadCount.toString()) } }) {
                                                    Icon(tab.icon, contentDescription = tab.labelUz)
                                                }
                                            } else {
                                                Icon(tab.icon, contentDescription = tab.labelUz)
                                            }
                                        },
                                        label = {
                                            Text(
                                                tab.labelUz,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    )
                                }

                                if (isDesktop) {
                                    Spacer(Modifier.height(6.dp))
                                    HorizontalDivider(
                                        modifier = Modifier.width(56.dp),
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                                    )
                                    Spacer(Modifier.height(6.dp))

                                    val desktopShortcuts = buildList {
                                        if (isAdminRole) add(MenuDestination.ADMIN_PANEL)
                                        add(MenuDestination.JOURNAL)
                                        add(MenuDestination.GROUPS)
                                        add(MenuDestination.TESTS)
                                        add(MenuDestination.OMR)
                                        add(MenuDestination.RASCH)
                                        add(MenuDestination.PAYMENTS)
                                        add(MenuDestination.SETTINGS)
                                    }
                                    desktopShortcuts.forEach { dest ->
                                        val selected = currentRoute == dest.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateToMenu(dest) },
                                            colors = NavigationRailItemDefaults.colors(
                                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                                indicatorColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.9f),
                                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            icon = { Icon(dest.icon, contentDescription = dest.titleUz) },
                                            label = {
                                                Text(
                                                    dest.titleUz,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            modifier = Modifier.testTag("desktop_rail_${dest.name}")
                                        )
                                    }
                                }
                            }
                        }
                        VerticalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
                        )
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                        when (val state = uiState) {
                            is UiState.Loading -> {
                                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CleanCard(modifier = Modifier.widthIn(max = 320.dp)) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            CircularProgressIndicator(strokeWidth = 3.dp)
                                            Text(
                                                "Malumotlar bulutdan yuklanmoqda...",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }

                            is UiState.Error -> {
                                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                                    CleanCard(
                                        modifier = Modifier.widthIn(max = 400.dp),
                                        accentGlow = MaterialTheme.colorScheme.error
                                    ) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Text(
                                                text = state.message,
                                                color = MaterialTheme.colorScheme.error,
                                                style = MaterialTheme.typography.bodyMedium,
                                                textAlign = TextAlign.Center
                                            )
                                            ModernPrimaryButton(
                                                text = "Qayta uriniş",
                                                onClick = { viewModel.initializeSession() },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("session_retry_button")
                                            )
                                            ModernSecondaryButton(
                                                text = "Kiriş sahifasiga qaytiş",
                                                onClick = {
                                                    scope.launch { prefs.clearAllRoleSessions() }
                                                },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("session_error_signout_button")
                                            )
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val data = state.data
                                // Xodim (admin/ustoz): bildirishnoma ruxsati va tokenni darhol ro'yxatdan o'tkazamiz
                                val staffContext = LocalContext.current
                                val staffPermLauncher = rememberLauncherForActivityResult(
                                    ActivityResultContracts.RequestPermission()
                                ) { }
                                LaunchedEffect(data.center.id, data.profile.userId) {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        !AppNotificationHelper.hasNotificationPermission(staffContext)
                                    ) {
                                        staffPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                    currentFcmToken()?.let { ChatRepository.registerPushToken(staffChatIdentity(data), it) }
                                }
                                val activeOverlayMode = when {
                                    activeOnlineTest != null -> 1
                                    activePortalPreview != null -> 3
                                    !useRail && activeStudentDetailId != null -> 2
                                    else -> 0
                                }

                                AnimatedContent(
                                    targetState = activeOverlayMode,
                                    transitionSpec = {
                                        (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { it / 12 }) togetherWith
                                            (fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 16 })
                                    },
                                    label = "overlay_transition"
                                ) { mode ->
                                    when (mode) {
                                        1 -> {
                                            val pair = activeOnlineTest
                                            if (pair != null) {
                                                val (test, student) = pair
                                                BackHandler { activeOnlineTest = null }
                                                OnlineTestRunnerScreen(
                                                    test = test,
                                                    student = student,
                                                    onFetchQuestionPdf = viewModel::fetchTestPdfForStaff,
                                                    onSubmit = { attemptKey, answers ->
                                                        viewModel.submitTestAttempt(
                                                            attemptKey = attemptKey,
                                                            test = test,
                                                            student = student,
                                                            mode = TestMode.ONLAYN,
                                                            answers = answers
                                                        )
                                                        activeOnlineTest = null
                                                    }
                                                )
                                            }
                                        }

                                        3 -> {
                                            val previewTarget = activePortalPreview
                                            BackHandler { activePortalPreview = null }
                                            if (previewTarget != null) {
                                                val previewSnapshot = remember(data, previewTarget.student.id) {
                                                    buildPreviewPortalSnapshot(data, previewTarget)
                                                }
                                                val previewTests = remember(data.tests, data.attempts, previewTarget.student.id) {
                                                    val stuAttempts = data.attempts
                                                        .filter { it.studentId == previewTarget.student.id }
                                                        .sortedByDescending { it.submittedAtEpoch }
                                                    CenterRepository.filterPortalEligibleTests(data.tests, previewTarget.student)
                                                        .map { test ->
                                                            PortalAvailableTest(
                                                                test = test,
                                                                latestAttempt = stuAttempts.firstOrNull { it.testId == test.id }
                                                            )
                                                        }
                                                }
                                                ParentPortalContent(
                                                    snapshot = previewSnapshot,
                                                    isPreviewMode = true,
                                                    availableTests = previewTests,
                                                    onStartPortalTest = {
                                                        viewModel.showMessage("Körib çiqiş rejimida: haqiqiy test ota-ona kabinetidan topşiriladi.")
                                                    },
                                                    onShowMessage = viewModel::showMessage
                                                )
                                            }
                                        }

                                                 2 -> {
                                             val analytics = data.studentAnalytics.firstOrNull { it.student.id == activeStudentDetailId }
                                             BackHandler { activeStudentDetailId = null }
                                             if (analytics != null) {
                                                 StudentDetailScreen(
                                                     analytics = analytics,
                                                     data = data,
                                                     onDelete = { id ->
                                                         viewModel.deleteStudent(id)
                                                         activeStudentDetailId = null
                                                     },
                                                     onRegeneratePortalCode = viewModel::regenerateStudentPortalCredentials,
                                                     onBuildInviteText = { st ->
                                                         viewModel.buildParentInviteText(st, data.center.name)
                                                     },
                                                     onTransferStudent = viewModel::transferStudentToGroup,
                                                     onShowMessage = viewModel::showMessage
                                                 )
                                             } else {
                                                 activeStudentDetailId = null
                                             }
                                         }

                                         else -> {
                                             NavHost(
                                                 navController = navController,
                                                 startDestination = BottomTab.HOME.route,
                                                 enterTransition = {
                                                     fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 14 }
                                                 },
                                                 exitTransition = {
                                                     fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { -it / 18 }
                                                 },
                                                 popEnterTransition = {
                                                     fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 14 }
                                                 },
                                                 popExitTransition = {
                                                     fadeOut(tween(160)) + slideOutHorizontally(tween(180)) { it / 14 }
                                                 }
                                             ) {
                                                 composable(BottomTab.HOME.route) {
                                                     DashboardScreen(
                                                         data = data,
                                                         onNavigateMenu = ::navigateToMenu,
                                                         onOpenStudent = { id -> activeStudentDetailId = id },
                                                         onShowMessage = viewModel::showMessage
                                                     )
                                                 }
                                                 composable(CENTER_PROFILE_ROUTE) {
                                                     CenterProfileScreen(
                                                         data = data,
                                                         identity = staffChatIdentity(data),
                                                         onShowMessage = viewModel::showMessage,
                                                         onSaveCenter = { name, portal ->
                                                             viewModel.updateSettingsWeights(
                                                                 name,
                                                                 data.center.testWeight.toInt(),
                                                                 data.center.attendanceWeight.toInt(),
                                                                 data.center.homeworkWeight.toInt(),
                                                                 portal
                                                             )
                                                         },
                                                         onSyncAllPortals = viewModel::syncAllStudentPortals
                                                     )
                                                 }
                                                 composable(BottomTab.PROFILE.route) {
                                                     if (useRail) {
                                                         // Canonical List-Detail on Tablet / Expanded widths (600dp+)
                                                         val selectedAnalytics = data.studentAnalytics.firstOrNull {
                                                             it.student.id == activeStudentDetailId
                                                         } ?: data.studentAnalytics.firstOrNull()
                                                         Row(modifier = Modifier.fillMaxSize()) {
                                                             Box(modifier = Modifier.weight(0.45f).fillMaxHeight()) {
                                                                 StudentsScreen(
                                                                     data = data,
                                                                     onOpenStudentDetail = { id -> activeStudentDetailId = id },
                                                                     onSaveStudent = { ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code ->
                                                                         viewModel.saveStudent(ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code)
                                                                     },
                                                                     onShowMessage = viewModel::showMessage
                                                                 )
                                                             }
                                                             Box(modifier = Modifier.weight(0.55f).fillMaxHeight()) {
                                                                 if (selectedAnalytics != null) {
                                                                     StudentDetailScreen(
                                                                         analytics = selectedAnalytics,
                                                                         data = data,
                                                                         onDelete = { id ->
                                                                             viewModel.deleteStudent(id)
                                                                             if (activeStudentDetailId == id) activeStudentDetailId = null
                                                                         },
                                                                         onRegeneratePortalCode = viewModel::regenerateStudentPortalCredentials,
                                                                         onBuildInviteText = { st ->
                                                                             viewModel.buildParentInviteText(st, data.center.name)
                                                                         },
                                                                         onTransferStudent = viewModel::transferStudentToGroup,
                                                                         onShowMessage = viewModel::showMessage
                                                                     )
                                                                 } else {
                                                                     Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
                                                                         EmptyStateCard(
                                                                             title = "Öquvçini tanlang",
                                                                             subtitle = "Profil tafsilotlarini köriş uçun çap röyxatdan öquvçi tanlang."
                                                                         )
                                                                     }
                                                                 }
                                                             }
                                                         }
                                                     } else {
                                                         StudentsScreen(
                                                             data = data,
                                                             onOpenStudentDetail = { id -> activeStudentDetailId = id },
                                                             onSaveStudent = { ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code ->
                                                                 viewModel.saveStudent(ex, name, phone, pPhone, grp, subj, date, fee, disc, login, code)
                                                             },
                                                             onShowMessage = viewModel::showMessage
                                                         )
                                                     }
                                                 }
                                                composable(BottomTab.RANKING.route) {
                                                    RankingScreen(
                                                        data = data,
                                                        onOpenStudent = { id -> activeStudentDetailId = id }
                                                    )
                                                }
                                                composable(BottomTab.MESSAGES.route) {
                                                    Box(modifier = Modifier.fillMaxSize()) {
                                                        NotificationsScreen(
                                                        data = data,
                                                        notificationSettings = notificationSettings,
                                                        hasSystemPermission = hasNotificationPermission,
                                                        onRequestPermission = onRequestNotificationPermission,
                                                        onMarkRead = viewModel::markNotificationRead,
                                                        onMarkAllRead = {
                                                            viewModel.markAllNotificationsRead()
                                                            AppNotificationHelper.cancelAll(context)
                                                        },
                                                        onSendTelegram = viewModel::sendManualTelegramAlert,
                                                        onGenerateDebtAlerts = viewModel::triggerDebtReminders,
                                                        onSendDailySummary = viewModel::triggerSmartDailySummary,
                                                        onSendTestNotification = {
                                                            soundEngine.playNotificationChime(urgent = false)
                                                            onShowBanner(
                                                                InAppNotificationData(
                                                                    type = NotificationType.TEST,
                                                                    title = "🔔 Bildirişnoma ovozi va körinişi faol!",
                                                                    message = "🌟 Ball: 95/100 • 📝 Test: 92% • 💳 Oylik tölov: qabul qilindi."
                                                                )
                                                            )
                                                            if (!hasNotificationPermission) {
                                                                onRequestNotificationPermission()
                                                                viewModel.showMessage("Bildirişnoma ovozi çalindi. Tizim paneli uçun ruxsat bering.")
                                                            } else {
                                                                AppNotificationHelper.showTestNotification(context)
                                                                viewModel.showMessage("🔔 Sinov bildirişnomasi yuborildi!")
                                                            }
                                                        }
                                                    )
                                                }
                                                }
                                                composable(BottomTab.CHAT.route) {
                                                    Column(modifier = Modifier.fillMaxSize()) {
                                                        ChatHomeScreen(
                                                            identity = staffChatIdentity(data),
                                                            isStaff = true,
                                                            modifier = Modifier.weight(1f)
                                                        )
                                                    }
                                                }
                                                composable(BottomTab.REPORT.route) {
                                                    ReportsScreen(
                                                        data = data,
                                                        onExportFile = { kind, asExcel, from, to ->
                                                            viewModel.exportReportFileAsync(context, kind, asExcel, from, to)
                                                        },
                                                        onExportStudent = { studentId, asExcel, from, to ->
                                                            viewModel.exportStudentReportAsync(context, studentId, asExcel, from, to)
                                                        },
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(MenuDestination.ADMIN_PANEL.route) {
                                                    AdminPanelScreen(
                                                        data = data,
                                                        onSaveTeacher = viewModel::saveManagedTeacher,
                                                        onRegenerateTeacherCode = viewModel::regenerateTeacherCode,
                                                        onToggleTeacherActive = viewModel::toggleTeacherActive,
                                                        onDeleteTeacher = viewModel::deleteManagedTeacher,
                                                        onDeleteGroup = viewModel::deleteGroup,
                                                        onDeleteTest = viewModel::deleteTest,
                                                        onTransferStudent = viewModel::transferStudentToGroup,
                                                        onSaveWeights = viewModel::updateSettingsWeights,
                                                        onSyncAllPortals = viewModel::syncAllStudentPortals,
                                                        onSaveUpdateConfig = viewModel::saveUpdateConfig,
                                                        onSendBroadcast = viewModel::sendAdminBroadcast,
                                                        onSendPayrollNotification = viewModel::sendTeacherPayrollNotification,
                                                        onBuildInviteText = { teacher ->
                                                            viewModel.buildTeacherInviteText(teacher, data.center.name)
                                                        },
                                                        onUpdateAdminCode = viewModel::updateAdminCode,
                                                        onShowMessage = viewModel::showMessage,
                                                        onAssignStudentsToTeacher = viewModel::assignStudentsToTeacher
                                                    )
                                                }
                                                composable(MenuDestination.GROUPS.route) {
                                                    GroupsScreen(
                                                        data = data,
                                                        onSaveGroup = { grp, name, subj, tName, days, time, assignedT ->
                                                            viewModel.saveGroup(grp, name, subj, tName, days, time, assignedT)
                                                        },
                                                        onDeleteGroup = viewModel::deleteGroup,
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(MenuDestination.JOURNAL.route) {
                                                    JournalScreen(
                                                        data = data,
                                                        onSaveJournalCell = viewModel::saveJournalCell,
                                                        onSaveManualTestScore = viewModel::saveManualTestScore,
                                                        journalLock = journalLock,
                                                        onRefreshJournalLocks = viewModel::refreshJournalLocks,
                                                        onSetJournalDateUnlocked = viewModel::setJournalDateUnlocked,
                                                        onRequestJournalUnlock = viewModel::requestJournalUnlock,
                                                        onDecideJournalRequest = viewModel::decideJournalRequest,
                                                        onMarkGroupAllPresent = viewModel::markGroupAllPresent,
                                                        onBatchGradeGroup = viewModel::batchGradeGroupHomework,
                                                        onExportJournal = { asExcel, grpName, month, stus, from, to ->
                                                            viewModel.exportJournalFileAsync(context, asExcel, grpName, month, stus, from, to)
                                                        },
                                                        onOpenStudentDetail = { id -> activeStudentDetailId = id },
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(MenuDestination.ATTENDANCE.route) {
                                                    AttendanceScreen(
                                                        data = data,
                                                        onMarkAttendance = viewModel::markAttendance,
                                                        onMarkAllPresent = viewModel::markGroupAllPresent,
                                                        onOpenJournal = { navigateToMenu(MenuDestination.JOURNAL) },
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(MenuDestination.HOMEWORK.route) {
                                                    HomeworkScreen(
                                                        data = data,
                                                        onSaveHomework = { st, date, title, content, status, score, comment, existingId ->
                                                            viewModel.saveHomework(st, date, title, content, status, score, comment, existingId)
                                                        },
                                                        onOpenJournal = { navigateToMenu(MenuDestination.JOURNAL) }
                                                    )
                                                }
                                                composable(MenuDestination.TESTS.route) {
                                                    TestsScreen(
                                                        data = data,
                                                        lastAttempt = lastAttempt,
                                                        onClearLastAttempt = viewModel::clearLastAttempt,
                                                        onCreateTest = viewModel::createTest,
                                                        onDuplicateTest = viewModel::duplicateTest,
                                                        onAttachTestPdf = viewModel::attachTestPdf,
                                                        onAssignTestGroup = viewModel::assignTestGroup,
                                                        onAssignTestStudents = viewModel::assignTestStudents,
                                                        onDeleteTest = viewModel::deleteTest,
                                                        onImportFromFile = { uri, mime, cb ->
                                                            viewModel.importQuestionsFromFile(context, uri, mime, cb)
                                                        },
                                                        onStartOnlineTest = { test, student ->
                                                            activeOnlineTest = test to student
                                                        },
                                                        onOpenOmrScanner = { test ->
                                                            activeOmrTestId = test.id
                                                            viewModel.clearOmrScan()
                                                            navigateToMenu(MenuDestination.OMR)
                                                        },
                                                        onPrintOmrPdf = { test ->
                                                            viewModel.generateOmrSheetPdfAsync(context, test, includePreFilledKey = false)
                                                        },
                                                        onPrintOmrKeyPdf = { test ->
                                                            viewModel.generateOmrSheetPdfAsync(context, test, includePreFilledKey = true)
                                                        },
                                                        onPrintCustomBlankPdf = { cfg ->
                                                            viewModel.generateCustomOmrBlankPdfAsync(context, cfg)
                                                        },
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(MenuDestination.OMR.route) {
                                                    OmrScannerScreen(
                                                        data = data,
                                                        initialTestId = activeOmrTestId,
                                                        scanResult = omrScanResult,
                                                        scannedBitmap = omrScannedBitmap,
                                                        onScanBitmap = viewModel::scanOmrBitmap,
                                                        onRescanWithCorners = viewModel::rescanOmrWithCorners,
                                                        onClearScan = viewModel::clearOmrScan,
                                                        onConfirmSubmit = { attemptKey, test, student, answers, uncertain ->
                                                            viewModel.submitTestAttempt(
                                                                attemptKey = attemptKey,
                                                                test = test,
                                                                student = student,
                                                                mode = TestMode.QOGOZ_OMR,
                                                                answers = answers,
                                                                uncertainQuestions = uncertain
                                                            )
                                                        },
                                                        onCreateQuickTestAndSubmit = { title, subj, grpId, qs, stu, key, ans, unc ->
                                                            viewModel.createQuickOmrTestAndSubmit(
                                                                title = title,
                                                                subject = subj,
                                                                groupId = grpId,
                                                                questions = qs,
                                                                student = stu,
                                                                attemptKey = key,
                                                                answers = ans,
                                                                uncertainQuestions = unc
                                                            )
                                                        },
                                                        onGenerateCustomBlankPdf = { cfg ->
                                                            viewModel.generateCustomOmrBlankPdfAsync(context, cfg)
                                                        },
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(MenuDestination.RASCH.route) {
                                                    RaschAnalysisScreen(
                                                        data = data,
                                                        onSelectTest = viewModel::selectRaschTest
                                                    )
                                                }
                                                composable(MenuDestination.PAYMENTS.route) {
                                                    PaymentsScreen(
                                                        data = data,
                                                        onRecordPayment = viewModel::recordPayment,
                                                        onTriggerDebtReminders = viewModel::triggerDebtReminders,
                                                        onShowMessage = viewModel::showMessage
                                                    )
                                                }
                                                composable(BottomTab.SETTINGS.route) {
                                                    SettingsScreen(
                                                        data = data,
                                                        telegramConfig = telegramConfig,
                                                        notificationSettings = notificationSettings,
                                                        hasSystemPermission = hasNotificationPermission,
                                                        isSyncing = isSyncing,
                                                        onUpdateNotificationSettings = viewModel::updateNotificationSettings,
                                                        onRequestNotificationPermission = onRequestNotificationPermission,
                                                        onSendTestNotification = {
                                                            soundEngine.playNotificationChime(urgent = false)
                                                            onShowBanner(
                                                                InAppNotificationData(
                                                                    type = NotificationType.TEST,
                                                                    title = "🔔 Bildirişnoma ovozi va körinişi faol!",
                                                                    message = "🌟 Ball: 95/100 • 📝 Test: 92% • 💳 Oylik tölov: qabul qilindi."
                                                                )
                                                            )
                                                            if (!hasNotificationPermission) {
                                                                onRequestNotificationPermission()
                                                                viewModel.showMessage("Bildirişnoma ovozi çalindi. Tizim paneli uçun ruxsat bering.")
                                                            } else {
                                                                AppNotificationHelper.showTestNotification(context)
                                                                viewModel.showMessage("🔔 Sinov bildirişnomasi yuborildi!")
                                                            }
                                                        },
                                                        onSaveTelegram = viewModel::saveTelegramSettings,
                                                        onForceOnlineSync = viewModel::forceOnlineSync,
                                                        availableUpdate = availableUpdate,
                                                        isCheckingUpdate = isCheckingUpdate,
                                                        onCheckForUpdates = { repo ->
                                                            viewModel.checkForUpdates(manual = true, overrideGithubRepo = repo)
                                                        },
                                                        onOpenAdminPanel = { navigateToMenu(MenuDestination.ADMIN_PANEL) },
                                                        onShowMessage = viewModel::showMessage,
                                                        journalLock = journalLock,
                                                        onRefreshJournalLocks = viewModel::refreshJournalLocks,
                                                        onSetJournalDateUnlocked = viewModel::setJournalDateUnlocked,
                                                        onDecideJournalRequest = viewModel::decideJournalRequest,
                                                        pinEnabled = appPinHash.isNotBlank(),
                                                        onSetPin = { pin -> scope.launch { prefs.saveAppPinHash(PinSecurity.hash(pin)) } },
                                                        pinLockDelaySec = appPinLockDelay,
                                                        onSetPinLockDelay = { sec -> scope.launch { prefs.saveAppPinLockDelaySec(sec) } },
                                                        verifyPin = { pin -> PinSecurity.verify(pin, appPinHash) },
                                                        onSignOut = {
                                                            scope.launch { prefs.clearAllRoleSessions() }
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val pendingUpdate = availableUpdate
    if (pendingUpdate != null && pendingUpdate.hasUpdate) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { viewModel.dismissUpdatePrompt() },
            title = { Text("Yangi versiya tayyor: ${pendingUpdate.latestVersionName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Joriy versiya: v${pendingUpdate.currentVersionName}. Yangi APK versiyasi çiqdi.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (pendingUpdate.releaseNotes.isNotBlank()) {
                        Text(
                            text = pendingUpdate.releaseNotes,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppUpdateInstaller.startAppUpdate(context, pendingUpdate.downloadUrl, pendingUpdate.apkSha256)
                        viewModel.dismissUpdatePrompt()
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("update_dialog_confirm_button")
                ) {
                    Text("Yangilaş", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { viewModel.dismissUpdatePrompt() },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("update_dialog_later_button")
                ) {
                    Text("Keyinroq")
                }
            }
        )
    }
}

private fun buildPreviewPortalSnapshot(
    data: SessionData,
    analytics: StudentAnalytics
): ParentPortalSnapshot {
    val st = analytics.student
    val stuAttempts = data.attempts.filter { it.studentId == st.id }.sortedByDescending { it.submittedAtEpoch }
    val stuAtt = data.attendance.filter { it.studentId == st.id }.sortedByDescending { it.date }
    val stuHw = data.homework.filter { it.studentId == st.id }.sortedByDescending { it.assignedDate }
    val stuPay = data.payments.filter { it.studentId == st.id }.sortedByDescending { it.paymentDate }
    val stuAlerts = data.notifications.filter { it.studentId == st.id || it.studentId.isBlank() }
        .sortedByDescending { it.createdAtEpoch }
    val teacherName = data.groups.firstOrNull { it.id == st.groupId }?.teacherName.orEmpty()
        .ifBlank { data.profile.displayName }

    return ParentPortalSnapshot(
        id = st.portalKey,
        centerId = data.center.id,
        centerName = data.center.name,
        studentId = st.id,
        studentName = st.fullName,
        groupName = st.groupName,
        subject = st.subject,
        teacherName = teacherName,
        enrolledDate = st.enrolledDate,
        portalLogin = st.portalLogin.ifBlank { "oldindan.korish" },
        parentPortalEnabled = data.center.parentPortalEnabled,
        overallRatingScore = analytics.overallRatingScore,
        averageTestPercent = analytics.averageTestPercent,
        attendancePercent = analytics.attendancePercent,
        homeworkCompletionPercent = analytics.homeworkCompletionPercent,
        averageReadinessScore = analytics.averageReadinessScore,
        raschTheta = analytics.raschTheta ?: 0.0,
        hasRaschTheta = analytics.raschTheta != null,
        raschLevelUz = analytics.raschLevelUz,
        presentCount = analytics.presentCount.toLong(),
        absentCount = analytics.absentCount.toLong(),
        lateCount = analytics.lateCount.toLong(),
        excusedCount = analytics.excusedCount.toLong(),
        currentMonthDue = analytics.currentMonthDue,
        currentMonthPaid = analytics.currentMonthPaid,
        currentMonthDebt = analytics.currentMonthDebt,
        testScoresHistory = stuAttempts.sortedBy { it.submittedAtEpoch }.takeLast(30).map { it.percentage },
        recentTestsJson = JSONArray(
            stuAttempts.take(12).map { a ->
                JSONObject().apply {
                    put("title", a.testTitle)
                    put("mode", a.modeEnum().labelUz)
                    put("correct", a.correctCount)
                    put("total", a.correctCount + a.wrongCount)
                    put("pct", a.percentage)
                    put("theta", a.raschTheta)
                    put("wrong", a.wrongQuestions.joinToString(", "))
                }
            }
        ).toString(),
        recentAttendanceJson = JSONArray(
            stuAtt.take(15).map { att ->
                JSONObject().apply {
                    put("date", att.date)
                    put("status", att.statusEnum().labelUz)
                    put("statusKey", att.status)
                    put("note", att.note)
                }
            }
        ).toString(),
        recentHomeworkJson = JSONArray(
            stuHw.take(12).map { hw ->
                JSONObject().apply {
                    put("date", hw.assignedDate)
                    put("title", hw.title)
                    put("status", hw.statusEnum().labelUz)
                    put("statusKey", hw.completionStatus)
                    put("score", hw.readinessScore)
                    put("comment", hw.teacherComment)
                }
            }
        ).toString(),
        recentPaymentsJson = JSONArray(
            stuPay.take(12).map { p ->
                JSONObject().apply {
                    put("date", p.paymentDate)
                    put("month", p.monthKey)
                    put("amount", p.paidAmount)
                    put("debt", p.debtAmount)
                    put("type", p.typeEnum().labelUz)
                    put("note", p.note)
                }
            }
        ).toString(),
        recentAlertsJson = JSONArray(
            stuAlerts.take(10).map { n ->
                JSONObject().apply {
                    put("type", n.typeEnum().labelUz)
                    put("title", n.title)
                    put("message", n.message)
                }
            }
        ).toString()
    )
}
