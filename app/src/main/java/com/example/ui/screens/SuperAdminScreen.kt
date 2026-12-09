package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.local.AppThemeMode
import com.example.data.remote.BillingRepository
import com.example.data.remote.CenterRepository
import com.example.domain.model.CenterGlobalOverview
import com.example.domain.model.GlobalAnnouncement
import com.example.domain.model.SuperAdminGlobalStats
import com.example.domain.update.AppUpdateChecker
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ModernDangerButton
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernToolbarButton
import com.example.ui.components.StatusPill
import com.example.ui.components.TalimTopBar
import com.example.ui.components.ToolbarButtonTone
import com.example.ui.components.WinterFrostBackdrop
import com.example.ui.components.formatSoum
import com.example.ui.components.softNeumorphic
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.FrostCyanGlow
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SecondarySky
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class SuperAdminFilter(val labelUz: String) {
    ALL("Barchasi"),
    ACTIVE("Faol"),
    SUSPENDED("To'xtatilgan")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuperAdminHostScreen(
    repository: CenterRepository,
    isOnline: Boolean,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var stats by remember { mutableStateOf(SuperAdminGlobalStats()) }
    var centers by remember { mutableStateOf<List<CenterGlobalOverview>>(emptyList()) }
    var announcements by remember { mutableStateOf<List<GlobalAnnouncement>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isMutating by remember { mutableStateOf(false) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(SuperAdminFilter.ALL) }

    var showCreateCenterDialog by remember { mutableStateOf(false) }
    var editingCenter by remember { mutableStateOf<CenterGlobalOverview?>(null) }
    var resetKeyTarget by remember { mutableStateOf<CenterGlobalOverview?>(null) }
    var deleteTarget by remember { mutableStateOf<CenterGlobalOverview?>(null) }
    var showSuperChat by remember { mutableStateOf(false) }
    var showBilling by remember { mutableStateOf(false) }

    // Global OTA & Render Portal state
    var otaVerCode by remember { mutableStateOf("") }
    var otaVerName by remember { mutableStateOf("") }
    var otaDownloadUrl by remember { mutableStateOf("") }
    var otaNotes by remember { mutableStateOf("") }
    var otaGithubRepo by remember { mutableStateOf("") }
    val defaultRenderUrl = remember {
        BuildConfig.RENDER_PORTAL_URL
            .takeIf { it.isNotBlank() && it != "RENDER_PORTAL_URL_DEFAULT_VALUE" }
            .orEmpty()
    }
    var globalRenderUrl by remember { mutableStateOf(defaultRenderUrl) }

    // Global Announcement state
    var annTitle by remember { mutableStateOf("") }
    var annMessage by remember { mutableStateOf("") }
    var annTargetPlan by remember { mutableStateOf("ALL") }

    fun showMessage(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    // Tariflar (kartochkalar uchun): server billing ro'yxatidan
    var tariffs by remember { mutableStateOf<List<BillingRepository.Tariff>>(emptyList()) }
    LaunchedEffect(isOnline, refreshTick) {
        if (isOnline) BillingRepository.fetchSuper().onSuccess { tariffs = it.tariffs.filter { t -> t.active } }
        if (!isOnline) return@LaunchedEffect
        isLoading = true
        loadError = null
        val res = repository.fetchSuperAdminOverview()
        res.onSuccess { (st, list, anns) ->
            stats = st
            centers = list
            announcements = anns
            if (globalRenderUrl.isBlank()) {
                globalRenderUrl = list.firstOrNull { it.center.renderPortalUrl.isNotBlank() }?.center?.renderPortalUrl
                    ?: defaultRenderUrl
            }
        }.onFailure { err ->
            loadError = err.localizedMessage ?: "Super Admin ma'lumotlarini yuklashda xatolik"
        }
        isLoading = false
    }

    val filteredCenters = remember(centers, searchQuery, statusFilter) {
        centers.filter { item ->
            val matchesFilter = when (statusFilter) {
                SuperAdminFilter.ALL -> true
                SuperAdminFilter.ACTIVE -> !item.center.status.equals("SUSPENDED", ignoreCase = true)
                SuperAdminFilter.SUSPENDED -> item.center.status.equals("SUSPENDED", ignoreCase = true)
            }
            val q = searchQuery.trim()
            val matchesSearch = q.isBlank() ||
                item.center.name.contains(q, ignoreCase = true) ||
                item.center.id.contains(q, ignoreCase = true) ||
                item.center.plan.contains(q, ignoreCase = true)
            matchesFilter && matchesSearch
        }
    }

    val portalBaseUrl = globalRenderUrl.ifBlank {
        centers.firstOrNull { it.center.renderPortalUrl.isNotBlank() }?.center?.renderPortalUrl
            ?: defaultRenderUrl
    }

    if (showSuperChat) {
        SuperAdminChatScreen(onBack = { showSuperChat = false })
    } else WinterFrostBackdrop(showSnow = true) {
        if (showBilling) {
            SuperBillingDialog(
                onDismiss = { showBilling = false },
                onShowMessage = ::showMessage
            )
        }

        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showSuperChat = true },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White,
                    icon = { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null) },
                    text = { Text("Xabarlar") }
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TalimTopBar(
                    title = "Asosiy Super Admin Kabineti",
                    isOnline = isOnline,
                    onSyncClick = { refreshTick++ },
                    isSyncing = isLoading || isMutating,
                    themeMode = themeMode,
                    onSelectThemeMode = onSelectThemeMode
                )
            }
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                val isDesktop = maxWidth >= 840.dp

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1200.dp),
                        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 40.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Hero KPI Banner + Quick Actions
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .softNeumorphic(cornerRadius = 24.dp, accentGlow = FrostCyanGlow)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(Brush.linearGradient(listOf(PrimaryBlueDark, PrimaryBlue, SecondarySky)))
                                    .padding(18.dp)
                            ) {
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                            Icon(
                                                Icons.Default.AdminPanelSettings,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(30.dp)
                                            )
                                            Spacer(Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = "Markazlar va Platforma Boshqaruvi",
                                                    style = MaterialTheme.typography.titleLarge,
                                                    color = Color.White,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "Neon PostgreSQL + Render Veb Portal global boshqaruvi",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.9f)
                                                )
                                            }
                                        }
                                        IconButton(onClick = { refreshTick++ }) {
                                            Icon(Icons.Default.Refresh, contentDescription = "Yangilash", tint = Color.White)
                                        }
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        SuperMetricTile("Markazlar", "${stats.activeCenters}/${stats.totalCenters} faol")
                                        SuperMetricTile("O'quvchilar", "${stats.totalStudents} nafar")
                                        SuperMetricTile("O'qituvchilar", "${stats.totalTeachers} nafar")
                                        SuperMetricTile("Test urinishlari", "${stats.totalAttempts} ta")
                                        SuperMetricTile("Umumiy tushum", formatSoum(stats.totalRevenue))
                                    }

                                    Spacer(Modifier.height(14.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { showBilling = true },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f))
                                        ) {
                                            Text("Tariflar va to'lov", maxLines = 1)
                                        }
                                        Button(
                                            onClick = { showCreateCenterDialog = true },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color.White,
                                                contentColor = PrimaryBlueDark
                                            ),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("super_admin_add_center_btn")
                                        ) {
                                            Icon(Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Yangi markaz qo'shish", maxLines = 1)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                if (AppUpdateChecker.isSafeHttpsUrl(portalBaseUrl)) {
                                                    if (!AppUpdateChecker.openUpdateInBrowser(context, portalBaseUrl)) {
                                                        showMessage("Brauzerni ochib bo'lmadi.")
                                                    }
                                                } else {
                                                    showMessage("Render veb portal havolasini quyidagi OTA bo'limiga kiriting (https://...).")
                                                }
                                            },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("super_admin_open_web_btn")
                                        ) {
                                            Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Render veb portalini ochish", maxLines = 1)
                                        }
                                    }
                                }
                            }
                        }

                        if (isLoading && centers.isEmpty()) {
                            item {
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                        Spacer(Modifier.width(10.dp))
                                        Text("Barcha markazlar yuklanmoqda...")
                                    }
                                }
                            }
                        } else if (!loadError.isNullOrBlank()) {
                            item {
                                CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = ErrorRed) {
                                    Text(loadError!!, color = ErrorRed)
                                    Spacer(Modifier.height(10.dp))
                                    ModernPrimaryButton(
                                        text = "Qayta yuklash",
                                        icon = Icons.Default.Refresh,
                                        onClick = { refreshTick++ }
                                    )
                                }
                            }
                        }

                        // 2. Search & Status Filters
                        item {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    label = { Text("Markaz nomi, ID yoki tarif bo'yicha qidirish") },
                                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Tozalash")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("super_admin_search_input")
                                )
                                Spacer(Modifier.height(8.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    SuperAdminFilter.entries.forEach { f ->
                                        FilterChip(
                                            selected = statusFilter == f,
                                            onClick = { statusFilter = f },
                                            label = { Text(f.labelUz) }
                                        )
                                    }
                                }
                            }
                        }

                        // 3. Centers List (2-column grid on Desktop >= 840dp)
                        if (filteredCenters.isEmpty() && !isLoading) {
                            item {
                                EmptyStateCard(
                                    title = "Markazlar topilmadi",
                                    subtitle = "Yangi markaz qo'shing yoki qidiruv filtrini tozalang."
                                )
                            }
                        } else if (isDesktop) {
                            val pairs = filteredCenters.chunked(2)
                            items(pairs) { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowItems.forEach { overview ->
                                        Box(modifier = Modifier.weight(1f)) {
                                            SuperAdminCenterCard(
                                                overview = overview,
                                                isMutating = isMutating,
                                                onToggleActive = { active ->
                                                    scope.launch {
                                                        isMutating = true
                                                        val c = overview.center
                                                        val nextStatus = if (active) "ACTIVE" else "SUSPENDED"
                                                        val res = repository.updateCenterBySuperAdmin(
                                                            centerId = c.id,
                                                            status = nextStatus,
                                                            plan = c.plan,
                                                            maxStudents = c.maxStudents,
                                                            renderPortalUrl = c.renderPortalUrl,
                                                            latestVersionCode = c.latestAppVersionCode,
                                                            latestVersionName = c.latestAppVersionName,
                                                            updateDownloadUrl = c.updateDownloadUrl,
                                                            githubRepo = c.githubUpdateRepo
                                                        )
                                                        isMutating = false
                                                        res.onSuccess {
                                                            showMessage("${c.name}: holat ${if (active) "Faol" else "To'xtatilgan"} ga o'zgartirildi.")
                                                            refreshTick++
                                                        }.onFailure { err ->
                                                            showMessage(err.localizedMessage ?: "Xatolik")
                                                        }
                                                    }
                                                },
                                                onEdit = { editingCenter = overview },
                                                onResetKey = { resetKeyTarget = overview },
                                                onDelete = { deleteTarget = overview },
                                                onToggleKeep = { k ->
                                                    scope.launch {
                                                        isMutating = true
                                                        val res = repository.setCenterKeepForeverBySuperAdmin(overview.center.id, k)
                                                        isMutating = false
                                                        res.onSuccess {
                                                            showMessage("${overview.center.name}: ${if (k) "avto tozalashdan himoyalandi" else "avto tozalash yoqildi"}.")
                                                            refreshTick++
                                                        }.onFailure { err ->
                                                            showMessage(err.localizedMessage ?: "Xatolik")
                                                        }
                                                    }
                                                },
                                                onToggleVerified = { v ->
                                                    scope.launch {
                                                        isMutating = true
                                                        val res = repository.setCenterVerifiedBySuperAdmin(overview.center.id, v)
                                                        isMutating = false
                                                        res.onSuccess {
                                                            showMessage("${overview.center.name}: ${if (v) "tasdiqlandi (galichka)" else "belgi olib tashlandi"}.")
                                                            refreshTick++
                                                        }.onFailure { err ->
                                                            showMessage(err.localizedMessage ?: "Xatolik")
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        } else {
                            items(filteredCenters, key = { it.center.id }) { overview ->
                                SuperAdminCenterCard(
                                    overview = overview,
                                    isMutating = isMutating,
                                    onToggleActive = { active ->
                                        scope.launch {
                                            isMutating = true
                                            val c = overview.center
                                            val nextStatus = if (active) "ACTIVE" else "SUSPENDED"
                                            val res = repository.updateCenterBySuperAdmin(
                                                centerId = c.id,
                                                status = nextStatus,
                                                plan = c.plan,
                                                maxStudents = c.maxStudents,
                                                renderPortalUrl = c.renderPortalUrl,
                                                latestVersionCode = c.latestAppVersionCode,
                                                latestVersionName = c.latestAppVersionName,
                                                updateDownloadUrl = c.updateDownloadUrl,
                                                githubRepo = c.githubUpdateRepo
                                            )
                                            isMutating = false
                                            res.onSuccess {
                                                showMessage("${c.name}: holat ${if (active) "Faol" else "To'xtatilgan"} ga o'zgartirildi.")
                                                refreshTick++
                                            }.onFailure { err ->
                                                showMessage(err.localizedMessage ?: "Xatolik")
                                            }
                                        }
                                    },
                                    onEdit = { editingCenter = overview },
                                    onResetKey = { resetKeyTarget = overview },
                                    onDelete = { deleteTarget = overview },
                                    onToggleKeep = { k ->
                                        scope.launch {
                                            isMutating = true
                                            val res = repository.setCenterKeepForeverBySuperAdmin(overview.center.id, k)
                                            isMutating = false
                                            res.onSuccess {
                                                showMessage("${overview.center.name}: ${if (k) "avto tozalashdan himoyalandi" else "avto tozalash yoqildi"}.")
                                                refreshTick++
                                            }.onFailure { err ->
                                                showMessage(err.localizedMessage ?: "Xatolik")
                                            }
                                        }
                                    },
                                    onToggleVerified = { v ->
                                        scope.launch {
                                            isMutating = true
                                            val res = repository.setCenterVerifiedBySuperAdmin(overview.center.id, v)
                                            isMutating = false
                                            res.onSuccess {
                                                showMessage("${overview.center.name}: ${if (v) "tasdiqlandi (galichka)" else "belgi olib tashlandi"}.")
                                                refreshTick++
                                            }.onFailure { err ->
                                                showMessage(err.localizedMessage ?: "Xatolik")
                                            }
                                        }
                                    }
                                )
                            }
                        }

                        // 4. Global OTA & Announcement Panels (side-by-side on Desktop)
                        item {
                            val otaCard: @Composable () -> Unit = {
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = PrimaryBlue)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Global APK va Render Portal tarqatish",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = globalRenderUrl,
                                        onValueChange = { globalRenderUrl = it },
                                        label = { Text("Render Veb Portal URL (https://...)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = otaGithubRepo,
                                        onValueChange = { otaGithubRepo = it },
                                        label = { Text("GitHub ombori (user/repo)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = otaVerCode,
                                            onValueChange = { otaVerCode = it.filter { ch -> ch.isDigit() } },
                                            label = { Text("Versiya kodi") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = otaVerName,
                                            onValueChange = { otaVerName = it },
                                            label = { Text("Versiya (mas. 2.1)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = otaDownloadUrl,
                                        onValueChange = { otaDownloadUrl = it },
                                        label = { Text("Yangi APK havolasi (https://...)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = otaNotes,
                                        onValueChange = { otaNotes = it },
                                        label = { Text("Yangilanish izohi") },
                                        minLines = 2,
                                        maxLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    ModernPrimaryButton(
                                        text = "Barcha markazlarga qo'llash",
                                        enabled = !isMutating,
                                        isLoading = isMutating,
                                        onClick = {
                                            scope.launch {
                                                isMutating = true
                                                val res = repository.pushGlobalOtaToAllCenters(
                                                    latestVersionCode = otaVerCode.toLongOrNull() ?: 0L,
                                                    latestVersionName = otaVerName,
                                                    downloadUrl = otaDownloadUrl,
                                                    updateNotes = otaNotes,
                                                    githubRepo = otaGithubRepo,
                                                    renderPortalUrl = globalRenderUrl
                                                )
                                                isMutating = false
                                                res.onSuccess { count ->
                                                    showMessage("$count ta markazga OTA va Render URL yangilandi.")
                                                    refreshTick++
                                                }.onFailure { err ->
                                                    showMessage(err.localizedMessage ?: "Xatolik")
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("super_admin_push_ota_btn")
                                    )
                                }
                            }

                            val announcementCard: @Composable () -> Unit = {
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.Campaign, contentDescription = null, tint = PrimaryBlue)
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Global platforma e'loni",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = annTitle,
                                        onValueChange = { annTitle = it },
                                        label = { Text("E'lon sarlavhasi") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(
                                        value = annMessage,
                                        onValueChange = { annMessage = it },
                                        label = { Text("Barcha markazlarga xabar") },
                                        minLines = 2,
                                        maxLines = 4,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("ALL", "STARTER", "PRO", "ENTERPRISE").forEach { plan ->
                                            FilterChip(
                                                selected = annTargetPlan == plan,
                                                onClick = { annTargetPlan = plan },
                                                label = { Text(if (plan == "ALL") "Barcha tariflar" else plan) }
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    ModernPrimaryButton(
                                        text = "Global e'lon yuborish",
                                        icon = Icons.AutoMirrored.Filled.Send,
                                        enabled = !isMutating,
                                        isLoading = isMutating,
                                        onClick = {
                                            scope.launch {
                                                isMutating = true
                                                val res = repository.publishGlobalAnnouncement(
                                                    title = annTitle,
                                                    message = annMessage,
                                                    targetPlan = annTargetPlan,
                                                    alsoNotifyCenters = true
                                                )
                                                isMutating = false
                                                res.onSuccess {
                                                    annTitle = ""
                                                    annMessage = ""
                                                    showMessage("Global e'lon barcha faol markazlarga yuborildi.")
                                                    refreshTick++
                                                }.onFailure { err ->
                                                    showMessage(err.localizedMessage ?: "Xatolik")
                                                }
                                            }
                                        },
                                        modifier = Modifier.testTag("super_admin_publish_announcement_btn")
                                    )
                                    if (announcements.isNotEmpty()) {
                                        Spacer(Modifier.height(10.dp))
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        Spacer(Modifier.height(8.dp))
                                        Text("So'nggi e'lonlar", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Spacer(Modifier.height(6.dp))
                                        announcements.take(4).forEach { ann ->
                                            val dt = if (ann.createdAtEpoch > 0L) {
                                                SimpleDateFormat("dd.MM HH:mm", Locale.US).format(Date(ann.createdAtEpoch * 1000L))
                                            } else ""
                                            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                                                Text("${ann.title} (${ann.targetPlan}) • $dt", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                                                Text(ann.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                    }
                                }
                            }

                            if (isDesktop) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(modifier = Modifier.weight(1f)) { otaCard() }
                                    Box(modifier = Modifier.weight(1f)) { announcementCard() }
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    otaCard()
                                    announcementCard()
                                }
                            }
                        }

                        // 5. Sign Out
                        item {
                            ModernDangerButton(
                                text = "Super Admin kabinetidan chiqish",
                                icon = Icons.AutoMirrored.Filled.Logout,
                                onClick = onSignOut,
                                modifier = Modifier.testTag("super_admin_sign_out_btn")
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreateCenterDialog) {
        var name by remember { mutableStateOf("") }
        var adminCode by remember { mutableStateOf("") }
        var plan by remember { mutableStateOf("PRO") }
        var maxStudents by remember { mutableStateOf("500") }
        var planId by remember { mutableStateOf("") }
        LaunchedEffect(tariffs) {
            if (planId.isBlank()) tariffs.firstOrNull { it.recommended }?.let { t ->
                planId = t.id; plan = t.name; maxStudents = t.maxStudents.toString()
            }
        }
        var portalUrl by remember { mutableStateOf(portalBaseUrl) }

        AlertDialog(
            onDismissRequest = { showCreateCenterDialog = false },
            title = { Text("Yangi o'quv markazi yaratish") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Markaz nomi *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = adminCode,
                        onValueChange = { adminCode = it },
                        label = { Text("Boshlang'ich Admin kodi (kam. 6 belgi) *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TariffPlanPicker(
                        tariffs = tariffs,
                        selectedId = planId,
                        onSelect = { t -> planId = t.id; plan = t.name; maxStudents = t.maxStudents.toString() }
                    )
                    OutlinedTextField(
                        value = maxStudents,
                        onValueChange = { maxStudents = it.filter { ch -> ch.isDigit() } },
                        label = { Text("O'quvchi limiti") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = portalUrl,
                        onValueChange = { portalUrl = it },
                        label = { Text("Render Veb Portal URL (ixtiyoriy)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            isMutating = true
                            val res = repository.createCenterBySuperAdmin(
                                centerName = name,
                                adminCode = adminCode,
                                plan = plan,
                                planId = planId,
                                maxStudents = maxStudents.toLongOrNull() ?: 500L,
                                renderPortalUrl = portalUrl
                            )
                            isMutating = false
                            res.onSuccess { created ->
                                showCreateCenterDialog = false
                                showMessage("${created.name} muvaffaqiyatli yaratildi.")
                                refreshTick++
                            }.onFailure { err ->
                                showMessage(err.localizedMessage ?: "Markaz yaratishda xatolik")
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Yaratish") }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateCenterDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Bekor qilish") }
            }
        )
    }

    editingCenter?.let { target ->
        val c = target.center
        var plan by remember(c.id) { mutableStateOf(c.plan.ifBlank { "PRO" }) }
        var maxStudents by remember(c.id) { mutableStateOf(c.maxStudents.toString()) }
        var planId by remember(c.id) { mutableStateOf(c.planId) }
        var portalUrl by remember(c.id) { mutableStateOf(c.renderPortalUrl) }
        var verCode by remember(c.id) { mutableStateOf(c.latestAppVersionCode.toString()) }
        var verName by remember(c.id) { mutableStateOf(c.latestAppVersionName) }
        var dlUrl by remember(c.id) { mutableStateOf(c.updateDownloadUrl) }
        var ghRepo by remember(c.id) { mutableStateOf(c.githubUpdateRepo) }

        AlertDialog(
            onDismissRequest = { editingCenter = null },
            title = { Text("${c.name} — Sozlamalar") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TariffPlanPicker(
                        tariffs = tariffs,
                        selectedId = planId,
                        onSelect = { t -> planId = t.id; plan = t.name; maxStudents = t.maxStudents.toString() }
                    )
                    OutlinedTextField(
                        value = maxStudents,
                        onValueChange = { maxStudents = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Maksimal o'quvchilar") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = portalUrl,
                        onValueChange = { portalUrl = it },
                        label = { Text("Render Veb Portal URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = ghRepo,
                        onValueChange = { ghRepo = it },
                        label = { Text("GitHub ombori (user/repo)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = verCode,
                            onValueChange = { verCode = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Versiya kodi") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = verName,
                            onValueChange = { verName = it },
                            label = { Text("Versiya nomi") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = dlUrl,
                        onValueChange = { dlUrl = it },
                        label = { Text("APK havolasi (https://...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            isMutating = true
                            val res = repository.updateCenterBySuperAdmin(
                                centerId = c.id,
                                status = c.status,
                                plan = plan,
                                planId = planId,
                                maxStudents = maxStudents.toLongOrNull() ?: 500L,
                                renderPortalUrl = portalUrl,
                                latestVersionCode = verCode.toLongOrNull() ?: 0L,
                                latestVersionName = verName,
                                updateDownloadUrl = dlUrl,
                                githubRepo = ghRepo
                            )
                            isMutating = false
                            res.onSuccess {
                                editingCenter = null
                                showMessage("${c.name} sozlamalari saqlandi.")
                                refreshTick++
                            }.onFailure { err ->
                                showMessage(err.localizedMessage ?: "Saqlashda xatolik")
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Saqlash") }
            },
            dismissButton = {
                TextButton(
                    onClick = { editingCenter = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Bekor qilish") }
            }
        )
    }

    deleteTarget?.let { target ->
        var typed by remember(target.center.id) { mutableStateOf("") }
        var deleting by remember(target.center.id) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { if (!deleting) deleteTarget = null },
            title = { Text("Markazni o'chirish", fontWeight = FontWeight.Bold, color = ErrorRed) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "\"${target.center.name}\" markazi va uning barcha o'quvchilari, ustozlari, davomat, uy vazifa, test, to'lov va chat ma'lumotlari butunlay o'chadi. Bu qaytarib bo'lmaydi.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text("Tasdiq uchun markaz nomini aniq yozing:", style = MaterialTheme.typography.labelMedium)
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        singleLine = true,
                        placeholder = { Text(target.center.name) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !deleting && typed.trim() == target.center.name.trim(),
                    onClick = {
                        deleting = true
                        scope.launch {
                            val res = repository.deleteCenterBySuperAdmin(target.center.id, typed.trim())
                            deleting = false
                            deleteTarget = null
                            res.onSuccess {
                                showMessage("${target.center.name} markazi o'chirildi.")
                                refreshTick++
                            }.onFailure { err ->
                                showMessage(err.localizedMessage ?: "O'chirib bo'lmadi")
                            }
                        }
                    }
                ) { Text("O'chirish", color = ErrorRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }, enabled = !deleting) { Text("Bekor qilish") }
            }
        )
    }

    resetKeyTarget?.let { target ->
        val c = target.center
        var nextAdminCode by remember(c.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { resetKeyTarget = null },
            title = { Text("${c.name} — Admin kodini tiklash") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Eski Admin kodi darhol bekor qilinadi va yangi kod bilan almashtiriladi.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = nextAdminCode,
                        onValueChange = { nextAdminCode = it },
                        label = { Text("Yangi Admin kodi (kamida 4 belgi)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        scope.launch {
                            isMutating = true
                            val res = repository.resetCenterAdminKeyBySuperAdmin(
                                centerId = c.id,
                                centerName = c.name,
                                ownerUid = c.ownerUid,
                                newAdminCode = nextAdminCode
                            )
                            isMutating = false
                            res.onSuccess {
                                resetKeyTarget = null
                                showMessage("${c.name} uchun yangi Admin kodi saqlandi.")
                                refreshTick++
                            }.onFailure { err ->
                                showMessage(err.localizedMessage ?: "Kod tiklashda xatolik")
                            }
                        }
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Tiklash") }
            },
            dismissButton = {
                TextButton(
                    onClick = { resetKeyTarget = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Bekor qilish") }
            }
        )
    }
}

@Composable
private fun SuperMetricTile(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.82f))
        Text(value, style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle), color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuperAdminCenterCard(
    overview: CenterGlobalOverview,
    isMutating: Boolean,
    onToggleActive: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onResetKey: () -> Unit,
    onToggleVerified: (Boolean) -> Unit = {},
    onToggleKeep: (Boolean) -> Unit = {},
    onDelete: () -> Unit = {}
) {
    val c = overview.center
    val isActive = !c.status.equals("SUSPENDED", ignoreCase = true)
    CleanCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("super_admin_center_card_${c.id}"),
        accentGlow = if (isActive) PrimaryBlue else ErrorRed
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "ID: ${c.id} • Limit: ${overview.studentCount}/${c.maxStudents}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatusPill(
                    text = c.plan.ifBlank { "PRO" },
                    containerColor = PrimaryContainerBlue,
                    contentColor = PrimaryBlue
                )
                StatusPill(
                    text = if (isActive) "Faol" else "To'xtatilgan",
                    containerColor = if (isActive) SuccessContainer else ErrorContainer,
                    contentColor = if (isActive) SuccessGreen else ErrorRed
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (overview.verified) "✓ Tasdiqlangan markaz (ko'k belgi)" else "Tasdiqlanmagan",
                style = MaterialTheme.typography.labelMedium,
                color = if (overview.verified) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = { onToggleVerified(!overview.verified) },
                enabled = !isMutating
            ) {
                Text(if (overview.verified) "Belgini olib tashlash" else "Tasdiqlash (galichka)")
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (overview.keepForever) "Avto tozalashdan himoyalangan" else "Avto tozalash mumkin (7 kun faolsiz bepul)",
                style = MaterialTheme.typography.labelMedium,
                color = if (overview.keepForever) PrimaryBlue else MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = { onToggleKeep(!overview.keepForever) },
                enabled = !isMutating
            ) {
                Text(if (overview.keepForever) "Himoyani olib tashlash" else "Himoyalash")
            }
        }
        TextButton(
            onClick = onDelete,
            enabled = !isMutating,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("Markazni o'chirish", color = ErrorRed)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("O'quvchilar", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${overview.studentCount}", style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
            Column {
                Text("Ustoz / Guruh", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${overview.teacherCount} / ${overview.groupCount}", style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Tushum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatSoum(overview.collectedRevenue), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, color = SuccessGreen)
            }
        }
        if (c.renderPortalUrl.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("Portal: ${c.renderPortalUrl}", style = MaterialTheme.typography.labelSmall, color = PrimaryBlue)
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Spacer(Modifier.height(6.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (isActive) "Faol" else "Bloklangan", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(6.dp))
                Switch(
                    checked = isActive,
                    enabled = !isMutating,
                    onCheckedChange = onToggleActive
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ModernToolbarButton(
                    text = "Kod",
                    icon = Icons.Default.Key,
                    tone = ToolbarButtonTone.OUTLINED,
                    enabled = !isMutating,
                    onClick = onResetKey
                )
                ModernToolbarButton(
                    text = "Tahrir",
                    icon = Icons.Default.Edit,
                    tone = ToolbarButtonTone.PRIMARY,
                    enabled = !isMutating,
                    onClick = onEdit
                )
            }
        }
    }
}

/** Tarif kartochkalari: nom, narx, o'quvchi limiti va imkoniyatlar. Tanlangan tarif ajralib turadi. */
@Composable
private fun TariffPlanPicker(
    tariffs: List<BillingRepository.Tariff>,
    selectedId: String,
    onSelect: (BillingRepository.Tariff) -> Unit
) {
    if (tariffs.isEmpty()) {
        Text(
            text = "Tariflar yuklanmoqda yoki hali yaratilmagan.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tariffs.forEach { t ->
            val selected = t.id == selectedId
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(t) }
                    .testTag("tariff_card_${t.id}"),
                shape = RoundedCornerShape(16.dp),
                color = if (selected) PrimaryContainerBlue else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    if (selected) 2.dp else 1.dp,
                    if (selected) PrimaryBlue else MaterialTheme.colorScheme.outlineVariant
                ),
                shadowElevation = if (selected) 4.dp else 0.dp
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(t.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (t.recommended) {
                                Spacer(Modifier.width(6.dp))
                                StatusPill(text = "TAVSIYA", containerColor = PrimaryBlue, contentColor = Color.White)
                            }
                        }
                        if (selected) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = PrimaryBlue)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val priceText = if (t.isFree || t.priceUzs == 0L) {
                        "Bepul"
                    } else {
                        formatSoum(t.priceUzs.toDouble()) + if (t.durationDays > 0) " / ${t.durationDays} kun" else ""
                    }
                    Text(priceText, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryBlue)
                    Text(
                        text = "${t.maxStudents} tagacha o'quvchi",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    t.features.split("\n", ",").map { it.trim() }.filter { it.isNotEmpty() }.take(4).forEach { f ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 3.dp)) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(f, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }
}
