package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material3.AlertDialog
import com.example.ui.components.ExportPeriod
import com.example.data.remote.PortalApi
import org.json.JSONObject
import com.example.ui.components.ExportPeriodDialog
import com.example.ui.components.exportPeriodLabel
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.domain.model.PaymentType
import com.example.domain.model.ReportKind
import com.example.domain.model.StudentAnalytics
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ModernIconSquircleButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.ModernToolbarButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.components.ToolbarButtonTone
import com.example.ui.components.formatSoum
import com.example.ui.components.saveExportToDownloads
import com.example.ui.components.saveOrShareExport
import com.example.ui.components.sharePlainTextSafely
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.adaptiveSuccessColor
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PaymentsScreen(
    data: SessionData,
    onRecordPayment: (StudentAnalytics, String, Double, PaymentType, String) -> Unit,
    onTriggerDebtReminders: () -> Unit,
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var selectedMonth by remember { mutableStateOf(MainViewModel.currentMonthKey()) }
    var showOnlyDebtors by remember { mutableStateOf(false) }
    var paymentTarget by remember { mutableStateOf<StudentAnalytics?>(null) }
    var showPayDialog by remember { mutableStateOf(false) }

    val totalDue = data.studentAnalytics.sumOf { it.currentMonthDue }
    val totalPaid = data.studentAnalytics.sumOf { it.currentMonthPaid }
    val totalDebt = data.studentAnalytics.sumOf { it.currentMonthDebt }

    val displayed = remember(data.studentAnalytics, showOnlyDebtors) {
        if (showOnlyDebtors) data.studentAnalytics.filter { it.currentMonthDebt > 0.0 }
        else data.studentAnalytics
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (data.studentAnalytics.isNotEmpty()) {
                FloatingActionButton(
                    onClick = {
                        paymentTarget = data.studentAnalytics.first()
                        showPayDialog = true
                    },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_payment_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "To'lov qo'shish")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Oylik to'lovlar hisoboti ($selectedMonth)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ModernIconSquircleButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                            contentDescription = "Oldingi oy",
                            onClick = { selectedMonth = MainViewModel.shiftMonthString(selectedMonth, -1) }
                        )
                        OutlinedTextField(
                            value = selectedMonth,
                            onValueChange = { selectedMonth = it },
                            label = { Text("Hisobot oyi (YYYY-MM)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        ModernIconSquircleButton(
                            icon = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Keyingi oy",
                            onClick = { selectedMonth = MainViewModel.shiftMonthString(selectedMonth, 1) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Reja", style = MaterialTheme.typography.labelSmall)
                            Text(formatSoum(totalDue), style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle))
                        }
                        Column {
                            Text("To'landi", style = MaterialTheme.typography.labelSmall)
                            Text(formatSoum(totalPaid), style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle), color = adaptiveSuccessColor())
                        }
                        Column {
                            Text("Qarzdorlik", style = MaterialTheme.typography.labelSmall)
                            Text(formatSoum(totalDebt), style = MaterialTheme.typography.labelLarge.merge(TabularNumberStyle), color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = !showOnlyDebtors,
                            onClick = { showOnlyDebtors = false },
                            label = { Text("Barchasi (${data.studentAnalytics.size})") }
                        )
                        FilterChip(
                            selected = showOnlyDebtors,
                            onClick = { showOnlyDebtors = true },
                            label = { Text("Qarzdorlar (${data.studentAnalytics.count { it.currentMonthDebt > 0 }})") }
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    ModernSecondaryButton(
                        text = "Qarzdorlarga eslatma yuborish",
                        icon = Icons.Default.NotificationsActive,
                        tonal = true,
                        onClick = onTriggerDebtReminders
                    )
                }
            }

            if (displayed.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "To'lov yozuvlari topilmadi",
                        subtitle = "O'quvchilar qo'shilganda oylik hisob-kitob avtomatik ko'rsatiladi."
                    )
                }
            } else {
                items(displayed, key = { it.student.id }) { item ->
                    val hasDebt = item.currentMonthDebt > 0.0
                    CleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            paymentTarget = item
                            showPayDialog = true
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.student.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Belgilangan: ${formatSoum(item.currentMonthDue)} (Chegirma: ${item.student.discountPercent.toInt()}%)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = if (hasDebt) "Qarz: ${formatSoum(item.currentMonthDebt)}" else "To'langan",
                                containerColor = if (hasDebt) ErrorContainer else SuccessContainer,
                                contentColor = if (hasDebt) ErrorRed else SuccessGreen
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "To'langan: ${formatSoum(item.currentMonthPaid)} • Qolgan qarzdorlik = Belgilangan − To'langan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasDebt) {
                            Spacer(Modifier.height(10.dp))
                            ModernSecondaryButton(
                                text = "To'liq to'lash (${formatSoum(item.currentMonthDebt)})",
                                icon = Icons.Default.CheckCircle,
                                tonal = true,
                                accentColor = SuccessGreen,
                                onClick = {
                                    onRecordPayment(
                                        item,
                                        selectedMonth,
                                        item.currentMonthDebt,
                                        PaymentType.TOLIQ,
                                        "Tezkor to'liq to'lov"
                                    )
                                },
                                modifier = Modifier.testTag("quick_settle_debt_${item.student.id}")
                            )
                        }
                    }
                }
            }

            if (data.payments.isNotEmpty()) {
                item {
                    SectionHeader(
                        title = "Oxirgi to'lovlar tarixi",
                        countText = "${data.payments.take(15).size} ta"
                    )
                }
                items(data.payments.take(15), key = { it.id }) { p ->
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${p.paymentDate} (${p.monthKey}) • ${p.typeEnum().labelUz}", style = MaterialTheme.typography.bodySmall)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(formatSoum(p.paidAmount), style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle), color = adaptiveSuccessColor(), fontWeight = FontWeight.Bold)
                                ModernIconSquircleButton(
                                    icon = Icons.Default.Share,
                                    contentDescription = "Kvitansiyani ulashish",
                                    tint = PrimaryBlue,
                                    onClick = {
                                        val receipt = MainViewModel.buildPaymentReceiptText(data.center.name, p)
                                        val ok = sharePlainTextSafely(
                                            context = context,
                                            subject = "To'lov kvitansiyasi — ${p.studentName}",
                                            chooserTitle = "Kvitansiyani ulashish",
                                            text = receipt
                                        )
                                        if (!ok) {
                                            clipboardManager.setText(AnnotatedString(receipt))
                                            onShowMessage("Kvitansiya matni buferga nusxalandi.")
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPayDialog && paymentTarget != null) {
        RecordPaymentDialog(
            allStudents = data.studentAnalytics,
            initialTarget = paymentTarget!!,
            monthKey = selectedMonth,
            onDismiss = { showPayDialog = false },
            onConfirm = { target, amount, type, note ->
                onRecordPayment(target, selectedMonth, amount, type, note)
                showPayDialog = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun RecordPaymentDialog(
    allStudents: List<StudentAnalytics>,
    initialTarget: StudentAnalytics,
    monthKey: String,
    onDismiss: () -> Unit,
    onConfirm: (StudentAnalytics, Double, PaymentType, String) -> Unit
) {
    var selected by remember { mutableStateOf(initialTarget) }
    var menuOpen by remember { mutableStateOf(false) }
    var amountStr by remember {
        mutableStateOf(
            initialTarget.currentMonthDebt.takeIf { it > 0 }?.toLong()?.toString()
                ?: initialTarget.currentMonthDue.toLong().toString()
        )
    }
    var payType by remember { mutableStateOf(PaymentType.TOLIQ) }
    var note by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("To'lov kiritish ($monthKey)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ExposedDropdownMenuBox(expanded = menuOpen, onExpandedChange = { menuOpen = !menuOpen }) {
                    OutlinedTextField(
                        value = selected.student.fullName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("O'quvchi") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = menuOpen) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        allStudents.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.student.fullName} (Qarz: ${formatSoum(st.currentMonthDebt)})") },
                                onClick = {
                                    selected = st
                                    amountStr = st.currentMonthDebt.takeIf { it > 0 }?.toLong()?.toString() ?: st.currentMonthDue.toLong().toString()
                                    menuOpen = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = amountStr,
                    onValueChange = {
                        amountStr = it.filter { ch -> ch.isDigit() }
                        validationError = null
                    },
                    label = { Text("To'langan summa (so'm)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PaymentType.entries.forEach { t ->
                        FilterChip(
                            selected = payType == t,
                            onClick = { payType = t },
                            label = { Text(t.labelUz) }
                        )
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Izoh") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (validationError != null) {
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
                    val parsed = amountStr.toDoubleOrNull() ?: 0.0
                    if (parsed <= 0.0) {
                        validationError = "To'lov summasi 0 dan katta bo'lishi kerak."
                    } else {
                        onConfirm(selected, parsed, payType, note)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Saqlash") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Bekor qilish") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReportsScreen(
    data: SessionData,
    onExportFile: suspend (ReportKind, Boolean, String?, String?) -> Result<File>,
    onExportStudent: suspend (String, Boolean, String?, String?) -> Result<File> = { _, _, _, _ ->
        Result.failure(IllegalStateException("O'quvchi hisoboti sozlanmagan."))
    },
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var exportingTag by remember { mutableStateOf<String?>(null) }
    // Hisobot davri: null = markaz ochilganidan bugungacha (hammasi)
    var reportPeriod by remember { mutableStateOf<ExportPeriod?>(null) }
    var showPeriodDialog by remember { mutableStateOf(false) }
    var selectedStudentId by remember { mutableStateOf<String?>(null) }
    var studentMenuOpen by remember { mutableStateOf(false) }
    if (showPeriodDialog) {
        ExportPeriodDialog(
            title = "Hisobot davrini tanlang",
            onDismiss = { showPeriodDialog = false },
            onConfirm = { period ->
                reportPeriod = if (period.from == null) null else period
                showPeriodDialog = false
                onShowMessage("Davr tanlandi. Endi PDF yoki Excel tugmasini bosing.")
            },
            confirmLabel = "Tanlash",
            showSaveNote = false
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Hisobotlar va Eksport Markazi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Har bir hisobotni Excel (.xlsx) yoki PDF formatida yaratib, ulashishingiz mumkin. Belgilar: K — keldi, Kch — kechikdi, Y — kelmadi, S — sababli. Ballar 0–100 oralig'ida ko'rsatiladi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Hammasini yuklab olish", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Markaz ochilgan kundan bugungacha barcha hisobotlar Excel formatida Downloads/Talim Nazorati papkasiga yuklanadi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                ModernToolbarButton(
                    text = if (exportingTag == "all") "Yuklanmoqda..." else "Hammasini yuklab olish",
                    icon = Icons.Default.TableView,
                    tone = ToolbarButtonTone.PRIMARY,
                    enabled = exportingTag == null,
                    isLoading = exportingTag == "all",
                    onClick = {
                        exportingTag = "all"
                        scope.launch {
                            var saved = 0
                            val failed = mutableListOf<String>()
                            val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                            for (kind in ReportKind.entries) {
                                val res = onExportFile(kind, true, null, null)
                                val file = res.getOrNull()
                                if (file != null && saveExportToDownloads(context, file, mime) != null) saved++
                                else failed.add(kind.titleUz)
                            }
                            exportingTag = null
                            onShowMessage(
                                if (failed.isEmpty()) "$saved ta hisobot Downloads/Talim Nazorati papkasiga yuklandi."
                                else "$saved ta yuklandi. Yuklanmadi: ${failed.joinToString()}"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("export_all_reports")
                )
            }
        }

        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Eksport davri", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = exportPeriodLabel(reportPeriod),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                ModernToolbarButton(
                    text = "Davrni o'zgartirish",
                    icon = Icons.Default.DateRange,
                    tone = ToolbarButtonTone.OUTLINED,
                    enabled = exportingTag == null,
                    onClick = { showPeriodDialog = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("report_period_button")
                )
            }
        }

        item {
            if (!PortalApi.adminKey.isNullOrBlank()) {
                var dueText by remember(data.center.paymentDueDay) { mutableStateOf(data.center.paymentDueDay.toString()) }
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Text("To'lov kuni", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Har oyning shu kunidan 3 kun oldin, to'lamagan o'quvchilar ota-onasiga eslatma boradi (4–28).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = dueText,
                        onValueChange = { dueText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Kun") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    ModernToolbarButton(
                        text = "Saqlash",
                        icon = Icons.Default.DateRange,
                        tone = ToolbarButtonTone.PRIMARY,
                        onClick = {
                            val day = dueText.toIntOrNull()
                            if (day == null || day !in 4..28) {
                                onShowMessage("To'lov kuni 4 va 28 oralig'ida bo'lishi kerak.")
                            } else {
                                scope.launch {
                                    runCatching {
                                        PortalApi.postAdmin(
                                            "/api/center/payment-due-day",
                                            JSONObject().put("centerId", data.center.id).put("day", day)
                                        )
                                    }.onSuccess { onShowMessage("To'lov kuni saqlandi: $day") }
                                        .onFailure { err -> onShowMessage(err.localizedMessage ?: "Saqlashda xatolik.") }
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp).testTag("payment_due_save")
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        item {
            val selectedStudent = data.students.firstOrNull { it.id == selectedStudentId }
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("O'quvchi bo'yicha hisobot", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Tanlangan o'quvchining davomati, vazifalari, testlari va to'lovlari — tanlangan davr bo'yicha.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                ExposedDropdownMenuBox(expanded = studentMenuOpen, onExpandedChange = { studentMenuOpen = !studentMenuOpen }) {
                    OutlinedTextField(
                        value = selectedStudent?.fullName ?: "O'quvchini tanlang",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("O'quvchi") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = studentMenuOpen) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = studentMenuOpen, onDismissRequest = { studentMenuOpen = false }) {
                        data.students.sortedBy { it.fullName }.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.groupName})") },
                                onClick = {
                                    selectedStudentId = st.id
                                    studentMenuOpen = false
                                }
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val studentId = selectedStudentId
                    ModernToolbarButton(
                        text = if (exportingTag == "student_pdf") "Yuklanmoqda..." else "PDF",
                        icon = Icons.Default.PictureAsPdf,
                        tone = ToolbarButtonTone.PRIMARY,
                        enabled = studentId != null && exportingTag == null,
                        isLoading = exportingTag == "student_pdf",
                        onClick = {
                            if (studentId == null) return@ModernToolbarButton
                            exportingTag = "student_pdf"
                            scope.launch {
                                val res = onExportStudent(studentId, false, reportPeriod?.from, reportPeriod?.to)
                                exportingTag = null
                                res.onSuccess { file ->
                                    if (!saveOrShareExport(context, file, "application/pdf", onShowMessage)) {
                                        onShowMessage("PDF yaratildi (${file.name}), ulashish ilovasi topilmadi.")
                                    }
                                }.onFailure { err -> onShowMessage(err.localizedMessage ?: "PDF yaratishda xatolik.") }
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("student_report_pdf")
                    )
                    ModernToolbarButton(
                        text = if (exportingTag == "student_xlsx") "Yuklanmoqda..." else "Excel (.xlsx)",
                        icon = Icons.Default.TableView,
                        tone = ToolbarButtonTone.OUTLINED,
                        enabled = studentId != null && exportingTag == null,
                        isLoading = exportingTag == "student_xlsx",
                        onClick = {
                            if (studentId == null) return@ModernToolbarButton
                            exportingTag = "student_xlsx"
                            scope.launch {
                                val res = onExportStudent(studentId, true, reportPeriod?.from, reportPeriod?.to)
                                exportingTag = null
                                res.onSuccess { file ->
                                    val mime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                                    if (!saveOrShareExport(context, file, mime, onShowMessage)) {
                                        onShowMessage("Excel yaratildi (${file.name}), ulashish ilovasi topilmadi.")
                                    }
                                }.onFailure { err -> onShowMessage(err.localizedMessage ?: "Excel yaratishda xatolik.") }
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("student_report_xlsx")
                    )
                }
            }
        }

        items(ReportKind.entries, key = { it.name }) { kind ->
            val pdfKey = "pdf_${kind.name}"
            val xlsxKey = "xlsx_${kind.name}"
            val busy = exportingTag != null

            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text(kind.titleUz, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(kind.subtitleUz, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ModernToolbarButton(
                        text = if (exportingTag == pdfKey) "Yuklanmoqda..." else "PDF eksport",
                        icon = Icons.Default.PictureAsPdf,
                        tone = ToolbarButtonTone.PRIMARY,
                        enabled = !busy,
                        isLoading = exportingTag == pdfKey,
                        onClick = {
                            exportingTag = pdfKey
                            scope.launch {
                                val res = onExportFile(kind, false, reportPeriod?.from, reportPeriod?.to)
                                exportingTag = null
                                res.onSuccess { file ->
                                    val shared = saveOrShareExport(context, file, "application/pdf", onShowMessage)
                                    if (!shared) {
                                        onShowMessage("PDF fayl yaratildi (${file.name}), ulashish ilovasi topilmadi.")
                                    }
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "PDF yaratishda xatolik.")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_pdf_${kind.name}")
                    )
                    ModernToolbarButton(
                        text = if (exportingTag == xlsxKey) "Yuklanmoqda..." else "Excel (.xlsx)",
                        icon = Icons.Default.TableView,
                        tone = ToolbarButtonTone.OUTLINED,
                        enabled = !busy,
                        isLoading = exportingTag == xlsxKey,
                        onClick = {
                            exportingTag = xlsxKey
                            scope.launch {
                                val res = onExportFile(kind, true, reportPeriod?.from, reportPeriod?.to)
                                exportingTag = null
                                res.onSuccess { file ->
                                    val shared = saveOrShareExport(
                                        context,
                                        file,
                                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                        onShowMessage
                                    )
                                    if (!shared) {
                                        onShowMessage("Excel fayl yaratildi (${file.name}), ulashish ilovasi topilmadi.")
                                    }
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "Excel yaratishda xatolik.")
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("export_xlsx_${kind.name}")
                    )
                }
            }
        }
    }
}
