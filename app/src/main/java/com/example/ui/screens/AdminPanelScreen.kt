package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.model.AssessmentTest
import com.example.domain.model.StudentRecord
import com.example.domain.model.StudyGroup
import com.example.domain.model.TeacherKpiSummary
import com.example.domain.model.TeacherRecord
import com.example.domain.portal.PortalCredentialsGenerator
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ModernIconSquircleButton
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.ModernToolbarButton
import com.example.ui.components.StatusPill
import com.example.ui.components.ToolbarButtonTone
import com.example.ui.components.formatSoum
import com.example.ui.components.sharePlainTextSafely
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
import com.example.BuildConfig
import com.example.domain.update.AppUpdateChecker
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import java.util.Locale

private enum class AdminSectionTab(val labelUz: String) {
    TEACHERS("O'qituvchilar"),
    GROUPS_STUDENTS("Guruh & O'quvchi"),
    KPI_PAYROLL("Moliya & KPI"),
    CENTER_SECURITY("Markaz & Xavfsizlik")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    data: SessionData,
    onSaveTeacher: (
        existing: TeacherRecord?,
        fullName: String,
        phone: String,
        subject: String,
        salaryPercent: Double,
        canManageStudents: Boolean,
        canManageTests: Boolean,
        canManagePayments: Boolean,
        assignedGroupIds: List<String>,
        customLogin: String,
        customCode: String
    ) -> Unit,
    onRegenerateTeacherCode: (TeacherRecord) -> Unit,
    onToggleTeacherActive: (TeacherRecord, Boolean) -> Unit,
    onDeleteTeacher: (TeacherRecord) -> Unit,
    onDeleteGroup: (String) -> Unit = {},
    onDeleteTest: (String) -> Unit = {},
    onTransferStudent: (StudentRecord, StudyGroup) -> Unit = { _, _ -> },
    onSaveWeights: (String, Int, Int, Int, Boolean) -> Unit = { _, _, _, _, _ -> },
    onSyncAllPortals: () -> Unit = {},
    onSaveUpdateConfig: (Long, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onSendBroadcast: (title: String, message: String) -> Unit,
    onSendPayrollNotification: (TeacherKpiSummary) -> Unit = {},
    onBuildInviteText: (TeacherRecord) -> String,
    onUpdateAdminCode: (String) -> Unit = {},
    onShowMessage: (String) -> Unit,
    onAssignStudentsToTeacher: (List<String>, String) -> Unit = { _, _ -> }
) {
    if (!data.isAdmin) {
        Box(modifier = Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            EmptyStateCard(
                title = "Faqat administrator uchun",
                subtitle = "Ushbu bo'lim faqat markaz rahbari (administrator) tomonidan boshqariladi."
            )
        }
        return
    }

    var selectedTab by remember { mutableStateOf(AdminSectionTab.TEACHERS) }
    var showEditorDialog by remember { mutableStateOf(false) }
    var editingTeacher by remember { mutableStateOf<TeacherRecord?>(null) }
    var deleteConfirmTeacher by remember { mutableStateOf<TeacherRecord?>(null) }
    var deleteConfirmGroup by remember { mutableStateOf<StudyGroup?>(null) }
    var deleteConfirmTest by remember { mutableStateOf<AssessmentTest?>(null) }
    var transferTargetStudent by remember { mutableStateOf<StudentRecord?>(null) }
    var selectedFilterTeacherId by remember { mutableStateOf<String?>(null) }
    var broadcastTitle by remember { mutableStateOf("") }
    var broadcastMessage by remember { mutableStateOf("") }
    var newAdminCode by remember { mutableStateOf("") }
    var showAdminCode by remember { mutableStateOf(false) }
    var showGradeTable by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    val pushScope = androidx.compose.runtime.rememberCoroutineScope()

    var centerName by remember(data.center.name) { mutableStateOf(data.center.name) }
    var testW by remember(data.center.testWeight) { mutableStateOf(data.center.testWeight.toString()) }
    var hwW by remember(data.center.homeworkWeight) { mutableStateOf(data.center.homeworkWeight.toString()) }
    var parentPortal by remember(data.center.parentPortalEnabled) { mutableStateOf(data.center.parentPortalEnabled) }

    var githubUpdateRepo by remember(data.center.githubUpdateRepo) { mutableStateOf(data.center.githubUpdateRepo) }
    var latestVerCode by remember(data.center.latestAppVersionCode) {
        mutableStateOf(if (data.center.latestAppVersionCode > 0L) data.center.latestAppVersionCode.toString() else "")
    }
    var latestVerName by remember(data.center.latestAppVersionName) { mutableStateOf(data.center.latestAppVersionName) }
    var updateDownloadUrl by remember(data.center.updateDownloadUrl) { mutableStateOf(data.center.updateDownloadUrl) }
    var updateNotes by remember(data.center.updateNotes) { mutableStateOf(data.center.updateNotes) }

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    val activeClaimedCount = remember(data.teachers) { data.teachers.count { it.active && it.isClaimedByTeacher() } }
    val pendingCount = remember(data.teachers) { data.teachers.count { it.active && !it.isClaimedByTeacher() } }
    val monthKey = remember { MainViewModel.currentMonthKey() }
    val finance = remember(data.students, data.payments, data.teacherKpis, monthKey) {
        MainViewModel.computeAdminFinanceSummary(data.students, data.payments, data.teacherKpis, monthKey)
    }
    // Og'ir hisoblar bir marta, ma'lumot o'zgarganda qayta hisoblanadi
    val ownerUid = data.center.ownerUid
    val unassignedCount = remember(data.students, ownerUid) {
        data.students.count { s -> s.teacherUid.isBlank() || s.teacherUid == ownerUid || s.teacherUid.startsWith("admin_") }
    }
    val teacherLoadRows = remember(data.teachers, data.students, data.groups, ownerUid) {
        val rows = data.teachers.filter { it.active }.map { t ->
            Triple(
                t.fullName.ifBlank { "Ustoz" },
                data.students.count { it.teacherUid == t.teacherUid },
                data.groups.count { it.teacherUid == t.teacherUid }
            )
        }
        (rows + Triple("Admin (ustozsiz)", unassignedCount, data.groups.count { it.teacherUid == ownerUid }))
            .sortedByDescending { it.second }
    }
    val analyticsByGroup = remember(data.studentAnalytics) {
        data.studentAnalytics.groupBy { it.student.groupId }
    }
    val filteredGroups = remember(data.groups, data.teachers, selectedFilterTeacherId) {
        if (selectedFilterTeacherId == null) {
            data.groups
        } else {
            val target = data.teachers.firstOrNull { it.id == selectedFilterTeacherId }
            data.groups.filter { grp ->
                grp.assignedTeacherId == selectedFilterTeacherId ||
                    (target != null && (grp.id in target.assignedGroupIds || (target.isClaimedByTeacher() && grp.teacherUid == target.teacherUid)))
            }
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (selectedTab == AdminSectionTab.TEACHERS) {
                FloatingActionButton(
                    onClick = {
                        editingTeacher = null
                        showEditorDialog = true
                    },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("admin_add_teacher_fab")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = "O'qituvchi qo'shish")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Admin Hero Summary
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .softNeumorphic(cornerRadius = 22.dp, accentGlow = FrostCyanGlow)
                        .clip(RoundedCornerShape(22.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0B2A6F), PrimaryBlue, Color(0xFF22D3EE))
                            )
                        )
                        .padding(18.dp)
                ) {
                    SnowOverlay(modifier = Modifier.matchParentSize())
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Administrator Boshqaruv Paneli",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${data.center.name} • To'liq markaz nazorati",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.88f)
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AdminHeroMetric("O'qituvchilar", "${data.teachers.size} ta")
                            AdminHeroMetric("Ulangan / Kutish", "$activeClaimedCount / $pendingCount")
                            AdminHeroMetric("Guruh / O'quvchi", "${data.groups.size} / ${data.students.size}")
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AdminHeroMetric("Oylik tushum", formatSoum(finance.totalCollectedRevenue))
                            AdminHeroMetric("Ustozlar oyligi", formatSoum(finance.totalTeacherSalaries))
                            AdminHeroMetric("Sof foyda", formatSoum(finance.netCenterProfit))
                        }
                    }
                }
            }

            // Section Filter Chips (yuqori ko'tarilgan konteynerda)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                LazyRow(
                    modifier = Modifier.padding(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(AdminSectionTab.entries, key = { it.name }) { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.labelUz) },
                            modifier = Modifier.testTag("admin_tab_${tab.name}")
                        )
                    }
                }
                }
            }

            when (selectedTab) {
                AdminSectionTab.TEACHERS -> {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "O'qituvchilar va kirish kodlari",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Har bir o'qituvchiga alohida login, kirish kodi, guruhlar va huquqlar bering.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                ModernToolbarButton(
                                    text = "Qo'shish",
                                    icon = Icons.Default.PersonAdd,
                                    tone = ToolbarButtonTone.PRIMARY,
                                    onClick = {
                                        editingTeacher = null
                                        showEditorDialog = true
                                    },
                                    modifier = Modifier.testTag("admin_add_teacher_btn")
                                )
                            }
                        }
                    }

                    if (data.teachers.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "O'qituvchilar hali qo'shilmagan",
                                subtitle = "\"Qo'shish\" tugmasini bosing — avtomatik login va kirish kodi yaratiladi. O'qituvchi kirish oynasida shu kod bilan o'z paneliga kiradi."
                            )
                        }
                    } else {
                        items(data.teachers, key = { it.id }) { teacher ->
                            val assignedGroups = data.groups.filter {
                                it.assignedTeacherId == teacher.id || it.id in teacher.assignedGroupIds
                            }
                            TeacherAdminCard(
                                teacher = teacher,
                                assignedGroups = assignedGroups,
                                onCopyCreds = {
                                    clipboardManager.setText(
                                        AnnotatedString("Login: ${teacher.portalLogin}\nKirish kodi: ${teacher.portalCode}")
                                    )
                                    onShowMessage("Login va kirish kodi nusxalandi.")
                                },
                                onShareInvite = {
                                    val text = onBuildInviteText(teacher)
                                    val shared = sharePlainTextSafely(
                                        context = context,
                                        subject = "TA'LIM NAZORATI — O'qituvchi kirish kodi",
                                        chooserTitle = "O'qituvchiga yuborish",
                                        text = text
                                    )
                                    if (!shared) {
                                        clipboardManager.setText(AnnotatedString(text))
                                        onShowMessage("Matn nusxalandi — Telegram yoki SMS orqali yuborishingiz mumkin.")
                                    }
                                },
                                onRegenerateCode = { onRegenerateTeacherCode(teacher) },
                                onEdit = {
                                    editingTeacher = teacher
                                    showEditorDialog = true
                                },
                                onToggleActive = { active -> onToggleTeacherActive(teacher, active) },
                                onDelete = { deleteConfirmTeacher = teacher }
                            )
                        }
                    }
                }

                AdminSectionTab.GROUPS_STUDENTS -> {
                    item {
                        var showAssign by remember { mutableStateOf(false) }
                        val unassigned = unassignedCount
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Text("O'quvchilarni ustozga biriktirish", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Biriktirilmagan o'quvchilar: $unassigned ta",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            ModernPrimaryButton(
                                text = "Biriktirishni ochish",
                                onClick = { showAssign = true },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (showAssign) {
                                StudentTeacherAssignDialog(
                                    students = data.students,
                                    teachers = data.teachers,
                                    groups = data.groups,
                                    adminUid = data.center.ownerUid,
                                    onDismiss = { showAssign = false },
                                    onAssign = { ids, uid ->
                                        onAssignStudentsToTeacher(ids, uid)
                                        showAssign = false
                                    }
                                )
                            }
                        }
                    }
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Ustozlar yuklamasi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            teacherLoadRows.forEach { (name, studentCount, groupCount) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "$studentCount o'quvchi • $groupCount guruh",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "O'qituvchilar bo'yicha guruh nazorati",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = selectedFilterTeacherId == null,
                                    onClick = { selectedFilterTeacherId = null },
                                    label = { Text("Barchasi (${data.groups.size})") }
                                )
                                data.teachers.forEach { t ->
                                    FilterChip(
                                        selected = selectedFilterTeacherId == t.id,
                                        onClick = { selectedFilterTeacherId = t.id },
                                        label = { Text(t.fullName) }
                                    )
                                }
                            }
                        }
                    }

                    items(filteredGroups, key = { it.id }) { grp ->
                        val grpStudents = analyticsByGroup[grp.id].orEmpty()
                        val grpDebt = grpStudents.sumOf { it.currentMonthDebt }
                        val grpAvg = if (grpStudents.isNotEmpty()) grpStudents.map { it.overallRatingScore }.average() else 0.0
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(grp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "Ustoz: ${grp.teacherName} • ${grp.subject}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    StatusPill(
                                        text = "${grpStudents.size} o'quvchi",
                                        containerColor = PrimaryContainerBlue,
                                        contentColor = PrimaryBlue
                                    )
                                    ModernIconSquircleButton(
                                        icon = Icons.Default.Delete,
                                        contentDescription = "Guruhni o'chirish",
                                        tint = ErrorRed,
                                        onClick = { deleteConfirmGroup = grp },
                                        modifier = Modifier.testTag("admin_delete_group_${grp.id}")
                                    )
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "O'rtacha reyting: ${String.format(Locale.US, "%.1f ball", grpAvg)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = if (grpDebt > 0) "Qarz: ${formatSoum(grpDebt)}" else "Qarzdorlik yo'q",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (grpDebt > 0) ErrorRed else SuccessGreen
                                )
                            }
                        }
                    }

                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, tint = PrimaryBlue)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "O'quvchilarni guruhlar orasida ko'chirish (${data.students.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Istalgan o'quvchini boshqa ustoz yoki guruhga 1 bosishda o'tkazing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            if (data.students.isEmpty() || data.groups.size < 2) {
                                Text(
                                    text = "Ko'chirish uchun kamida 2 ta guruh va o'quvchilar mavjud bo'lishi kerak.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                data.students.take(30).forEach { stu ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(stu.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "Hozirgi guruh: ${stu.groupName.ifBlank { "Guruhsiz" }}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        ModernToolbarButton(
                                            text = "Ko'chirish",
                                            icon = Icons.Default.SwapHoriz,
                                            tone = ToolbarButtonTone.OUTLINED,
                                            onClick = { transferTargetStudent = stu },
                                            modifier = Modifier.testTag("admin_transfer_student_${stu.id}")
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                }
                            }
                        }
                    }

                    if (data.tests.isNotEmpty()) {
                        item {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Quiz, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Markaz testlari nazorati (${data.tests.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                data.tests.take(20).forEach { test ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(test.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "${test.subject} • ${test.questionCount} savol",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        ModernIconSquircleButton(
                                            icon = Icons.Default.Delete,
                                            contentDescription = "Testni o'chirish",
                                            tint = ErrorRed,
                                            onClick = { deleteConfirmTest = test },
                                            modifier = Modifier.testTag("admin_delete_test_${test.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                AdminSectionTab.KPI_PAYROLL -> {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = SuccessGreen) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.AccountBalance, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Markaz moliyasi va sof foyda ($monthKey)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                StatusPill(
                                    text = "${finance.collectionRatePercent.toInt()}% yig'ildi",
                                    containerColor = PrimaryContainerBlue,
                                    contentColor = PrimaryBlue
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text("Reja (oylik)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatSoum(finance.totalExpectedRevenue), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
                                }
                                Column {
                                    Text("Yig'ilgan tushum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatSoum(finance.totalCollectedRevenue), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, color = PrimaryBlue)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Qarzdorlik", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(formatSoum(finance.totalDebtAmount), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold, color = ErrorRed)
                                }
                            }
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                color = SuccessContainer.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text("Ustozlar oyligi: ${formatSoum(finance.totalTeacherSalaries)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Markaz sof foydasi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = SuccessGreen)
                                    }
                                    Text(
                                        text = formatSoum(finance.netCenterProfit),
                                        style = MaterialTheme.typography.titleLarge.merge(TabularNumberStyle),
                                        color = if (finance.netCenterProfit >= 0) SuccessGreen else ErrorRed,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }

                    if (data.teacherKpis.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "KPI ma'lumotlari mavjud emas",
                                subtitle = "Avval o'qituvchi qo'shing va unga guruhlarni biriktiring."
                            )
                        }
                    } else {
                        items(data.teacherKpis, key = { it.teacher.id }) { kpi ->
                            TeacherKpiCard(
                                kpi = kpi,
                                onSharePayroll = {
                                    val slipText = MainViewModel.buildTeacherPayrollText(data.center.name, monthKey, kpi)
                                    val shared = sharePlainTextSafely(
                                        context = context,
                                        subject = "TA'LIM NAZORATI — Oylik hisobot varaqasi",
                                        chooserTitle = "Oylik varaqasini ulashish",
                                        text = slipText
                                    )
                                    if (!shared) {
                                        clipboardManager.setText(AnnotatedString(slipText))
                                        onShowMessage("Oylik varaqasi nusxalandi.")
                                    }
                                },
                                onSendPayrollNotification = { onSendPayrollNotification(kpi) }
                            )
                        }
                    }
                }

                AdminSectionTab.CENTER_SECURITY -> {
                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Markaz nomi va umumiy baholash tizimi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Test % va Uy vazifasi % yig'indisi 100% bo'lishi shart. Davomat ballga kirmaydi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = centerName,
                                onValueChange = { centerName = it },
                                label = { Text("O'quv markazi nomi") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = testW,
                                    onValueChange = { testW = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Test %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = hwW,
                                    onValueChange = { hwW = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Vazifa %") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Ota-ona va o'quvchi kabineti faol", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Switch(checked = parentPortal, onCheckedChange = { parentPortal = it })
                            }
                            Spacer(Modifier.height(10.dp))
                            ModernPrimaryButton(
                                text = "Markaz va baholash sozlamalarini saqlash",
                                onClick = {
                                    onSaveWeights(
                                        centerName,
                                        testW.toIntOrNull() ?: 50,
                                        0, // Davomat ballga kirmaydi
                                        hwW.toIntOrNull() ?: 50,
                                        parentPortal
                                    )
                                },
                                modifier = Modifier.testTag("admin_save_weights_btn")
                            )
                            Spacer(Modifier.height(8.dp))
                            ModernSecondaryButton(
                                text = "Ball jadvali (katakchalar)",
                                icon = Icons.Default.Sync,
                                onClick = { showGradeTable = true }
                            )
                            Spacer(Modifier.height(8.dp))
                            ModernSecondaryButton(
                                text = "Bildirishnomani sinash",
                                icon = Icons.Default.Sync,
                                onClick = {
                                    pushScope.launch {
                                        runCatching {
                                            com.example.data.remote.PortalApi.postAdmin(
                                                "/api/center/push-test",
                                                org.json.JSONObject().put("centerId", data.center.id)
                                            )
                                        }.onSuccess { onShowMessage(it.optString("message", "Yuborildi")) }
                                            .onFailure { onShowMessage(it.message ?: "Sinov xabarini yuborib bo'lmadi") }
                                    }
                                }
                            )
                            Spacer(Modifier.height(8.dp))
                            ModernSecondaryButton(
                                text = "Bugungi natijalarni 0 qilish",
                                icon = Icons.Default.Sync,
                                onClick = { showResetConfirm = true },
                                modifier = Modifier.testTag("admin_reset_today_btn")
                            )
                            if (showResetConfirm) {
                                AlertDialog(
                                    onDismissRequest = { showResetConfirm = false },
                                    title = { Text("Bugungi natijalarni 0 qilish") },
                                    text = {
                                        Text("Ota-ona kabinetida bugungi davomat, test, vazifa va reyting 0 dan boshlanadi. Ma'lumot o'chirilmaydi, tarix saqlanadi.")
                                    },
                                    confirmButton = {
                                        TextButton(onClick = {
                                            showResetConfirm = false
                                            pushScope.launch {
                                                runCatching {
                                                    com.example.data.remote.PortalApi.postAdmin(
                                                        "/api/center/results-reset",
                                                        org.json.JSONObject().put("centerId", data.center.id)
                                                    )
                                                }.onSuccess { onShowMessage("Bugungi natijalar 0 ga tushirildi.") }
                                                    .onFailure { onShowMessage(it.message ?: "Natijalarni tiklab bo'lmadi") }
                                            }
                                        }) { Text("Ha, 0 qilish") }
                                    },
                                    dismissButton = {
                                        TextButton(onClick = { showResetConfirm = false }) { Text("Bekor qilish") }
                                    }
                                )
                            }
                            if (showGradeTable) {
                                GradeTableDialog(
                                    centerId = data.center.id,
                                    students = data.students,
                                    onDismiss = { showGradeTable = false },
                                    onMessage = onShowMessage
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            ModernSecondaryButton(
                                text = "Barcha o'quvchi kabinetlarini sinxronlash",
                                icon = Icons.Default.Sync,
                                tonal = true,
                                onClick = onSyncAllPortals
                            )
                        }
                    }

                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                            val hasAdminCode = data.center.adminCodeHash.isNotBlank()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Admin kirish kodi",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                StatusPill(
                                    text = if (hasAdminCode) "Faol (himoyalangan)" else "O'rnatilmagan",
                                    containerColor = if (hasAdminCode) SuccessContainer else WarningContainer,
                                    contentColor = if (hasAdminCode) SuccessGreen else WarningAmber
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Administrator paneliga kod orqali kirish kalitini shu yerdan istalgan vaqt o'zgartira olasiz (kamida 6 ta belgi).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = newAdminCode,
                                onValueChange = { newAdminCode = it },
                                label = { Text("Yangi Admin kodi") },
                                placeholder = { Text("Kamida 4 ta belgi") },
                                leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = { showAdminCode = !showAdminCode }) {
                                        Icon(
                                            imageVector = if (showAdminCode) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = if (showAdminCode) "Kodni yashirish" else "Kodni ko'rsatish"
                                        )
                                    }
                                },
                                visualTransformation = if (showAdminCode) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_new_code_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            ModernPrimaryButton(
                                text = "Yangi kodni saqlash",
                                icon = Icons.Default.Key,
                                onClick = {
                                    val clean = newAdminCode.trim()
                                    if (clean.length < 6) {
                                        onShowMessage("Admin kodi kamida 6 ta belgidan iborat bo'lishi kerak.")
                                    } else {
                                        onUpdateAdminCode(clean)
                                        newAdminCode = ""
                                    }
                                },
                                modifier = Modifier.testTag("admin_save_code_button")
                            )
                        }
                    }

                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Campaign, contentDescription = null, tint = PrimaryBlue)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Markaz bo'ylab e'lon yuborish",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Yuborilgan e'lon barcha o'qituvchilarning xabarlar bo'limi va Android bildirishnomalariga boradi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = broadcastTitle,
                                onValueChange = { broadcastTitle = it },
                                label = { Text("E'lon sarlavhasi") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_title")
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = broadcastMessage,
                                onValueChange = { broadcastMessage = it },
                                label = { Text("E'lon matni") },
                                minLines = 2,
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth().testTag("admin_broadcast_message")
                            )
                            Spacer(Modifier.height(10.dp))
                            ModernPrimaryButton(
                                text = "Barchaga e'lon yuborish",
                                icon = Icons.AutoMirrored.Filled.Send,
                                onClick = {
                                    val cleanTitle = broadcastTitle.trim()
                                    val cleanMsg = broadcastMessage.trim()
                                    if (cleanTitle.isBlank() || cleanMsg.isBlank()) {
                                        onShowMessage("E'lon sarlavhasi va matnini kiriting.")
                                    } else {
                                        onSendBroadcast(cleanTitle, cleanMsg)
                                        broadcastTitle = ""
                                        broadcastMessage = ""
                                    }
                                },
                                modifier = Modifier.testTag("admin_send_broadcast_btn")
                            )
                        }
                    }

                    item {
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = PrimaryBlue)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Avto-yangilanish (GitHub Releases)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = githubUpdateRepo,
                                onValueChange = { githubUpdateRepo = it },
                                label = { Text("GitHub ombori (masalan: user/repo)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("settings_github_repo_input")
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = latestVerCode,
                                    onValueChange = { latestVerCode = it.filter { ch -> ch.isDigit() } },
                                    label = { Text("Versiya kodi") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = latestVerName,
                                    onValueChange = { latestVerName = it },
                                    label = { Text("Versiya nomi") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = updateDownloadUrl,
                                onValueChange = { updateDownloadUrl = it },
                                label = { Text("Yangi APK havolasi (ixtiyoriy, https://...)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = updateNotes,
                                onValueChange = { updateNotes = it },
                                label = { Text("Yangilanish izohi") },
                                minLines = 2,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(10.dp))
                            ModernPrimaryButton(
                                text = "Avto-yangilanish sozlamasini saqlash",
                                onClick = {
                                    onSaveUpdateConfig(
                                        latestVerCode.toLongOrNull() ?: 0L,
                                        latestVerName,
                                        updateDownloadUrl,
                                        updateNotes,
                                        githubUpdateRepo
                                    )
                                },
                                modifier = Modifier.testTag("settings_save_update_config_btn")
                            )
                        }
                    }

                    item {
                        val renderPortalUrl = remember(data.center.renderPortalUrl) {
                            val buildDefault = BuildConfig.RENDER_PORTAL_URL
                                .takeIf { it.isNotBlank() && it != "RENDER_PORTAL_URL_DEFAULT_VALUE" }
                                .orEmpty()
                            data.center.renderPortalUrl.ifBlank { buildDefault }
                        }
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = FrostCyanGlow) {
                            Text(
                                text = "Kompyuter va Brauzer (Render Veb Portal)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Markazingiz, elektron jurnal, OMR test varaqasi chop etish va Super Admin paneliga kompyuter brauzeridan kirish manzili.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (renderPortalUrl.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = renderPortalUrl,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = PrimaryBlue
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ModernToolbarButton(
                                    text = "Nusxalash",
                                    icon = Icons.Default.ContentCopy,
                                    tone = ToolbarButtonTone.OUTLINED,
                                    onClick = {
                                        if (renderPortalUrl.isNotBlank()) {
                                            clipboardManager.setText(AnnotatedString(renderPortalUrl))
                                            onShowMessage("Veb portal manzili nusxalandi.")
                                        } else {
                                            onShowMessage("Veb portal manzili Super Admin tomonidan hali kiritilmagan.")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                )
                                ModernToolbarButton(
                                    text = "Brauzerda ochish",
                                    icon = Icons.Default.Share,
                                    tone = ToolbarButtonTone.PRIMARY,
                                    onClick = {
                                        if (AppUpdateChecker.isSafeHttpsUrl(renderPortalUrl)) {
                                            if (!AppUpdateChecker.openUpdateInBrowser(context, renderPortalUrl)) {
                                                onShowMessage("Brauzerni ochib bo'lmadi.")
                                            }
                                        } else {
                                            onShowMessage("Render veb portal manzili https:// bilan boshlanishi kerak.")
                                        }
                                    },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_open_render_portal_btn")
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditorDialog) {
        ManagedTeacherEditorDialog(
            existing = editingTeacher,
            allGroups = data.groups,
            onDismiss = { showEditorDialog = false },
            onSave = { name, phone, subject, salary, canStu, canTest, canPay, groupIds, login, code ->
                onSaveTeacher(
                    editingTeacher,
                    name,
                    phone,
                    subject,
                    salary,
                    canStu,
                    canTest,
                    canPay,
                    groupIds,
                    login,
                    code
                )
                showEditorDialog = false
            }
        )
    }

    deleteConfirmTeacher?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTeacher = null },
            title = { Text("O'qituvchini o'chirish") },
            text = {
                Text("${target.fullName} ro'yxatdan o'chiriladi va uning kirish kodi (${target.portalCode}) darhol bekor qilinadi. Davom etasizmi?")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTeacher(target)
                        deleteConfirmTeacher = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("O'chirish", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmTeacher = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Bekor qilish")
                }
            }
        )
    }

    deleteConfirmGroup?.let { grp ->
        AlertDialog(
            onDismissRequest = { deleteConfirmGroup = null },
            title = { Text("Guruhni o'chirish") },
            text = { Text("${grp.name} guruhi o'chirilsinmi? Guruhdagi o'quvchilar \"Guruhsiz\" holatga o'tkaziladi.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteGroup(grp.id)
                        deleteConfirmGroup = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("O'chirish", color = ErrorRed) }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmGroup = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Bekor qilish") }
            }
        )
    }

    deleteConfirmTest?.let { tst ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTest = null },
            title = { Text("Testni o'chirish") },
            text = { Text("\"${tst.title}\" testi va uning barcha natijalari o'chirilsinmi?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTest(tst.id)
                        deleteConfirmTest = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("O'chirish", color = ErrorRed) }
            },
            dismissButton = {
                TextButton(
                    onClick = { deleteConfirmTest = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Bekor qilish") }
            }
        )
    }

    transferTargetStudent?.let { stu ->
        var chosenGroupId by remember(stu.id) {
            mutableStateOf(data.groups.firstOrNull { it.id != stu.groupId }?.id ?: stu.groupId)
        }
        AlertDialog(
            onDismissRequest = { transferTargetStudent = null },
            title = { Text("${stu.fullName} — Guruhga ko'chirish") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    data.groups.forEach { grp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { chosenGroupId = grp.id }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = chosenGroupId == grp.id,
                                onClick = { chosenGroupId = grp.id }
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(grp.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("Ustoz: ${grp.teacherName} • ${grp.subject}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetGrp = data.groups.firstOrNull { it.id == chosenGroupId }
                        if (targetGrp != null) {
                            onTransferStudent(stu, targetGrp)
                        }
                        transferTargetStudent = null
                    },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Ko'chirish") }
            },
            dismissButton = {
                TextButton(
                    onClick = { transferTargetStudent = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Bekor qilish") }
            }
        )
    }
}

@Composable
private fun AdminHeroMetric(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.82f))
        Text(value, style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherAdminCard(
    teacher: TeacherRecord,
    assignedGroups: List<StudyGroup>,
    onCopyCreds: () -> Unit,
    onShareInvite: () -> Unit,
    onRegenerateCode: () -> Unit,
    onEdit: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit
) {
    val isClaimed = teacher.isClaimedByTeacher()
    val statusText = when {
        !teacher.active -> "Bloklangan"
        isClaimed -> "Ulangan"
        else -> "Kod kutilmoqda"
    }
    val statusBg = when {
        !teacher.active -> ErrorContainer
        isClaimed -> SuccessContainer
        else -> WarningContainer
    }
    val statusFg = when {
        !teacher.active -> ErrorRed
        isClaimed -> SuccessGreen
        else -> WarningAmber
    }

    CleanCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_teacher_card_${teacher.id}"),
        accentGlow = if (teacher.active) PrimaryBlue else ErrorRed
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(teacher.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "${teacher.subject} • Ulush: ${teacher.salaryPercent.toInt()}%" +
                        if (teacher.phone.isNotBlank()) " • ${teacher.phone}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (teacher.email.isNotBlank()) {
                    Text(
                        text = "Email: ${teacher.email}",
                        style = MaterialTheme.typography.labelSmall,
                        color = PrimaryBlue
                    )
                }
            }
            StatusPill(text = statusText, containerColor = statusBg, contentColor = statusFg)
        }

        Spacer(Modifier.height(10.dp))

        // Login & Access Code Box
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Login: ${teacher.portalLogin.ifBlank { "—" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Kirish kodi: ${teacher.portalCode.ifBlank { "—" }}",
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        color = PrimaryBlue,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ModernIconSquircleButton(
                        icon = Icons.Default.ContentCopy,
                        contentDescription = "Nusxalash",
                        tint = PrimaryBlue,
                        onClick = onCopyCreds
                    )
                    ModernIconSquircleButton(
                        icon = Icons.Default.Share,
                        contentDescription = "Ulashish",
                        tint = PrimaryBlue,
                        onClick = onShareInvite
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Assigned groups & permissions pills
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                text = if (teacher.canManageStudents) "O'quvchi: Ha" else "O'quvchi: Yo'q",
                containerColor = if (teacher.canManageStudents) SuccessContainer else WarningContainer,
                contentColor = if (teacher.canManageStudents) SuccessGreen else WarningAmber
            )
            StatusPill(
                text = if (teacher.canManageTests) "Test: Ha" else "Test: Yo'q",
                containerColor = if (teacher.canManageTests) SuccessContainer else WarningContainer,
                contentColor = if (teacher.canManageTests) SuccessGreen else WarningAmber
            )
            StatusPill(
                text = if (teacher.canManagePayments) "To'lov: Ha" else "To'lov: Faqat Admin",
                containerColor = if (teacher.canManagePayments) SuccessContainer else PrimaryContainerBlue,
                contentColor = if (teacher.canManagePayments) SuccessGreen else PrimaryBlue
            )
            assignedGroups.forEach { grp ->
                StatusPill(
                    text = grp.name,
                    containerColor = PrimaryContainerBlue,
                    contentColor = PrimaryBlue
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Faol kirish", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.width(6.dp))
                Switch(checked = teacher.active, onCheckedChange = onToggleActive)
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModernToolbarButton(
                    text = "Yangi kod",
                    icon = Icons.Default.Refresh,
                    tone = ToolbarButtonTone.OUTLINED,
                    onClick = onRegenerateCode
                )
                ModernIconSquircleButton(
                    icon = Icons.Default.Edit,
                    contentDescription = "Tahrirlash",
                    onClick = onEdit
                )
                ModernIconSquircleButton(
                    icon = Icons.Default.Delete,
                    contentDescription = "O'chirish",
                    tint = ErrorRed,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
private fun TeacherKpiCard(
    kpi: TeacherKpiSummary,
    onSharePayroll: () -> Unit = {},
    onSendPayrollNotification: () -> Unit = {}
) {
    val t = kpi.teacher
    CleanCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(t.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${t.subject} • ${kpi.groupCount} guruh • ${kpi.studentCount} o'quvchi", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            StatusPill(
                text = "Ulush ${t.salaryPercent.toInt()}%",
                containerColor = PrimaryContainerBlue,
                contentColor = PrimaryBlue
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("Test o'rtacha", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(String.format(Locale.US, "%.1f%%", kpi.averageTestPercent), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
            Column {
                Text("Davomat", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(String.format(Locale.US, "%.0f%%", kpi.attendancePercent), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Yig'ilgan tushum", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(formatSoum(kpi.collectedRevenue), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            color = SuccessContainer.copy(alpha = 0.7f),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.TrendingUp, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Hisoblangan oylik ish haqi", style = MaterialTheme.typography.labelLarge, color = SuccessGreen)
                }
                Text(
                    text = formatSoum(kpi.calculatedSalary),
                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                    color = SuccessGreen,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ModernToolbarButton(
                text = "Ulashish",
                icon = Icons.Default.Share,
                tone = ToolbarButtonTone.OUTLINED,
                onClick = onSharePayroll,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_share_payroll_${t.id}")
            )
            ModernToolbarButton(
                text = "Oylik xabari",
                icon = Icons.AutoMirrored.Filled.Send,
                tone = ToolbarButtonTone.PRIMARY,
                onClick = onSendPayrollNotification,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("admin_notify_payroll_${t.id}")
            )
        }
    }
}

@Composable
private fun ManagedTeacherEditorDialog(
    existing: TeacherRecord?,
    allGroups: List<StudyGroup>,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        phone: String,
        subject: String,
        salaryPercent: Double,
        canManageStudents: Boolean,
        canManageTests: Boolean,
        canManagePayments: Boolean,
        assignedGroupIds: List<String>,
        customLogin: String,
        customCode: String
    ) -> Unit
) {
    val initialCreds = remember(existing?.id) {
        if (existing != null && existing.portalLogin.isNotBlank() && existing.portalCode.isNotBlank()) {
            existing.portalLogin to existing.portalCode
        } else {
            val gen = PortalCredentialsGenerator.generateForTeacher(existing?.fullName.orEmpty())
            gen.login to gen.code
        }
    }

    var fullName by remember { mutableStateOf(existing?.fullName.orEmpty()) }
    var phone by remember { mutableStateOf(existing?.phone.orEmpty()) }
    var subject by remember { mutableStateOf(existing?.subject.orEmpty()) }
    var salaryStr by remember { mutableStateOf((existing?.salaryPercent ?: 40.0).toInt().toString()) }
    var canManageStudents by remember { mutableStateOf(existing?.canManageStudents ?: true) }
    var canManageTests by remember { mutableStateOf(existing?.canManageTests ?: true) }
    var canManagePayments by remember { mutableStateOf(existing?.canManagePayments ?: false) }

    val initialGroupIds = remember(existing?.id, allGroups) {
        val fromTeacher = existing?.assignedGroupIds.orEmpty().toSet()
        val fromGroups = allGroups.filter { existing != null && it.assignedTeacherId == existing.id }.map { it.id }.toSet()
        (fromTeacher + fromGroups).toList()
    }
    var selectedGroupIds by remember { mutableStateOf(initialGroupIds) }

    var seed by remember { mutableStateOf((100..998).random()) }
    var login by remember { mutableStateOf(initialCreds.first) }
    var code by remember { mutableStateOf(initialCreds.second) }
    var manualCreds by remember { mutableStateOf(existing != null && existing.portalLogin.isNotBlank()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Yangi o'qituvchi yaratish" else "O'qituvchini tahrirlash") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { next ->
                        fullName = next
                        validationError = null
                        if (!manualCreds) {
                            val gen = PortalCredentialsGenerator.generateForTeacher(next, seed)
                            login = gen.login
                            code = gen.code
                        }
                    },
                    label = { Text("Ism va familiya *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_teacher_name_input")
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Fan (masalan: Matematika)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Telefon") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = salaryStr,
                        onValueChange = { salaryStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Ulush %") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Login va kirish kodi", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                    ModernIconSquircleButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Kodni yangilash",
                        onClick = {
                            seed = (100..998).random()
                            val gen = PortalCredentialsGenerator.generateForTeacher(fullName, seed)
                            login = gen.login
                            code = gen.code
                            manualCreds = true
                        }
                    )
                }
                OutlinedTextField(
                    value = login,
                    onValueChange = {
                        login = it
                        manualCreds = true
                    },
                    label = { Text("O'qituvchi logini") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_teacher_login_input")
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        manualCreds = true
                    },
                    label = { Text("Maxsus kirish kodi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("admin_teacher_code_input")
                )

                Spacer(Modifier.height(4.dp))
                Text("O'qituvchi huquqlari", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                PermissionSwitchRow("O'quvchi qo'shish va tahrirlash", canManageStudents) { canManageStudents = it }
                PermissionSwitchRow("Test yaratish va OMR tekshirish", canManageTests) { canManageTests = it }
                PermissionSwitchRow("To'lov qabul qilish", canManagePayments) { canManagePayments = it }

                if (allGroups.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Biriktirilgan guruhlar", style = MaterialTheme.typography.labelLarge, color = PrimaryBlue)
                    allGroups.forEach { grp ->
                        val checked = grp.id in selectedGroupIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedGroupIds = if (checked) {
                                        selectedGroupIds - grp.id
                                    } else {
                                        selectedGroupIds + grp.id
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedGroupIds = if (isChecked) {
                                        selectedGroupIds + grp.id
                                    } else {
                                        selectedGroupIds - grp.id
                                    }
                                }
                            )
                            Text("${grp.name} (${grp.subject})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (!validationError.isNullOrBlank()) {
                    Text(
                        text = validationError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = ErrorRed
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanLogin = login.trim()
                    val cleanCode = code.trim()
                    when {
                        cleanName.isBlank() -> validationError = "O'qituvchi ism-familiyasini kiriting."
                        cleanLogin.isBlank() -> validationError = "Login maydonini kiriting."
                        cleanCode.length < 3 -> validationError = "Kirish kodi kamida 3 ta belgi bo'lishi kerak."
                        else -> onSave(
                            cleanName,
                            phone.trim(),
                            subject.trim(),
                            salaryStr.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 40.0,
                            canManageStudents,
                            canManageTests,
                            canManagePayments,
                            selectedGroupIds,
                            cleanLogin,
                            cleanCode
                        )
                    }
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("admin_teacher_save_btn")
            ) {
                Text("Saqlash")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Bekor qilish") }
        }
    )
}

@Composable
private fun PermissionSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

/** Qishki bezak: hero kartasi ustida yumshoq qor zarralari. */
@Composable
private fun SnowOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val rnd = java.util.Random(42L)
        repeat(26) {
            drawCircle(
                color = Color.White.copy(alpha = 0.12f + rnd.nextFloat() * 0.18f),
                radius = 1.5f + rnd.nextFloat() * 3.5f,
                center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
            )
        }
    }
}
