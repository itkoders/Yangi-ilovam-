package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.AlertDialog
import com.example.ui.components.ExportPeriodDialog
import com.example.ui.components.saveOrShareExport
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import kotlin.math.roundToInt
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.GradeTable
import com.example.data.remote.GradeTableRepository
import com.example.domain.journal.JournalMath
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.HomeworkRecord
import com.example.domain.model.StudentRecord
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ModernIconSquircleButton
import com.example.ui.components.ModernToolbarButton
import com.example.ui.components.StatusPill
import com.example.ui.components.ToolbarButtonTone
import com.example.ui.components.shareFileWithProvider
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.adaptiveSuccessColor
import com.example.ui.viewmodel.JournalLockUi
import com.example.data.remote.JournalLockRepository
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.util.Locale

private val FROZEN_COL_WIDTH = 148.dp
private val DATE_COL_WIDTH = 80.dp
private val CELL_HEIGHT = 64.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun JournalScreen(
    data: SessionData,
    onSaveJournalCell: (
        student: StudentRecord,
        date: String,
        attendanceStatus: AttendanceStatus,
        attendanceNote: String,
        existingAttendance: AttendanceRecord?,
        gradeScore: Int?,
        homeworkTitle: String,
        teacherComment: String,
        existingHomework: HomeworkRecord?
    ) -> Unit,
    onMarkGroupAllPresent: (List<StudentRecord>, String) -> Unit,
    onBatchGradeGroup: (List<StudentRecord>, String, String, Int, String) -> Unit,
    onSaveManualTestScore: (StudentRecord, String, String, Int) -> Unit = { _, _, _, _ -> },
    onExportJournal: suspend (asExcel: Boolean, groupName: String, monthKey: String, students: List<StudentRecord>, fromDate: String?, toDate: String?) -> Result<File>,
    onOpenStudentDetail: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    journalLock: JournalLockUi = JournalLockUi(),
    onRefreshJournalLocks: () -> Unit = {},
    onSetJournalDateUnlocked: (String, Boolean, String) -> Unit = { _, _, _ -> },
    onRequestJournalUnlock: (String, String) -> Unit = { _, _ -> },
    onDecideJournalRequest: (String, Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { onRefreshJournalLocks() }
    var journalReasonMode by remember { mutableStateOf<String?>(null) }
    var frozenRequestDate by remember { mutableStateOf<String?>(null) }
    var showJournalRequests by remember { mutableStateOf(false) }
    var showJournalHistory by remember { mutableStateOf(false) }
    // Kun muzlatilgan: bugundan oldingi kun, admin ochmagan bo'lsa. Vaqt serverdan (Toshkent) olinadi.
    val journalToday = journalLock.today.ifBlank { MainViewModel.todayDate() }
    fun isFrozen(dateKey: String): Boolean = dateKey < journalToday && dateKey !in journalLock.unlocked
    val freezeTimeText = if (journalLock.nextFreezeAt > 0L) {
        SimpleDateFormat("dd.MM HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Tashkent") }
            .format(Date(journalLock.nextFreezeAt * 1000L))
    } else {
        "00:00"
    }

    var selectedGroupId by remember { mutableStateOf<String?>(null) }
    var selectedMonth by remember { mutableStateOf(MainViewModel.currentMonthKey()) }
    var activeDate by remember { mutableStateOf(MainViewModel.todayDate()) }
    var searchQuery by remember { mutableStateOf("") }
    var onlyUnfilled by remember { mutableStateOf(false) }
    var journalView by remember { mutableStateOf(JournalTableView.UMUMIY) }
    var customAddedDates by remember { mutableStateOf(setOf<String>()) }
    // Ball jadvali (faqat ko'rish uchun): ball jadvali ustunlari sanaga bog'lanmagan, shuning uchun alohida ko'rinishda chiqadi
    var gradeOverview by remember { mutableStateOf<GradeTable?>(null) }
    LaunchedEffect(journalView, data.center.id) {
        if (journalView == JournalTableView.BALL && data.center.id.isNotBlank()) {
            gradeOverview = runCatching { GradeTableRepository.fetch(data.center.id) }.getOrNull()
        }
    }

    var editingCell by remember { mutableStateOf<Pair<StudentRecord, String>?>(null) }
    var showDatePickerDialog by remember { mutableStateOf(false) }
    // Eksport so'rovi: true = Excel, false = PDF, null = dialog yopiq
    var exportAsExcel by remember { mutableStateOf<Boolean?>(null) }
    var showBatchGradeDialog by remember { mutableStateOf(false) }
    var exportingType by remember { mutableStateOf<String?>(null) }

    val selectedGroupName = remember(data.groups, selectedGroupId) {
        data.groups.firstOrNull { it.id == selectedGroupId }?.name ?: "Barça guruhlar"
    }

    val filteredStudents = remember(data.students, selectedGroupId, searchQuery) {
        data.students.filter { st ->
            (selectedGroupId == null || st.groupId == selectedGroupId) &&
                (searchQuery.isBlank() || st.fullName.contains(searchQuery, ignoreCase = true) ||
                    st.groupName.contains(searchQuery, ignoreCase = true))
        }
    }
    val filteredIds = remember(filteredStudents) { filteredStudents.map { it.id }.toSet() }
    val analyticsById = remember(data.studentAnalytics) { data.studentAnalytics.associateBy { it.student.id } }

    // Test natijalari (onlayn yoki qo'lda kiritilgan) sana bo'yicha: katakchada ham ko'rinsin
    val testLookup = remember(data.attempts, selectedMonth) {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
        data.attempts
            .filter { it.submittedAtEpoch > 0L }
            .map { Triple(it.studentId, fmt.format(java.util.Date(it.submittedAtEpoch * 1000L)), it.percentage) }
            .filter { it.second.startsWith(selectedMonth) }
            .groupBy { "${it.first}|${it.second}" }
            .mapValues { (_, list) -> list.map { it.third }.average() }
    }
    val monthDates = remember(data.attendance, data.homework, testLookup, customAddedDates, selectedMonth, activeDate, filteredIds) {
        val set = linkedSetOf<String>()
        data.attendance
            .filter { (filteredIds.isEmpty() || it.studentId in filteredIds) && it.date.startsWith(selectedMonth) }
            .forEach { set.add(it.date) }
        data.homework
            .filter { (filteredIds.isEmpty() || it.studentId in filteredIds) && it.assignedDate.startsWith(selectedMonth) }
            .forEach { set.add(it.assignedDate) }
        // Faqat test topshirilgan kun ham jadvalda va o'rtachada ko'rinsin
        testLookup.keys
            .filter { filteredIds.isEmpty() || it.substringBefore('|') in filteredIds }
            .forEach { set.add(it.substringAfter('|')) }
        customAddedDates.filter { it.startsWith(selectedMonth) }.forEach { set.add(it) }
        if (activeDate.startsWith(selectedMonth)) {
            set.add(activeDate)
        } else {
            val today = MainViewModel.todayDate()
            if (today.startsWith(selectedMonth)) {
                set.add(today)
            } else if (set.isEmpty()) {
                set.add("$selectedMonth-01")
            }
        }
        set.sorted()
    }

    val effectiveActiveDate = remember(activeDate, monthDates, selectedMonth) {
        when {
            activeDate in monthDates -> activeDate
            activeDate.startsWith(selectedMonth) -> activeDate
            else -> monthDates.lastOrNull() ?: "$selectedMonth-01"
        }
    }

    val attLookup = remember(data.attendance, selectedMonth) {
        data.attendance
            .filter { it.date.startsWith(selectedMonth) }
            .associateBy { "${it.studentId}|${it.date}" }
    }
    val hwLookup = remember(data.homework, selectedMonth) {
        data.homework
            .filter { it.assignedDate.startsWith(selectedMonth) }
            .groupBy { "${it.studentId}|${it.assignedDate}" }
            .mapValues { (_, list) -> list.maxByOrNull { it.updatedAtEpoch } }
    }
    // Tanlangan jadval turiga qarab katakdagi ball manbai: Test jadvali uchun test foizi, qolganlari uchun vazifa bahosi
    val scoreOf: (String, String) -> Double? = remember(journalView, hwLookup, testLookup) {
        { studentId: String, date: String ->
            if (journalView == JournalTableView.TEST) testLookup["$studentId|$date"]
            else hwLookup["$studentId|$date"]?.readinessScore?.toDouble()
        }
    }
    val scoreUnit = if (journalView == JournalTableView.TEST) "%" else "b"
    // O'tgan oy o'rtachasi (trend belgisi uchun), joriy jadval turi bilan bir xil manbadan
    val previousAverages = remember(data.homework, data.attempts, selectedMonth, journalView) {
        val prevMonth = MainViewModel.shiftMonthString(selectedMonth, -1)
        val entries: List<Pair<String, Pair<String, Double>>> = if (journalView == JournalTableView.TEST) {
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
            data.attempts
                .filter { it.submittedAtEpoch > 0L }
                .map { it.studentId to (fmt.format(java.util.Date(it.submittedAtEpoch * 1000L)) to it.percentage) }
                .filter { it.second.first.startsWith(prevMonth) }
        } else {
            data.homework
                .filter { it.assignedDate.startsWith(prevMonth) }
                .groupBy { it.studentId to it.assignedDate }
                .mapNotNull { (key, list) ->
                    list.maxByOrNull { it.updatedAtEpoch }?.let { key.first to (key.second to it.readinessScore.toDouble()) }
                }
        }
        entries.groupBy({ it.first }, { it.second }).mapValues { (_, list) -> JournalMath.dailyAverage(list) }
    }
    // Faqat baho qo'yilmagan kunlari bor o'quvchilar (filtr yoqilganda)
    val visibleStudents = remember(filteredStudents, onlyUnfilled, monthDates, scoreOf) {
        if (!onlyUnfilled) filteredStudents
        else filteredStudents.filter { st -> monthDates.any { d -> scoreOf(st.id, d) == null } }
    }

    val hScroll = rememberScrollState()

    frozenRequestDate?.let { day ->
        JournalReasonDialog(
            title = "Oçişni söraş",
            description = "$day kunini nega oçiş kerak? Admin sörovni körib çiqadi.",
            confirmText = "Yuboriş",
            requireReason = true,
            onConfirm = { reason ->
                frozenRequestDate = null
                onRequestJournalUnlock(day, reason)
            },
            onDismiss = { frozenRequestDate = null }
        )
    }

    journalReasonMode?.let { mode ->
        val isRequest = mode == "REQUEST"
        JournalReasonDialog(
            title = if (isRequest) "Oçişni söraş" else "Kunni 24 soatga oçiş",
            description = if (isRequest) {
                "$effectiveActiveDate kunini nega oçiş kerak? Admin sörovni körib çiqadi."
            } else {
                "$effectiveActiveDate kuni 24 soatga oçiladi, keyin avtomatik qayta muzlaydi. Sabab ixtiyoriy."
            },
            confirmText = if (isRequest) "Yuboriş" else "Oçiş",
            requireReason = isRequest,
            onConfirm = { reason ->
                journalReasonMode = null
                if (isRequest) onRequestJournalUnlock(effectiveActiveDate, reason)
                else onSetJournalDateUnlocked(effectiveActiveDate, true, reason)
            },
            onDismiss = { journalReasonMode = null }
        )
    }
    if (showJournalRequests) {
        JournalRequestsDialog(
            requests = journalLock.requests.filter { it.status == "PENDING" },
            onDecide = { id, approve -> onDecideJournalRequest(id, approve) },
            onDismiss = { showJournalRequests = false }
        )
    }
    if (showJournalHistory) {
        JournalHistoryDialog(history = journalLock.history, onDismiss = { showJournalHistory = false })
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("journal_screen_list"),
        contentPadding = PaddingValues(14.dp, 12.dp, 14.dp, 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Muzlatish holati banneri (admin uchun ochish/qayta muzlatish tugmasi)
        item {
            val activeFrozen = isFrozen(effectiveActiveDate)
            val isPastDay = effectiveActiveDate < journalToday
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (activeFrozen) Icons.Default.Lock else Icons.Default.LockOpen,
                            contentDescription = null,
                            tint = if (activeFrozen) WarningAmber else SuccessGreen
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    activeFrozen -> "$effectiveActiveDate kuni muzlatilgan"
                                    isPastDay -> "$effectiveActiveDate kuni admin tomonidan oçilgan"
                                    else -> "Bugungi kun oçiq"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Har kuni 00:00 da ötgan kunlar muzlaydi (Toşkent vaqti). Keyingi muzlaş: $freezeTimeText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val pendingRequests = journalLock.requests.filter { it.status == "PENDING" }
                    val myPendingHere = pendingRequests.firstOrNull { it.date == effectiveActiveDate }
                    if (isPastDay) {
                        if (journalLock.canUnlock) {
                            OutlinedButton(
                                onClick = {
                                    if (activeFrozen) journalReasonMode = "UNLOCK"
                                    else onSetJournalDateUnlocked(effectiveActiveDate, false, "")
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            ) {
                                Text(if (activeFrozen) "Kunni 24 soatga oçiş" else "Qayta muzlatiş")
                            }
                        } else if (activeFrozen) {
                            OutlinedButton(
                                onClick = { journalReasonMode = "REQUEST" },
                                enabled = myPendingHere == null,
                                modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)
                            ) {
                                Text(if (myPendingHere == null) "Oçişni söraş" else "Sörov adminga yuborilgan")
                            }
                        }
                    }
                    if (journalLock.canUnlock) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            if (pendingRequests.isNotEmpty()) {
                                OutlinedButton(onClick = { showJournalRequests = true }, modifier = Modifier.weight(1f)) {
                                    Text("Sörovlar (${pendingRequests.size})")
                                }
                            }
                            OutlinedButton(onClick = { showJournalHistory = true }, modifier = Modifier.weight(1f)) {
                                Text("Tarix")
                            }
                        }
                    }
                }
            }
        }

        // 1. Controls Card (Month stepper, Group filter, Search, Batch Actions, Export)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Elektron Jurnal",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$selectedGroupName • ${filteredStudents.size} öquvçi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ModernIconSquircleButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Oldingi oy",
                            size = 36.dp,
                            onClick = {
                                val nextMonth = MainViewModel.shiftMonthString(selectedMonth, -1)
                                selectedMonth = nextMonth
                                activeDate = "$nextMonth-01"
                            },
                            modifier = Modifier.testTag("journal_prev_month")
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = PrimaryContainerBlue
                        ) {
                            Text(
                                text = selectedMonth,
                                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                color = PrimaryBlue,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                        ModernIconSquircleButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Keyingi oy",
                            size = 36.dp,
                            onClick = {
                                val nextMonth = MainViewModel.shiftMonthString(selectedMonth, 1)
                                selectedMonth = nextMonth
                                activeDate = if (nextMonth == MainViewModel.currentMonthKey()) {
                                    MainViewModel.todayDate()
                                } else {
                                    "$nextMonth-01"
                                }
                            },
                            modifier = Modifier.testTag("journal_next_month")
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Jurnaldan öquvçi qidiriş...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (data.groups.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedGroupId == null,
                            onClick = { selectedGroupId = null },
                            label = { Text("Barça guruhlar") }
                        )
                        FilterChip(
                            selected = onlyUnfilled,
                            onClick = { onlyUnfilled = !onlyUnfilled },
                            label = { Text("Faqat böş katakli") }
                        )
                        data.groups.forEach { grp ->
                            FilterChip(
                                selected = selectedGroupId == grp.id,
                                onClick = { selectedGroupId = grp.id },
                                label = { Text(grp.name) }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Active date banner + Add date button
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tanlangan sana: $effectiveActiveDate",
                                style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Sana sarlavhasiga bosib kun tanlang yoki yangi sana qöşing",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ModernToolbarButton(
                            text = "Sana +",
                            icon = Icons.Default.CalendarMonth,
                            tone = ToolbarButtonTone.TONAL,
                            onClick = { showDatePickerDialog = true },
                            modifier = Modifier.testTag("journal_add_date_button")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Jadval turi: Umumiy (hammasi birga), Vazifa yoki Test alohida jadval
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    JournalTableView.entries.forEach { view ->
                        FilterChip(
                            selected = journalView == view,
                            onClick = { journalView = view },
                            label = { Text(view.label) },
                            modifier = Modifier.testTag("journal_view_${view.name.lowercase()}")
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Quick Batch & Export Actions
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModernToolbarButton(
                        text = "Hammaga Keldi",
                        icon = Icons.Default.CheckCircle,
                        tone = ToolbarButtonTone.PRIMARY,
                        accentColor = SuccessGreen,
                        enabled = filteredStudents.isNotEmpty(),
                        onClick = {
                            onMarkGroupAllPresent(filteredStudents, effectiveActiveDate)
                        },
                        modifier = Modifier.testTag("journal_mark_all_present")
                    )
                    ModernToolbarButton(
                        text = "Guruhga baho",
                        icon = Icons.Default.Edit,
                        tone = ToolbarButtonTone.TONAL,
                        enabled = filteredStudents.isNotEmpty(),
                        onClick = { showBatchGradeDialog = true },
                        modifier = Modifier.testTag("journal_batch_grade")
                    )
                    ModernToolbarButton(
                        text = "Excel",
                        icon = Icons.Default.TableView,
                        tone = ToolbarButtonTone.OUTLINED,
                        enabled = filteredStudents.isNotEmpty() && exportingType == null,
                        isLoading = exportingType == "xlsx",
                        onClick = { exportAsExcel = true },
                        modifier = Modifier.testTag("journal_export_xlsx")
                    )
                    ModernToolbarButton(
                        text = "PDF",
                        icon = Icons.Default.PictureAsPdf,
                        tone = ToolbarButtonTone.OUTLINED,
                        enabled = filteredStudents.isNotEmpty() && exportingType == null,
                        isLoading = exportingType == "pdf",
                        onClick = { exportAsExcel = false },
                        modifier = Modifier.testTag("journal_export_pdf")
                    )
                }
            }
        }

        // 2. Legend + Helpful Guide
        // 3. Excel Matrix Sheet
        if (journalView == JournalTableView.BALL) {
            item { GradeOverviewCard(table = gradeOverview, students = filteredStudents) }
        } else if (filteredStudents.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Jurnal uçun öquvçilar topilmadi",
                    subtitle = "Avval guruhga öquvçi qöşing yoki qidiruv filtrini tozalang."
                )
            }
        } else {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    JournalLegend()
                    Text(
                        text = "K — keldi, Kch — keçikdi, Y — kelmadi, S — sababli, T — test. ↑ ↓ → — ötgan oyga nisbatan.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                shape = RoundedCornerShape(14.dp)
                            )
                    ) {
                        // Header Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(PrimaryContainerBlue.copy(alpha = 0.72f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(FROZEN_COL_WIDTH)
                                    .height(48.dp)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "#  Öquvçi",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PrimaryBlue,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(48.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            )
                            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                monthDates.forEach { dateStr ->
                                    val isSelectedDate = dateStr == effectiveActiveDate
                                    Box(
                                        modifier = Modifier
                                            .width(DATE_COL_WIDTH)
                                            .height(48.dp)
                                            .background(
                                                if (isSelectedDate) PrimaryBlue.copy(alpha = 0.16f)
                                                else Color.Transparent
                                            )
                                            .clickable { activeDate = dateStr }
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = dateStr.takeLast(5),
                                                style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                                                color = if (isSelectedDate) PrimaryBlue else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = if (isSelectedDate) FontWeight.Bold else FontWeight.SemiBold,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = shortUzWeekday(dateStr),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(48.dp)
                                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                    )
                                }
                                // Final Sticky-end Summary Header
                                Box(
                                    modifier = Modifier
                                        .width(86.dp)
                                        .height(48.dp)
                                        .padding(horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Örtaça",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = PrimaryBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                        // Student Rows
                        visibleStudents.forEachIndexed { idx, stu ->
                            val rowBg = if (idx % 2 == 0) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                            }
                            val stuAnalytics = analyticsById[stu.id]
                            val monthScores = monthDates.mapNotNull { d -> scoreOf(stu.id, d) }
                            val stuMonthAvg = if (monthScores.isNotEmpty()) {
                                String.format(Locale.US, "%.0f", monthScores.average())
                            } else "—"
                            val trend = JournalMath.trendArrow(
                                monthScores.takeIf { it.isNotEmpty() }?.average(),
                                previousAverages[stu.id]
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(rowBg),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Frozen Student Cell
                                Column(
                                    modifier = Modifier
                                        .width(FROZEN_COL_WIDTH)
                                        .height(CELL_HEIGHT)
                                        .clickable { onOpenStudentDetail(stu.id) }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}. ${stu.fullName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Ört: $stuMonthAvg$trend • Dav: ${String.format(Locale.US, "%.0f%%", stuAnalytics?.attendancePercent ?: 100.0)}",
                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height(CELL_HEIGHT)
                                        .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                                )

                                // Horizontally Scrolling Date Cells
                                Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                    monthDates.forEach { d ->
                                        val att = attLookup["${stu.id}|$d"]
                                        val hw = hwLookup["${stu.id}|$d"]
                                        val style = when (journalView) {
                                            JournalTableView.UMUMIY, JournalTableView.BALL -> resolveJournalCellVisual(att, hw, testLookup["${stu.id}|$d"])
                                            JournalTableView.VAZIFA -> resolveJournalCellVisual(null, hw, null, showAttendance = false)
                                            JournalTableView.TEST -> resolveJournalCellVisual(null, null, testLookup["${stu.id}|$d"], showAttendance = false)
                                        }
                                        val pulse = remember { Animatable(1f) }
                                        var shownScore by remember { mutableStateOf(style.scoreLabel) }
                                        LaunchedEffect(style.scoreLabel) {
                                            if (style.scoreLabel != shownScore) {
                                                shownScore = style.scoreLabel
                                                pulse.animateTo(1.14f, tween(durationMillis = 160))
                                                pulse.animateTo(1f, spring(dampingRatio = 0.45f))
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(DATE_COL_WIDTH)
                                                .height(CELL_HEIGHT)
                                                .graphicsLayer { scaleX = pulse.value; scaleY = pulse.value }
                                                .background(
                                                    if (style.bgColor == Color.Transparent && shortUzWeekday(d) in setOf("Sh", "Ya")) Color(0x0D000000)
                                                    else style.bgColor
                                                )
                                                .clickable {
                                                    if (isFrozen(d)) {
                                                        frozenRequestDate = d
                                                    } else {
                                                        editingCell = stu to d
                                                    }
                                                }
                                                .testTag("journal_cell_${stu.id}_$d")
                                                .padding(4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (isFrozen(d)) {
                                                IcyCellBackground(
                                                    seed = "${stu.id}|$d".hashCode(),
                                                    modifier = Modifier.matchParentSize()
                                                )
                                            }
                                            Column(
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                if (style.attBadge.isNotBlank()) {
                                                    Text(
                                                        text = style.attBadge,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = style.attColor,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                                Text(
                                                    text = style.scoreLabel,
                                                    style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                                                    color = style.scoreColor,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                style.testLabel?.let { testText ->
                                                    Text(
                                                        text = testText,
                                                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                        color = PrimaryBlue,
                                                        fontWeight = FontWeight.SemiBold,
                                                        modifier = Modifier.testTag("journal_cell_test_${stu.id}_$d")
                                                    )
                                                }
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(CELL_HEIGHT)
                                                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                        )
                                    }

                                    // Row Average Cell
                                    Box(
                                        modifier = Modifier
                                            .width(86.dp)
                                            .height(CELL_HEIGHT)
                                            .padding(horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        StatusPill(
                                            text = if (stuMonthAvg == "—") "—" else "$stuMonthAvg $scoreUnit",
                                            containerColor = PrimaryContainerBlue,
                                            contentColor = PrimaryBlue
                                        )
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                        }

                        // Footer Column Averages Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(FROZEN_COL_WIDTH)
                                    .height(44.dp)
                                    .padding(horizontal = 10.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                Text(
                                    text = "Kun örtaçasi",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(44.dp)
                                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            )
                            Row(modifier = Modifier.horizontalScroll(hScroll)) {
                                monthDates.forEach { d ->
                                    val dayScores = filteredStudents.mapNotNull { st -> scoreOf(st.id, d) }
                                    val presentToday = filteredStudents.count { st ->
                                        val s = attLookup["${st.id}|$d"]?.statusEnum()
                                        s == AttendanceStatus.KELDI || s == AttendanceStatus.KECHIKDI
                                    }
                                    val avgTxt = if (dayScores.isNotEmpty()) "${dayScores.average().roundToInt()}$scoreUnit" else "—"
                                    Box(
                                        modifier = Modifier
                                            .width(DATE_COL_WIDTH)
                                            .height(44.dp)
                                            .padding(2.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = avgTxt,
                                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${presentToday}K",
                                                style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                                                color = adaptiveSuccessColor()
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(44.dp)
                                            .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .width(86.dp)
                                        .height(44.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${filteredStudents.size} nafar",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Cell Editor Dialog
    editingCell?.let { (student, dateStr) ->
        val exAtt = attLookup["${student.id}|$dateStr"]
        val exHw = hwLookup["${student.id}|$dateStr"]
        JournalCellEditorDialog(
            student = student,
            date = dateStr,
            existingAttendance = exAtt,
            existingHomework = exHw,
            existingTestPercent = testLookup["${student.id}|$dateStr"]?.roundToInt(),
            onDismiss = { editingCell = null },
            onSaveTestScore = { title, pct -> onSaveManualTestScore(student, dateStr, title, pct) },
            onSave = { status, note, score, title, comment ->
                onSaveJournalCell(
                    student,
                    dateStr,
                    status,
                    note,
                    exAtt,
                    score,
                    title,
                    comment,
                    exHw
                )
                editingCell = null
            }
        )
    }

    // Add / Pick Day of Month Dialog
    exportAsExcel?.let { wantExcel ->
        ExportPeriodDialog(
            title = if (wantExcel) "Excel uçun davrni tanlang" else "PDF uçun davrni tanlang",
            onDismiss = { exportAsExcel = null },
            onConfirm = { period ->
                exportAsExcel = null
                exportingType = if (wantExcel) "xlsx" else "pdf"
                scope.launch {
                    val res = onExportJournal(
                        wantExcel, selectedGroupName, selectedMonth, filteredStudents, period.from, period.to
                    )
                    exportingType = null
                    res.onSuccess { file ->
                        val mime = if (wantExcel) {
                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                        } else {
                            "application/pdf"
                        }
                        val ok = saveOrShareExport(context, file, mime, onShowMessage)
                        if (!ok) onShowMessage("Fayl yaratildi (${file.name}), ulaşiş ilovasi topilmadi.")
                    }.onFailure { err ->
                        onShowMessage(err.localizedMessage ?: "Eksportda xatolik.")
                    }
                }
            }
        )
    }

    if (showDatePickerDialog) {
        JournalDayPickerDialog(
            monthKey = selectedMonth,
            existingDates = monthDates.toSet(),
            onDismiss = { showDatePickerDialog = false },
            onSelectDate = { picked ->
                customAddedDates = customAddedDates + picked
                activeDate = picked
                showDatePickerDialog = false
            }
        )
    }

    // Batch Grade / Homework Dialog
    if (showBatchGradeDialog) {
        JournalBatchGradeDialog(
            groupName = selectedGroupName,
            date = effectiveActiveDate,
            studentCount = filteredStudents.size,
            onDismiss = { showBatchGradeDialog = false },
            onConfirm = { title, score, comment ->
                onBatchGradeGroup(filteredStudents, effectiveActiveDate, title, score, comment)
                showBatchGradeDialog = false
            }
        )
    }
}

private enum class JournalTableView(val label: String) {
    UMUMIY("Umumiy"),
    VAZIFA("Vazifa jadvali"),
    TEST("Test jadvali"),
    BALL("Ball jadvali")
}

/** Ball jadvali baholari o'quvchi kesimida (faqat ko'rish). Tahrirlash ball jadvali oynasida qoladi. */
@Composable
private fun GradeOverviewCard(table: GradeTable?, students: List<StudentRecord>) {
    CleanCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Ball jadvali (faqat körish)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            when {
                table == null -> Text("Yuklanmoqda yoki malumot olinmadi.", style = MaterialTheme.typography.bodyMedium)
                table.columns.isEmpty() -> Text(
                    "Hali ball katakçaları yöq. Ball jadvali oynasida katakça qöşing.",
                    style = MaterialTheme.typography.bodyMedium
                )
                else -> Column(modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Öquvçi", modifier = Modifier.width(FROZEN_COL_WIDTH), fontWeight = FontWeight.Bold, maxLines = 1)
                        table.columns.forEach { col ->
                            Text(col.name, modifier = Modifier.width(90.dp), fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                        Text("Ört.", modifier = Modifier.width(70.dp), fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    students.forEach { st ->
                        val scores = table.columns.mapNotNull { col -> table.scoreOf(col.id, st.id) }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(st.fullName, modifier = Modifier.width(FROZEN_COL_WIDTH), maxLines = 1)
                            table.columns.forEach { col ->
                                val v = table.scoreOf(col.id, st.id)
                                Text(
                                    text = v?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString() } ?: "—",
                                    modifier = Modifier.width(90.dp)
                                )
                            }
                            Text(
                                text = if (scores.isEmpty()) "—" else scores.average().roundToInt().toString(),
                                modifier = Modifier.width(70.dp),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class JournalCellVisual(
    val attBadge: String,
    val attColor: Color,
    val scoreLabel: String,
    val scoreColor: Color,
    val bgColor: Color,
    // Vazifa bahosi bilan birga o'sha kuni kiritilgan test foizi (masalan "T92")
    val testLabel: String? = null
)

@Composable
private fun resolveJournalCellVisual(
    att: AttendanceRecord?,
    hw: HomeworkRecord?,
    testPct: Double? = null,
    showAttendance: Boolean = true
): JournalCellVisual {
    val attEnum = att?.statusEnum()
    val attBadge = if (!showAttendance) "" else when (attEnum) {
        AttendanceStatus.KELDI -> "K"
        AttendanceStatus.KECHIKDI -> "Kch"
        AttendanceStatus.KELMADI -> "Y"
        AttendanceStatus.SABABLI -> "S"
        null -> if (hw == null) "·" else ""
    }
    val attColor = when (attEnum) {
        AttendanceStatus.KELDI -> SuccessGreen
        AttendanceStatus.KECHIKDI -> WarningAmber
        AttendanceStatus.KELMADI -> ErrorRed
        AttendanceStatus.SABABLI -> PrimaryBlue
        null -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val score = hw?.readinessScore?.toInt()
    // Baho qo'yilmagan katak "+" bilan ko'rinadi, shunda bo'sh joylar darhol seziladi
    // Uy vazifasi bahosi bo'lmasa, o'sha kuni topshirilgan test foizi ko'rsatiladi (T belgisi bilan)
    val testScore = if (score == null && testPct != null) testPct.roundToInt() else null
    val shown = score ?: testScore
    val scoreLabel = when {
        score != null -> score.toString()
        testScore != null -> "T$testScore"
        else -> "+"
    }
    val scoreColor = when {
        shown == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
        shown >= 95 -> Color(0xFFB7791F)
        shown >= 85 -> SuccessGreen
        shown >= 70 -> PrimaryBlue
        shown >= 50 -> WarningAmber
        else -> ErrorRed
    }

    val bgColor = when {
        shown != null && shown >= 95 -> Color(0xFFFFE9A8)
        shown != null && shown >= 85 -> SuccessContainer.copy(alpha = 0.55f)
        shown != null && shown >= 70 -> PrimaryContainerBlue.copy(alpha = 0.55f)
        shown != null && shown >= 50 -> WarningContainer.copy(alpha = 0.55f)
        shown != null -> ErrorContainer.copy(alpha = 0.55f)
        attEnum == AttendanceStatus.KELDI -> SuccessContainer.copy(alpha = 0.30f)
        attEnum == AttendanceStatus.KECHIKDI -> WarningContainer.copy(alpha = 0.30f)
        attEnum == AttendanceStatus.KELMADI -> ErrorContainer.copy(alpha = 0.32f)
        attEnum == AttendanceStatus.SABABLI -> PrimaryContainerBlue.copy(alpha = 0.30f)
        else -> Color.Transparent
    }
    // Vazifa bahosi asosiy bo'lib qoladi; test bali ham alohida ko'rinadi, u yo'qolmaydi
    val testLabel = if (score != null && testPct != null) "T${testPct.roundToInt()}" else null
    return JournalCellVisual(attBadge, attColor, scoreLabel, scoreColor, bgColor, testLabel)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalCellEditorDialog(
    student: StudentRecord,
    date: String,
    existingAttendance: AttendanceRecord?,
    existingHomework: HomeworkRecord?,
    existingTestPercent: Int? = null,
    onDismiss: () -> Unit,
    onSaveTestScore: (String, Int) -> Unit = { _, _ -> },
    onSave: (AttendanceStatus, String, Int?, String, String) -> Unit
) {
    var testTitle by remember { mutableStateOf("") }
    // Mavjud test bali oldindan to'ldiriladi, shunda o'qituvchi uni ko'radi va tahrirlay oladi
    var testScoreText by remember { mutableStateOf(existingTestPercent?.toString().orEmpty()) }
    var status by remember { mutableStateOf(existingAttendance?.statusEnum() ?: AttendanceStatus.KELDI) }
    var attNote by remember { mutableStateOf(existingAttendance?.note.orEmpty()) }
    var includeGrade by remember { mutableStateOf(existingHomework != null) }
    var scoreFloat by remember { mutableFloatStateOf((existingHomework?.readinessScore ?: 90L).toFloat()) }
    var hwTitle by remember { mutableStateOf(existingHomework?.title ?: "Dars faoliyati") }
    var hwComment by remember { mutableStateOf(existingHomework?.teacherComment.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(student.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("Jurnal sanasi: $date", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. Davomat holati:", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    AttendanceStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.shortUz) }
                        )
                    }
                }
                OutlinedTextField(
                    value = attNote,
                    onValueChange = { attNote = it },
                    label = { Text("Davomat izohi (ixtiyoriy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("2. Tezkor baho (0–100 ball):", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = !includeGrade,
                        onClick = { includeGrade = false },
                        label = { Text("Bahosiz") }
                    )
                    listOf(100, 95, 90, 85, 80, 75, 70, 65, 60, 50, 40, 0).forEach { preset ->
                        FilterChip(
                            selected = includeGrade && scoreFloat.toInt() == preset,
                            onClick = {
                                includeGrade = true
                                scoreFloat = preset.toFloat()
                            },
                            label = { Text("$preset") }
                        )
                    }
                }

                if (includeGrade) {
                    Text(
                        text = "Tanlangan ball: ${scoreFloat.toInt()} / 100",
                        style = MaterialTheme.typography.labelMedium.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                    Slider(
                        value = scoreFloat,
                        onValueChange = { scoreFloat = it },
                        valueRange = 0f..100f
                    )
                    OutlinedTextField(
                        value = hwTitle,
                        onValueChange = { hwTitle = it },
                        label = { Text("Mavzu / Vazifa nomi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = hwComment,
                        onValueChange = { hwComment = it },
                        label = { Text("Ustoz izohi") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("3. Test balli (ixtiyoriy):", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = testTitle,
                    onValueChange = { testTitle = it },
                    label = { Text("Test nomi (masalan: Qoğoz test, 12-dekabr)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = testScoreText,
                    onValueChange = { v -> testScoreText = v.filter { it.isDigit() }.take(3) },
                    label = { Text("Test foizi (0–100)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth().testTag("journal_test_score_field")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    testScoreText.toIntOrNull()?.takeIf { it in 0..100 }?.let { pct ->
                        onSaveTestScore(testTitle.trim(), pct)
                    }
                    onSave(
                        status,
                        attNote,
                        if (includeGrade) scoreFloat.toInt() else null,
                        if (includeGrade) hwTitle else "",
                        if (includeGrade) hwComment else ""
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("journal_cell_save_button")
            ) {
                Text("Saqlaş", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Bekor qiliş")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalDayPickerDialog(
    monthKey: String,
    existingDates: Set<String>,
    onDismiss: () -> Unit,
    onSelectDate: (String) -> Unit
) {
    val maxDay = remember(monthKey) {
        val parts = monthKey.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 1
        Calendar.getInstance().apply { set(y, (m - 1).coerceIn(0, 11), 1) }
            .getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sana tanlaş ($monthKey)") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Jurnalga qöşiş yoki faollaştiriş uçun kunni tanlang:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    for (day in 1..maxDay) {
                        val fullDate = "$monthKey-${String.format(Locale.US, "%02d", day)}"
                        val alreadyInSheet = fullDate in existingDates
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (alreadyInSheet) PrimaryContainerBlue else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (alreadyInSheet) PrimaryBlue else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                            ),
                            modifier = Modifier
                                .size(width = 44.dp, height = 40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectDate(fullDate) }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = day.toString(),
                                    style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle),
                                    color = if (alreadyInSheet) PrimaryBlue else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (alreadyInSheet) FontWeight.Bold else FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Yopiş") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalBatchGradeDialog(
    groupName: String,
    date: String,
    studentCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (title: String, score: Int, comment: String) -> Unit
) {
    var title by remember { mutableStateOf("Dars faoliyati ($date)") }
    var scoreFloat by remember { mutableFloatStateOf(85f) }
    var comment by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Guruhga ommaviy baho qöyiş") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "$groupName ($studentCount nafar öquvçi) • Sana: $date",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Dars / Vazifa mavzusi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(100, 90, 85, 80, 70, 60).forEach { preset ->
                        FilterChip(
                            selected = scoreFloat.toInt() == preset,
                            onClick = { scoreFloat = preset.toFloat() },
                            label = { Text("$preset") }
                        )
                    }
                }
                Text("Baho: ${scoreFloat.toInt()} / 100", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = scoreFloat,
                    onValueChange = { scoreFloat = it },
                    valueRange = 0f..100f
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Umumiy izoh (ixtiyoriy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(title, scoreFloat.toInt(), comment) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Barçaga qöyiş", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Bekor qiliş")
            }
        }
    )
}

private fun shortUzWeekday(yyyyMmDd: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(yyyyMmDd) ?: return ""
        val cal = Calendar.getInstance().apply { time = parsed }
        when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "Du"
            Calendar.TUESDAY -> "Se"
            Calendar.WEDNESDAY -> "Ch"
            Calendar.THURSDAY -> "Pa"
            Calendar.FRIDAY -> "Ju"
            Calendar.SATURDAY -> "Sh"
            Calendar.SUNDAY -> "Ya"
            else -> ""
        }
    } catch (_: Exception) {
        ""
    }
}


@Composable
private fun JournalReasonDialog(
    title: String,
    description: String,
    confirmText: String,
    requireReason: Boolean,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var reason by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(description, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(200) },
                    label = { Text(if (requireReason) "Sabab (majburiy)" else "Sabab (ixtiyoriy)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(reason.trim()) },
                enabled = !requireReason || reason.isNotBlank()
            ) { Text(confirmText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qiliş") } }
    )
}

@Composable
private fun JournalRequestsDialog(
    requests: List<JournalLockRepository.UnlockRequest>,
    onDecide: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Oçiş sörovlari") },
        text = {
            if (requests.isEmpty()) {
                Text("Kutilayotgan sörov yöq.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    requests.forEach { r ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${r.date} • ${r.teacherName}", fontWeight = FontWeight.Bold)
                            Text(r.reason, style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { onDecide(r.id, true) }) { Text("Tasdiqlaş") }
                                TextButton(onClick = { onDecide(r.id, false) }) { Text("Rad etiş") }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Yopiş") } }
    )
}

@Composable
private fun JournalHistoryDialog(
    history: List<JournalLockRepository.HistoryEntry>,
    onDismiss: () -> Unit
) {
    val fmt = remember {
        SimpleDateFormat("dd.MM HH:mm", Locale.US).apply { timeZone = TimeZone.getTimeZone("Asia/Tashkent") }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Muzlatiş tarixi") },
        text = {
            if (history.isEmpty()) {
                Text("Hali amallar yöq.")
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    history.forEach { h ->
                        val action = when (h.action) {
                            "OCHILDI" -> "oçdi"
                            "QAYTA_MUZLATILDI" -> "qayta muzlatdi"
                            "SÖRALDI" -> "oçişni söradi"
                            "SÖROV_TASDIQLANDI" -> "sörovni tasdiqladi"
                            "SÖROV_RAD_ETILDI" -> "sörovni rad etdi"
                            else -> h.action
                        }
                        Column {
                            Text(
                                "${fmt.format(Date(h.atEpoch * 1000L))} • ${h.actor} $action (${h.date})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (h.reason.isNotBlank()) {
                                Text(h.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Yopiş") } }
    )
}

/** Jurnal ranglari izohi: nima nimani anglatişini körsatadi. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun JournalLegend() {
    val items = listOf(
        Color(0xFFBFE6FF) to "Muzlagan kun (qulflangan)",
        Color(0xFFFFF1E6) to "Dam oliş kuni",
        Color(0xFFF5C451) to "95+ ball (oltin)",
        Color(0xFFE6F0FF) to "Böş katak: + bosing"
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    ) {
        items.forEach { (color, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(color)
                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                )
                Spacer(Modifier.width(6.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Muzlagan kun katakchasi: muz rangi, yoriqlar, qor zarralari va yaltiroq yuqori qism. */
@Composable
private fun IcyCellBackground(seed: Int, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        drawRect(
            Brush.verticalGradient(
                listOf(Color(0xFFF5FBFF), Color(0xFFCFEBFA), Color(0xFF9ED3F0))
            )
        )
        val rnd = java.util.Random(seed.toLong())
        repeat(3) {
            var x = rnd.nextFloat() * size.width
            var y = rnd.nextFloat() * size.height
            val path = Path().apply { moveTo(x, y) }
            repeat(4) {
                x += (rnd.nextFloat() - 0.5f) * size.width * 0.4f
                y += (rnd.nextFloat() - 0.5f) * size.height * 0.5f
                path.lineTo(x, y)
            }
            drawPath(path, Color.White.copy(alpha = 0.9f), style = Stroke(width = 1.2f))
            drawPath(path, Color(0xFF4FA3D1).copy(alpha = 0.30f), style = Stroke(width = 0.6f))
        }
        repeat(8) {
            drawCircle(
                color = Color.White.copy(alpha = 0.95f),
                radius = 0.8f + rnd.nextFloat() * 1.6f,
                center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
            )
        }
        drawRect(
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.7f), Color.Transparent),
                endY = size.height * 0.45f
            )
        )
        drawRect(Color(0xFF7FC3E6), style = Stroke(width = 1.5f))
    }
}
