package com.example.ui.screens

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.data.documents.ParsedTestImportResult
import com.example.data.remote.TestPdfRepository
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import com.example.R
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.documents.DocumentImportExportEngine
import com.example.domain.model.AssessmentTest
import com.example.domain.model.OmrBlankSheetConfig
import com.example.domain.model.QuestionType
import com.example.domain.model.StudentRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestAvailabilityMode
import com.example.domain.model.TestQuestion
import com.example.domain.model.TestWindowStatus
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.HorizontalDivider
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.ModernSegmentedControl
import com.example.ui.components.ModernToolbarButton
import com.example.ui.components.StatusPill
import com.example.ui.components.ToolbarButtonTone
import com.example.ui.components.shareFileWithProvider
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OnPrimaryContainerBlue
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.theme.adaptiveSuccessColor
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TestsScreen(
    data: SessionData,
    lastAttempt: TestAttempt?,
    onClearLastAttempt: () -> Unit,
    onCreateTest: (String, String, String, Int, List<TestQuestion>, String, Long, Long, TestPdfRepository.PickedPdf?) -> Unit,
    onImportFromFile: (Uri, String, (ParsedTestImportResult) -> Unit) -> Unit,
    onStartOnlineTest: (AssessmentTest, StudentRecord) -> Unit,
    onOpenOmrScanner: (AssessmentTest) -> Unit,
    onPrintOmrPdf: suspend (AssessmentTest) -> Result<File>,
    onPrintOmrKeyPdf: suspend (AssessmentTest) -> Result<File> = { Result.failure(IllegalStateException("Mavjud emas")) },
    onPrintCustomBlankPdf: suspend (OmrBlankSheetConfig) -> Result<File> = { Result.failure(IllegalStateException("Mavjud emas")) },
    onDuplicateTest: (AssessmentTest) -> Unit = {},
    onAttachTestPdf: (AssessmentTest, String, String) -> Unit = { _, _, _ -> },
    onAssignTestGroup: (AssessmentTest, String) -> Unit = { _, _ -> },
    onAssignTestStudents: (AssessmentTest, List<String>) -> Unit = { _, _ -> },
    onDeleteTest: (String) -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCreateDialog by remember { mutableStateOf(false) }
    // Test kartasidagi "PDF" tugmasi: fayl tanlanadi, so'ng testga yuklanadi
    var pdfTargetTest by remember { mutableStateOf<AssessmentTest?>(null) }
    // Test kartasidagi "Sinf" tugmasi: test qaysi sinfga biriktirilishini tanlaydi
    var groupTargetTest by remember { mutableStateOf<AssessmentTest?>(null) }
    var studentTargetTest by remember { mutableStateOf<AssessmentTest?>(null) }
    val pdfContext = LocalContext.current
    val pdfScope = rememberCoroutineScope()
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val target = pdfTargetTest
        pdfTargetTest = null
        if (uri != null && target != null) {
            pdfScope.launch {
                val picked = withContext(Dispatchers.IO) { TestPdfRepository.readPicked(pdfContext, uri) }
                if (picked != null) onAttachTestPdf(target, picked.fileName, picked.dataBase64)
            }
        }
    }
    var showCustomBlankDialog by remember { mutableStateOf(false) }
    var selectStudentTest by remember { mutableStateOf<AssessmentTest?>(null) }
    var printingTestId by remember { mutableStateOf<String?>(null) }
    var selectedGroupFilter by remember { mutableStateOf<String?>(null) }
    var attemptsDialogTest by remember { mutableStateOf<AssessmentTest?>(null) }
    var reviewAttemptPair by remember { mutableStateOf<Pair<AssessmentTest, TestAttempt>?>(null) }
    var deleteConfirmTest by remember { mutableStateOf<AssessmentTest?>(null) }
    var nowEpochSec by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowEpochSec = System.currentTimeMillis() / 1000L
        }
    }

    val canManageTests = data.isAdmin || data.myTeacherRecord?.canManageTests != false

    val filteredTests = remember(data.tests, selectedGroupFilter) {
        if (selectedGroupFilter == null) data.tests
        else data.tests.filter { it.groupId == selectedGroupFilter || it.groupId.isBlank() }
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        floatingActionButton = {
            if (canManageTests) {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("add_test_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Yangi test")
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (lastAttempt != null) {
                item {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        if (lastAttempt.percentage >= 80.0) {
                            Image(
                                painter = painterResource(id = R.drawable.ill_trophy_scene),
                                contentDescription = "A'lo natija",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(120.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Oxirgi topshirilgan test natijasi", style = MaterialTheme.typography.titleMedium, color = adaptiveSuccessColor())
                            TextButton(onClick = onClearLastAttempt) { Text("Yopish") }
                        }
                        Text("${lastAttempt.testTitle} (${lastAttempt.modeEnum().labelUz})", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "To'g'ri: ${lastAttempt.correctCount} | Xato: ${lastAttempt.wrongCount} | Foiz: ${String.format(Locale.US, "%.1f%%", lastAttempt.percentage)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Rasch Theta: ${String.format(Locale.US, "%.2f", lastAttempt.raschTheta)} (SE: ${String.format(Locale.US, "%.2f", lastAttempt.raschSe)})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (lastAttempt.wrongQuestions.isNotEmpty()) {
                            Text(
                                text = "Xato qilingan savollar: ${lastAttempt.wrongQuestions.joinToString(", ")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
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
                            Text(
                                text = "Mustaqil OMR Blanka Yaratuvchi",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Savol matni kiritmasdan 10–60 yopiq + 0–15 ochiq savolli A4 PDF blanka yarating.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        ModernToolbarButton(
                            text = "Blanka PDF",
                            icon = Icons.Default.DocumentScanner,
                            tone = ToolbarButtonTone.PRIMARY,
                            onClick = { showCustomBlankDialog = true },
                            modifier = Modifier.testTag("open_custom_blank_generator_button")
                        )
                    }
                }
            }

            if (data.groups.isNotEmpty()) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedGroupFilter == null,
                            onClick = { selectedGroupFilter = null },
                            label = { Text("Barcha testlar") }
                        )
                        data.groups.forEach { g ->
                            FilterChip(
                                selected = selectedGroupFilter == g.id,
                                onClick = { selectedGroupFilter = g.id },
                                label = { Text(g.name) }
                            )
                        }
                    }
                }
            }

            if (filteredTests.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Testlar hali yaratilmagan",
                        subtitle = "Qo'lda yarating yoki PDF (.pdf), Excel (.xlsx/.xls/.csv), Word (.docx/.doc) faylidan yuklang."
                    )
                }
            } else {
                items(filteredTests, key = { it.id }) { test ->
                    val attemptsCount = data.attempts.count { it.testId == test.id }
                    val groupLabel = data.groups.firstOrNull { it.id == test.groupId }?.name ?: "Barcha guruhlar"
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(test.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                val closedCnt = test.closedQuestions().size
                                val openCnt = test.openQuestions().size
                                Text(
                                    text = "${test.subject} • $groupLabel • $closedCnt yopiq / $openCnt ochiq • ${test.durationMinutes} daq",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = "$attemptsCount topshiriq",
                                    containerColor = PrimaryContainerBlue,
                                    contentColor = PrimaryBlue
                                )
                                if (canManageTests) {
                                    IconButton(
                                        onClick = { deleteConfirmTest = test },
                                        modifier = Modifier.testTag("delete_test_button_${test.id}")
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Testni o'chirish",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                        val windowStatus = test.windowStatusAt(nowEpochSec)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (test.isTimeLimited()) {
                                val (bg, fg, label) = when (windowStatus) {
                                    TestWindowStatus.OPEN -> Triple(SuccessContainer, SuccessGreen, "Vaqtli • ${test.formatWindowRangeUz()} • Ochiq")
                                    TestWindowStatus.UPCOMING -> Triple(WarningContainer, WarningAmber, "Vaqtli • ${test.formatWindowRangeUz()} • Kutilmoqda")
                                    TestWindowStatus.EXPIRED -> Triple(ErrorContainer, ErrorRed, "Vaqtli • ${test.formatWindowRangeUz()} • Tugagan")
                                }
                                StatusPill(text = label, containerColor = bg, contentColor = fg)
                            } else {
                                StatusPill(
                                    text = "Doimiy ochiq • ${test.durationMinutes} daq",
                                    containerColor = PrimaryContainerBlue,
                                    contentColor = PrimaryBlue
                                )
                            }
                            if (test.anchorCalibrated) {
                                StatusPill(
                                    text = "Anchor kalibrlangan (umumiy Rasch shkalasi)",
                                    containerColor = SuccessContainer,
                                    contentColor = SuccessGreen
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ModernToolbarButton(
                                text = "Onlayn",
                                icon = Icons.Default.PlayArrow,
                                tone = ToolbarButtonTone.PRIMARY,
                                onClick = {
                                    if (test.isTimeLimited() && !test.isAvailableAt(nowEpochSec)) {
                                        onShowMessage("Eslatma: ${test.formatScheduleSummaryUz(nowEpochSec)} — o'quvchi kabineti faqat belgilangan oynada ochiladi.")
                                    }
                                    selectStudentTest = test
                                },
                                modifier = Modifier.testTag("start_online_${test.id}")
                            )
                            ModernToolbarButton(
                                text = if (printingTestId == test.id) "PDF..." else "Varaqa PDF",
                                icon = Icons.Default.PictureAsPdf,
                                tone = ToolbarButtonTone.OUTLINED,
                                enabled = printingTestId == null,
                                isLoading = printingTestId == test.id,
                                onClick = {
                                    printingTestId = test.id
                                    scope.launch {
                                        val res = onPrintOmrPdf(test)
                                        printingTestId = null
                                        res.onSuccess { pdf ->
                                            val shared = shareFileWithProvider(context, pdf, "application/pdf")
                                            if (!shared) {
                                                onShowMessage("OMR varaqasi yaratildi (${pdf.name}), ulashish ilovasi topilmadi.")
                                            }
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "PDF yaratishda xatolik.")
                                        }
                                    }
                                }
                            )
                            ModernToolbarButton(
                                text = if (printingTestId == "${test.id}_key") "Kalit..." else "Kalit PDF",
                                icon = Icons.Default.Key,
                                tone = ToolbarButtonTone.OUTLINED,
                                enabled = printingTestId == null,
                                isLoading = printingTestId == "${test.id}_key",
                                onClick = {
                                    printingTestId = "${test.id}_key"
                                    scope.launch {
                                        val res = onPrintOmrKeyPdf(test)
                                        printingTestId = null
                                        res.onSuccess { pdf ->
                                            val shared = shareFileWithProvider(context, pdf, "application/pdf")
                                            if (!shared) {
                                                onShowMessage("EvalBee kalit varaqasi yaratildi (${pdf.name}).")
                                            }
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "PDF yaratishda xatolik.")
                                        }
                                    }
                                }
                            )
                            ModernToolbarButton(
                                text = "OMR skaner",
                                icon = Icons.Default.CameraAlt,
                                tone = ToolbarButtonTone.TONAL,
                                onClick = { onOpenOmrScanner(test) }
                            )
                            if (attemptsCount > 0) {
                                ModernToolbarButton(
                                    text = "Natijalar ($attemptsCount)",
                                    icon = Icons.Default.Visibility,
                                    tone = ToolbarButtonTone.TONAL,
                                    onClick = { attemptsDialogTest = test }
                                )
                            }
                            if (canManageTests) {
                                ModernToolbarButton(
                                    text = "Sinf",
                                    icon = Icons.Default.Group,
                                    tone = ToolbarButtonTone.OUTLINED,
                                    onClick = { groupTargetTest = test }
                                )
                                ModernToolbarButton(
                                    text = "O'quvchilar",
                                    icon = Icons.Default.Group,
                                    tone = ToolbarButtonTone.OUTLINED,
                                    onClick = { studentTargetTest = test }
                                )
                            }
                            if (canManageTests) {
                                ModernToolbarButton(
                                    text = "PDF",
                                    icon = Icons.Default.Description,
                                    tone = ToolbarButtonTone.OUTLINED,
                                    onClick = {
                                        pdfTargetTest = test
                                        pdfPicker.launch("application/pdf")
                                    }
                                )
                            }
                            if (canManageTests) {
                                ModernToolbarButton(
                                    text = "Nusxa olish",
                                    icon = Icons.Default.ContentCopy,
                                    tone = ToolbarButtonTone.OUTLINED,
                                    onClick = { onDuplicateTest(test) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomBlankDialog) {
        CustomOmrBlankGeneratorDialog(
            centerName = data.center.name,
            initialSubject = data.groups.firstOrNull()?.subject ?: "Matematika",
            onDismiss = { showCustomBlankDialog = false },
            onGeneratePdf = onPrintCustomBlankPdf,
            onShowMessage = onShowMessage
        )
    }

    groupTargetTest?.let { targetTest ->
        AlertDialog(
            onDismissRequest = { groupTargetTest = null },
            title = { Text("Testni sinfga biriktirish") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "\"${targetTest.title}\" testi qaysi sinf o'quvchilariga ko'rinsin?",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    val options = listOf("" to "Barcha guruhlar") +
                        data.groups.map { it.id to it.name }
                    options.forEach { (id, label) ->
                        val current = targetTest.groupId.ifBlank { "" }
                        TextButton(
                            onClick = {
                                groupTargetTest = null
                                if (id != current) onAssignTestGroup(targetTest, id)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (id == current) "✓ $label" else label,
                                fontWeight = if (id == current) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { groupTargetTest = null }) { Text("Yopish") }
            }
        )
    }

    studentTargetTest?.let { targetTest ->
        var picked by remember(targetTest.id) { mutableStateOf(targetTest.assignedStudentIds.toSet()) }
        AlertDialog(
            onDismissRequest = { studentTargetTest = null },
            title = { Text("O'quvchilarga tayinlash") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(
                        "\"${targetTest.title}\" testi faqat tanlangan o'quvchilar kabinetida ko'rinadi. Hech kim tanlanmasa, sinf (guruh) qoidasi amal qiladi.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    data.students.forEach { st ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Checkbox(
                                checked = st.id in picked,
                                onCheckedChange = { on -> picked = if (on) picked + st.id else picked - st.id }
                            )
                            Text("${st.fullName} (${st.groupName})", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val chosen = picked.toList()
                    studentTargetTest = null
                    onAssignTestStudents(targetTest, chosen)
                }) { Text("Saqlash") }
            },
            dismissButton = {
                TextButton(onClick = { studentTargetTest = null }) { Text("Bekor qilish") }
            }
        )
    }

    if (showCreateDialog) {
        CreateTestDialog(
            data = data,
            onDismiss = { showCreateDialog = false },
            onImportFromFile = onImportFromFile,
            onShowMessage = onShowMessage,
            onSave = { title, subj, groupId, dur, questions, mode, startEpoch, endEpoch, pdf ->
                onCreateTest(title, subj, groupId, dur, questions, mode, startEpoch, endEpoch, pdf)
                showCreateDialog = false
            }
        )
    }

    deleteConfirmTest?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteConfirmTest = null },
            title = { Text("Testni o'chirish") },
            text = { Text("\"${t.title}\" testini o'chirishni tasdiqlaysizmi?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteTest(t.id)
                        deleteConfirmTest = null
                    },
                    modifier = Modifier.testTag("confirm_delete_test_button")
                ) {
                    Text("O'chirish", color = ErrorRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTest = null }) { Text("Bekor qilish") }
            }
        )
    }

    attemptsDialogTest?.let { targetTest ->
        val testAttempts = data.attempts.filter { it.testId == targetTest.id }
            .sortedByDescending { it.submittedAtEpoch }
        val qStats = remember(targetTest.id, data.attempts) {
            MainViewModel.computeQuestionAccuracyStats(targetTest, data.attempts)
        }
        AlertDialog(
            onDismissRequest = { attemptsDialogTest = null },
            title = { Text("${targetTest.title} — Natijalar") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (qStats.isNotEmpty() && testAttempts.isNotEmpty()) {
                        Text(
                            text = "Savollar bo'yicha aniqlik xaritasi",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        qStats.forEach { stat ->
                            val isHard = stat.accuracyPercent < 50.0
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${stat.questionIndex}-savol (To'g'ri: ${stat.correctOption})",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "${String.format(Locale.US, "%.0f%%", stat.accuracyPercent)} (${stat.correctCount}/${stat.attemptCount})",
                                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle),
                                            color = if (isHard) ErrorRed else adaptiveSuccessColor()
                                        )
                                    }
                                    if (isHard) {
                                        StatusPill(
                                            text = "Qiyin",
                                            containerColor = ErrorContainer,
                                            contentColor = ErrorRed
                                        )
                                    }
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    }
                    if (testAttempts.isEmpty()) {
                        Text("Topshiriqlar hali yo'q.")
                    } else {
                        Text(
                            text = "Topshirgan o'quvchilar (${testAttempts.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        testAttempts.forEach { att ->
                            val stName = data.students.firstOrNull { it.id == att.studentId }?.fullName ?: "O'quvchi"
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        attemptsDialogTest = null
                                        reviewAttemptPair = targetTest to att
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(stName, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${att.modeEnum().labelUz} • ${att.correctCount}/${att.correctCount + att.wrongCount} • θ=${String.format(Locale.US, "%.2f", att.raschTheta)}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    StatusPill(
                                        text = String.format(Locale.US, "%.1f%%", att.percentage),
                                        containerColor = if (att.percentage >= 70.0) SuccessContainer else WarningContainer,
                                        contentColor = if (att.percentage >= 70.0) SuccessGreen else WarningAmber
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { attemptsDialogTest = null }) { Text("Yopish") }
            }
        )
    }

    reviewAttemptPair?.let { (test, attempt) ->
        PortalTestResultReviewDialog(
            test = test,
            attempt = attempt,
            onDismiss = { reviewAttemptPair = null }
        )
    }

    selectStudentTest?.let { chosenTest ->
        if (data.students.isEmpty()) {
            AlertDialog(
                onDismissRequest = { selectStudentTest = null },
                title = { Text("O'quvchi kerak") },
                text = { Text("Test topshirish uchun avval O'quvchilar bo'limidan o'quvchi qo'shing.") },
                confirmButton = { TextButton(onClick = { selectStudentTest = null }) { Text("Yopish") } }
            )
        } else {
            StudentPickerForTestDialog(
                test = chosenTest,
                students = data.students,
                onDismiss = { selectStudentTest = null },
                onStart = { student ->
                    selectStudentTest = null
                    onStartOnlineTest(chosenTest, student)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudentPickerForTestDialog(
    test: AssessmentTest,
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onStart: (StudentRecord) -> Unit
) {
    var selected by remember { mutableStateOf(students.first()) }
    var open by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Test topshiruvchi o'quvchi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${test.title} (${test.durationMinutes} daqiqa)", style = MaterialTheme.typography.bodyMedium)
                ExposedDropdownMenuBox(expanded = open, onExpandedChange = { open = !open }) {
                    OutlinedTextField(
                        value = selected.fullName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("O'quvchini tanlang") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = open) },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                        students.forEach { st ->
                            DropdownMenuItem(
                                text = { Text("${st.fullName} (${st.groupName})") },
                                onClick = { selected = st; open = false }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(selected) }) { Text("Boshlash") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qilish") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateTestDialog(
    data: SessionData,
    onDismiss: () -> Unit,
    onImportFromFile: (Uri, String, (ParsedTestImportResult) -> Unit) -> Unit,
    onShowMessage: (String) -> Unit,
    onSave: (String, String, String, Int, List<TestQuestion>, String, Long, Long, TestPdfRepository.PickedPdf?) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("") }
    var durationStr by remember { mutableStateOf("30") }
    var availabilityMode by remember { mutableStateOf(TestAvailabilityMode.DOIMIY) }
    // Savollar varag'i (PDF): test saqlangach testga yuklanadi, o'quvchi testda ko'radi
    var pickedPdf by remember { mutableStateOf<TestPdfRepository.PickedPdf?>(null) }
    var pdfReadError by remember { mutableStateOf("") }
    val pdfPickScope = rememberCoroutineScope()
    val createPdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pdfPickScope.launch {
                val picked = withContext(Dispatchers.IO) { TestPdfRepository.readPicked(context, uri) }
                if (picked != null) {
                    pickedPdf = picked
                    pdfReadError = ""
                } else {
                    pdfReadError = "PDF o'qib bo'lmadi yoki hajmi 10 MB dan katta."
                }
            }
        }
    }
    val todayDateStr = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    val tomorrowDateStr = remember {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, 1)
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }
    var windowDateStr by remember { mutableStateOf(todayDateStr) }
    var windowStartTimeStr by remember { mutableStateOf("19:00") }
    var windowEndTimeStr by remember { mutableStateOf("20:00") }
    var selectedGroupId by remember { mutableStateOf(data.groups.firstOrNull()?.id.orEmpty()) }
    var groupMenuOpen by remember { mutableStateOf(false) }
    var questions by remember { mutableStateOf(listOf<TestQuestion>()) }

    // Builder mode: 0 = Detailed Q (Yopiq & Ochiq), 1 = EvalBee Fast OMR Key Builder
    var builderTab by remember { mutableIntStateOf(0) }

    // Detailed builder state
    var qType by remember { mutableStateOf(QuestionType.YOPIQ) }
    var includeOptionE by remember { mutableStateOf(false) }
    var qText by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var optE by remember { mutableStateOf("") }
    var correct by remember { mutableStateOf("A") }
    var openExpectedAnswer by remember { mutableStateOf("") }
    var anchorId by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    // EvalBee Fast Key state
    var fastClosedCount by remember { mutableIntStateOf(20) }
    var fastOptionCount by remember { mutableIntStateOf(4) }
    var fastOpenCount by remember { mutableIntStateOf(0) }
    var fastClosedInput by remember { mutableStateOf("20") }
    val fastClosedKeys = remember { mutableStateMapOf<Int, String>() }
    val fastOpenKeys = remember { mutableStateMapOf<Int, String>() }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: uri.toString()
            onImportFromFile(uri, mime) { imported ->
                questions = questions + imported.questions.mapIndexed { idx, q ->
                    q.copy(index = (questions.size + idx + 1).toLong())
                }
                // Fayldagi sarlavha va vaqtni avtomatik qo'yamiz (faqat maydon bo'sh bo'lsa)
                if (title.isBlank()) imported.title?.let { title = it }
                imported.durationMinutes?.let { durationStr = it.coerceIn(1, 360).toString() }
                // Fayldagi to'g'ri javoblarni EvalBee kalit katakchalariga avtomatik qo'yamiz
                val importedClosed = imported.questions.filter { it.typeEnum() == QuestionType.YOPIQ }
                val importedOpen = imported.questions.filter { it.typeEnum() == QuestionType.OCHIQ }
                if (importedClosed.isNotEmpty()) {
                    fastClosedKeys.clear()
                    importedClosed.forEachIndexed { i, q ->
                        fastClosedKeys[i + 1] = q.correctOption.trim().uppercase(Locale.ROOT).ifBlank { "A" }
                    }
                    val cnt = importedClosed.size.coerceIn(1, 200)
                    fastClosedCount = cnt
                    fastClosedInput = cnt.toString()
                    fastOptionCount = if (importedClosed.any { it.optionE.isNotBlank() }) 5 else 4
                }
                if (importedOpen.isNotEmpty()) {
                    fastOpenKeys.clear()
                    importedOpen.take(15).forEachIndexed { i, q -> fastOpenKeys[i + 1] = q.correctOption.trim() }
                    fastOpenCount = importedOpen.size.coerceAtMost(15)
                }
                // Kalit bor bo'lsa, foydalanuvchi to'g'ri javoblarni EvalBee bo'limida ko'radi
                builderTab = if (importedClosed.isNotEmpty() || importedOpen.isNotEmpty()) 1 else 0
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yangi test yaratish (Yopiq + Ochiq)") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; validationError = null },
                    label = { Text("Test nomi *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Fan") },
                        singleLine = true,
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = durationStr,
                        onValueChange = { durationStr = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Ishlash vaqti (daq)") },
                        singleLine = true,
                        modifier = Modifier.weight(0.95f)
                    )
                }

                Text(
                    text = "Har bir ishlovchiga beriladigan vaqt:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(15, 30, 45, 60, 90).forEach { mins ->
                        FilterChip(
                            selected = durationStr.toIntOrNull() == mins,
                            onClick = { durationStr = mins.toString() },
                            label = { Text("$mins daq") }
                        )
                    }
                }

                Text(
                    text = "Test ochiq bo'lish rejimi:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ModernSegmentedControl(
                    options = TestAvailabilityMode.entries,
                    selectedOption = availabilityMode,
                    onOptionSelected = { availabilityMode = it; validationError = null },
                    labelProvider = { it.labelUz },
                    testTagPrefix = "test_mode"
                )

                if (availabilityMode == TestAvailabilityMode.CHEGARALANGAN) {
                    Surface(
                        color = PrimaryContainerBlue.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Vaqtli oyna (masalan 19:00 dan 20:00 gacha)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = PrimaryBlue
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = windowDateStr == todayDateStr,
                                    onClick = { windowDateStr = todayDateStr },
                                    label = { Text("Bugun") }
                                )
                                FilterChip(
                                    selected = windowDateStr == tomorrowDateStr,
                                    onClick = { windowDateStr = tomorrowDateStr },
                                    label = { Text("Ertaga") }
                                )
                                listOf("19:00" to "20:00", "20:00" to "21:00", "14:00" to "16:00").forEach { (st, en) ->
                                    FilterChip(
                                        selected = windowStartTimeStr == st && windowEndTimeStr == en,
                                        onClick = {
                                            windowStartTimeStr = st
                                            windowEndTimeStr = en
                                            validationError = null
                                        },
                                        label = { Text("$st–$en") }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = windowDateStr,
                                onValueChange = { windowDateStr = it.trim(); validationError = null },
                                label = { Text("Sana (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("test_window_date_input")
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = windowStartTimeStr,
                                    onValueChange = { windowStartTimeStr = it.trim(); validationError = null },
                                    label = { Text("Boshlanish (HH:mm)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("test_window_start_input")
                                )
                                OutlinedTextField(
                                    value = windowEndTimeStr,
                                    onValueChange = { windowEndTimeStr = it.trim(); validationError = null },
                                    label = { Text("Tugash (HH:mm)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("test_window_end_input")
                                )
                            }
                        }
                    }
                } else {
                    Text(
                        text = "Doimiy rejim: o'quvchi testni istalgan vaqt ochib, har biriga ${durationStr.toIntOrNull()?.coerceIn(1, 360) ?: 30} daq vaqt ajratiladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (data.groups.isNotEmpty()) {
                    val selectedGrpLabel = data.groups.firstOrNull { it.id == selectedGroupId }?.name ?: "Barcha guruhlar (Markaz bo'ylab)"
                    ExposedDropdownMenuBox(expanded = groupMenuOpen, onExpandedChange = { groupMenuOpen = !groupMenuOpen }) {
                        OutlinedTextField(
                            value = selectedGrpLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Guruhga biriktirish") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = groupMenuOpen) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = groupMenuOpen, onDismissRequest = { groupMenuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Barcha guruhlar (Markaz bo'ylab)") },
                                onClick = { selectedGroupId = ""; groupMenuOpen = false }
                            )
                            data.groups.forEach { grp ->
                                DropdownMenuItem(
                                    text = { Text("${grp.name} (${grp.subject})") },
                                    onClick = {
                                        selectedGroupId = grp.id
                                        if (subject.isBlank()) subject = grp.subject
                                        groupMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            0 to Pair("Savol tuzish", "test_tab_detailed"),
                            1 to Pair("EvalBee Kalit", "test_tab_evalbee_fast")
                        ).forEach { (tabIdx, pair) ->
                            val isSel = builderTab == tabIdx
                            Surface(
                                onClick = { builderTab = tabIdx },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSel) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (isSel) 2.dp else 0.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 42.dp)
                                    .testTag(pair.second)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = pair.first,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                if (builderTab == 0) {
                    ModernSecondaryButton(
                        text = "PDF, Excel, Word, HTML fayldan yuklash",
                        icon = Icons.Default.UploadFile,
                        tonal = true,
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        modifier = Modifier.fillMaxWidth().testTag("import_test_file_button")
                    )

                    ModernSecondaryButton(
                        text = pickedPdf?.let { "Savollar PDF: ${it.fileName} (almashtirish)" } ?: "Savollar PDF biriktirish",
                        icon = Icons.Default.Description,
                        tonal = pickedPdf == null,
                        onClick = { createPdfPicker.launch("application/pdf") },
                        modifier = Modifier.fillMaxWidth().testTag("create_test_pdf_button")
                    )
                    if (pickedPdf != null) {
                        TextButton(onClick = { pickedPdf = null }, modifier = Modifier.fillMaxWidth()) {
                            Text("PDF biriktirishni bekor qilish")
                        }
                    }
                    if (pdfReadError.isNotBlank()) {
                        Text(pdfReadError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    TextButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(DocumentImportExportEngine.sampleTestTemplateCsv()))
                            onShowMessage("CSV namuna shabloni buferga nusxalandi.")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Namuna CSV shablonini nusxalash")
                    }

                    if (questions.isNotEmpty()) {
                        Text(
                            "Qo'shilgan savollar (${questions.size} ta — yopiq: ${questions.count { it.typeEnum() == QuestionType.YOPIQ }}, ochiq: ${questions.count { it.typeEnum() == QuestionType.OCHIQ }}):",
                            style = MaterialTheme.typography.labelLarge,
                            color = PrimaryBlue
                        )
                        questions.forEachIndexed { idx, q ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. [${q.typeEnum().shortBadgeUz}] ${q.text.take(28)} → ${q.correctOption}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        questions = questions.filterIndexed { i, _ -> i != idx }
                                            .mapIndexed { i, item -> item.copy(index = (i + 1).toLong()) }
                                    }
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "O'chirish", modifier = Modifier.size(16.dp), tint = ErrorRed)
                                }
                            }
                        }
                    }

                    HorizontalDivider()
                    Text(
                        "Savol qo'shish (Jami: ${questions.size} ta)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    ModernSegmentedControl(
                        options = QuestionType.entries,
                        selectedOption = qType,
                        onOptionSelected = { qType = it; validationError = null },
                        labelProvider = { it.labelUz },
                        testTagPrefix = "create_q_type"
                    )

                    OutlinedTextField(
                        value = qText,
                        onValueChange = { qText = it },
                        label = { Text("Savol matni *") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (qType == QuestionType.YOPIQ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("A") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("B") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("C") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("D") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("5-variant (E) qo'shish", style = MaterialTheme.typography.bodySmall)
                            Switch(
                                checked = includeOptionE,
                                onCheckedChange = {
                                    includeOptionE = it
                                    if (!it && correct == "E") correct = "A"
                                }
                            )
                        }
                        if (includeOptionE) {
                            OutlinedTextField(
                                value = optE,
                                onValueChange = { optE = it },
                                label = { Text("E variant") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        val optKeys = if (includeOptionE) listOf("A", "B", "C", "D", "E") else listOf("A", "B", "C", "D")
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            optKeys.forEach { opt ->
                                FilterChip(
                                    selected = correct == opt,
                                    onClick = { correct = opt },
                                    label = { Text(opt) }
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = openExpectedAnswer,
                            onValueChange = { openExpectedAnswer = it },
                            label = { Text("To'g'ri yozma javob * (bir nechta bo'lsa ; bilan)") },
                            placeholder = { Text("Masalan: 42; 42.0") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("create_open_expected_input")
                        )
                    }

                    OutlinedTextField(
                        value = anchorId,
                        onValueChange = { anchorId = it },
                        label = { Text("Anchor ID (ixtiyoriy, Rasch kalibrlash)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ModernPrimaryButton(
                        text = "Savolni ro'yxatga qo'shish",
                        icon = Icons.Default.Add,
                        height = 48.dp,
                        onClick = {
                            if (qText.isBlank()) {
                                validationError = "Avval savol matnini kiriting."
                            } else if (qType == QuestionType.OCHIQ && openExpectedAnswer.isBlank()) {
                                validationError = "Ochiq savol uchun to'g'ri yozma javobni kiriting."
                            } else {
                                val nextIdx = (questions.size + 1).toLong()
                                val createdQ = if (qType == QuestionType.OCHIQ) {
                                    TestQuestion(
                                        index = nextIdx,
                                        text = qText.trim(),
                                        correctOption = openExpectedAnswer.trim(),
                                        anchorId = anchorId.trim(),
                                        type = QuestionType.OCHIQ.name
                                    )
                                } else {
                                    TestQuestion(
                                        index = nextIdx,
                                        text = qText.trim(),
                                        optionA = optA.ifBlank { "A" },
                                        optionB = optB.ifBlank { "B" },
                                        optionC = optC.ifBlank { "C" },
                                        optionD = optD.ifBlank { "D" },
                                        optionE = if (includeOptionE) optE.ifBlank { "E" } else "",
                                        correctOption = correct,
                                        anchorId = anchorId.trim(),
                                        type = QuestionType.YOPIQ.name
                                    )
                                }
                                questions = questions + createdQ
                                qText = ""; optA = ""; optB = ""; optC = ""; optD = ""; optE = ""
                                openExpectedAnswer = ""; anchorId = ""; validationError = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("add_question_to_test_button")
                    )
                } else {
                    // EvalBee Fast Key Builder
                    Text(
                        text = "Matnsiz tezkor OMR kaliti: Yopiq (${fastClosedCount} ta) + Ochiq (${fastOpenCount} ta)",
                        style = MaterialTheme.typography.labelLarge,
                        color = PrimaryBlue
                    )
                    OutlinedTextField(
                        value = fastClosedInput,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(3)
                            fastClosedInput = digits
                            digits.toIntOrNull()?.let { n ->
                                if (n in 1..200) fastClosedCount = n
                            }
                        },
                        label = { Text("Yopiq savollar soni (qo'lda, 1–200)") },
                        singleLine = true,
                        isError = fastClosedInput.toIntOrNull()?.let { it !in 1..200 } ?: true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(10, 15, 20, 30, 40, 50).forEach { cnt ->
                            FilterChip(
                                selected = fastClosedCount == cnt,
                                onClick = {
                                    fastClosedCount = cnt
                                    fastClosedInput = cnt.toString()
                                },
                                label = { Text("$cnt yopiq") }
                            )
                        }
                        listOf(4, 5).forEach { oCnt ->
                            FilterChip(
                                selected = fastOptionCount == oCnt,
                                onClick = { fastOptionCount = oCnt },
                                label = { Text(if (oCnt == 4) "A–D" else "A–E") }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Ochiq savollar: $fastOpenCount ta", style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { if (fastOpenCount > 0) fastOpenCount-- }) {
                                Icon(Icons.Default.Remove, contentDescription = "Kamaytirish")
                            }
                            Text("$fastOpenCount", fontWeight = FontWeight.Bold)
                            IconButton(onClick = { if (fastOpenCount < 15) fastOpenCount++ }) {
                                Icon(Icons.Default.Add, contentDescription = "Qo'shish")
                            }
                        }
                    }
                    EvalBeeBubbleKeyEditor(
                        questionCount = fastClosedCount,
                        optionCount = fastOptionCount,
                        selectedKeys = fastClosedKeys,
                        onKeyChanged = { qIdx, opt -> fastClosedKeys[qIdx] = opt },
                        onBulkApply = { parsed ->
                            parsed.forEachIndexed { idx, opt -> fastClosedKeys[idx + 1] = opt }
                        }
                    )
                    (1..fastOpenCount).forEach { openIdx ->
                        val qNum = fastClosedCount + openIdx
                        OutlinedTextField(
                            value = fastOpenKeys[openIdx].orEmpty(),
                            onValueChange = { fastOpenKeys[openIdx] = it },
                            label = { Text("$qNum-savol (Ochiq) javobi") },
                            placeholder = { Text("Masalan: 42 yoki TO'G'RI") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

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
            Button(
                onClick = {
                    // EvalBee kalit faqat siz unga kalit kiritgan bo'lsangiz yoki savollar bo'sh bo'lsa ishlaydi,
                    // aks holda import qilingan savollar buzilmasdan saqlanadi
                    val keyBuilderActive = builderTab == 1 &&
                        (fastClosedKeys.isNotEmpty() || fastOpenKeys.isNotEmpty() || questions.isEmpty())
                    val finalQuestions = if (keyBuilderActive) {
                        // Import qilingan savollar matni va variantlari saqlanadi; faqat javob kaliti grid dan olinadi
                        val existingClosed = questions.filter { it.typeEnum() == QuestionType.YOPIQ }
                        val existingOpen = questions.filter { it.typeEnum() == QuestionType.OCHIQ }
                        val closedQs = (1..fastClosedCount).map { qIdx ->
                            val ex = existingClosed.getOrNull(qIdx - 1)
                            TestQuestion(
                                index = qIdx.toLong(),
                                text = ex?.text?.takeIf { it.isNotBlank() } ?: "$qIdx-savol (OMR)",
                                optionA = ex?.optionA?.takeIf { it.isNotBlank() } ?: "A",
                                optionB = ex?.optionB?.takeIf { it.isNotBlank() } ?: "B",
                                optionC = ex?.optionC?.takeIf { it.isNotBlank() } ?: "C",
                                optionD = ex?.optionD?.takeIf { it.isNotBlank() } ?: "D",
                                optionE = if (fastOptionCount == 5) (ex?.optionE?.takeIf { it.isNotBlank() } ?: "E") else "",
                                correctOption = fastClosedKeys[qIdx] ?: "A",
                                type = QuestionType.YOPIQ.name
                            )
                        }
                        val openQs = (1..fastOpenCount).map { oIdx ->
                            val qNum = fastClosedCount + oIdx
                            val ex = existingOpen.getOrNull(oIdx - 1)
                            TestQuestion(
                                index = qNum.toLong(),
                                text = ex?.text?.takeIf { it.isNotBlank() } ?: "$qNum-savol (Ochiq yozma)",
                                correctOption = fastOpenKeys[oIdx]?.trim().orEmpty().ifBlank { "TO'G'RI" },
                                type = QuestionType.OCHIQ.name
                            )
                        }
                        closedQs + openQs
                    } else if (qText.isNotBlank()) {
                        val nextIdx = (questions.size + 1).toLong()
                        val pendingQ = if (qType == QuestionType.OCHIQ) {
                            TestQuestion(
                                index = nextIdx,
                                text = qText.trim(),
                                correctOption = openExpectedAnswer.trim().ifBlank { "TO'G'RI" },
                                anchorId = anchorId.trim(),
                                type = QuestionType.OCHIQ.name
                            )
                        } else {
                            TestQuestion(
                                index = nextIdx,
                                text = qText.trim(),
                                optionA = optA.ifBlank { "A" },
                                optionB = optB.ifBlank { "B" },
                                optionC = optC.ifBlank { "C" },
                                optionD = optD.ifBlank { "D" },
                                optionE = if (includeOptionE) optE.ifBlank { "E" } else "",
                                correctOption = correct,
                                anchorId = anchorId.trim(),
                                type = QuestionType.YOPIQ.name
                            )
                        }
                        questions + pendingQ
                    } else {
                        questions
                    }
                    when {
                        title.isBlank() -> validationError = "Test nomini kiriting."
                        finalQuestions.isEmpty() -> validationError = "Kamida 1 ta savol qo'shing yoki fayldan import qiling."
                        else -> {
                            val safeDuration = (durationStr.toIntOrNull() ?: 30).coerceIn(1, 360)
                            if (availabilityMode == TestAvailabilityMode.CHEGARALANGAN) {
                                val startEpoch = parseWindowDateTimeEpoch(windowDateStr, windowStartTimeStr)
                                val endEpoch = parseWindowDateTimeEpoch(windowDateStr, windowEndTimeStr)
                                if (startEpoch == null || endEpoch == null || endEpoch <= startEpoch) {
                                    validationError = "Sana (YYYY-MM-DD) va vaqtni (masalan 19:00 dan 20:00 gacha) to'g'ri kiriting."
                                } else {
                                    onSave(
                                        title,
                                        subject,
                                        selectedGroupId,
                                        safeDuration,
                                        finalQuestions,
                                        TestAvailabilityMode.CHEGARALANGAN.name,
                                        startEpoch,
                                        endEpoch,
                                        pickedPdf
                                    )
                                }
                            } else {
                                onSave(
                                    title,
                                    subject,
                                    selectedGroupId,
                                    safeDuration,
                                    finalQuestions,
                                    TestAvailabilityMode.DOIMIY.name,
                                    0L,
                                    0L,
                                    pickedPdf
                                )
                            }
                        }
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Testni saqlash", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Bekor qilish")
            }
        }
    )
}

private fun parseWindowDateTimeEpoch(dateStr: String, timeStr: String): Long? {
    val d = dateStr.trim()
    val t = timeStr.trim()
    if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(d)) return null
    if (!Regex("^\\d{1,2}:\\d{2}$").matches(t)) return null
    val normalizedTime = if (t.length == 4) "0$t" else t
    return try {
        val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).apply {
            isLenient = false
        }
        val parsed = fmt.parse("$d $normalizedTime") ?: return null
        parsed.time / 1000L
    } catch (_: Exception) {
        null
    }
}

@Composable
fun OnlineTestRunnerScreen(
    test: AssessmentTest,
    student: StudentRecord,
    onSubmit: (attemptKey: String, answers: List<String>) -> Unit,
    onFetchQuestionPdf: suspend (String) -> Result<TestPdfRepository.StoredPdf> = { Result.failure(IllegalStateException("Mavjud emas")) }
) {
    val questions = remember(test) { test.questions.sortedBy { it.index } }
    val attemptKey = remember(test.id, student.id) { MainViewModel.newAttemptKey() }
    val selectedAnswers = remember(test.id, student.id) { mutableStateMapOf<Int, String>() }
    var remainingSeconds by remember(test.id) { mutableIntStateOf(test.effectiveDurationSeconds()) }
    var submitted by remember { mutableStateOf(false) }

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

    // Test ishlayotganda savollar PDF'ini ko'rish (o'qituvchi testni o'zi ko'radi)
    val pdfScope = rememberCoroutineScope()
    var pdfLoading by remember { mutableStateOf(false) }
    var pdfOpen by remember { mutableStateOf<TestPdfRepository.StoredPdf?>(null) }
    var pdfNotice by remember { mutableStateOf<String?>(null) }
    pdfOpen?.let { doc ->
        TestPdfDialog(dataBase64 = doc.dataBase64, title = test.title, onDismiss = { pdfOpen = null })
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
                        onFetchQuestionPdf(test.id)
                            .onSuccess { pdfOpen = it }
                            .onFailure { pdfNotice = it.localizedMessage ?: "Bu testda savollar PDF'i yo'q." }
                        pdfLoading = false
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).testTag("online_test_view_pdf")
        ) {
            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(if (pdfLoading) "Yuklanmoqda..." else "Savollarni ko'rish")
        }
        Surface(
            color = PrimaryContainerBlue,
            contentColor = OnPrimaryContainerBlue,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(test.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("O'quvchi: ${student.fullName} • Avto-saqlash faol", style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Timer, contentDescription = null, tint = PrimaryBlue)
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
        }
        LinearProgressIndicator(
            progress = {
                if (questions.isEmpty()) 0f else selectedAnswers.count { !it.value.isBlank() }.toFloat() / questions.size.toFloat()
            },
            modifier = Modifier.fillMaxWidth()
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            itemsIndexed(questions) { idx, q ->
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${q.index}. ${q.text.ifBlank { "${q.index}-savol" }}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(6.dp))
                        StatusPill(
                            text = q.typeEnum().shortBadgeUz,
                            containerColor = if (q.typeEnum() == QuestionType.OCHIQ) WarningContainer else PrimaryContainerBlue,
                            contentColor = if (q.typeEnum() == QuestionType.OCHIQ) WarningAmber else PrimaryBlue
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    if (q.typeEnum() == QuestionType.OCHIQ) {
                        OutlinedTextField(
                            value = selectedAnswers[idx].orEmpty(),
                            onValueChange = { selectedAnswers[idx] = it },
                            label = { Text("Yozma javobingizni kiriting") },
                            placeholder = { Text("Masalan: 42") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("online_open_answer_$idx")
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
                                    .selectable(
                                        selected = isSelected,
                                        onClick = { selectedAnswers[idx] = key },
                                        role = Role.RadioButton
                                    )
                                    .padding(horizontal = 4.dp, vertical = 6.dp)
                            ) {
                                RadioButton(
                                    selected = isSelected,
                                    onClick = null
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("$key) $label", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        Surface(shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
            ModernPrimaryButton(
                text = "Testni yakunlash va tekshirish",
                icon = Icons.Default.CheckCircle,
                onClick = {
                    if (!submitted) {
                        submitted = true
                        val ans = questions.indices.map { idx -> selectedAnswers[idx].orEmpty() }
                        onSubmit(attemptKey, ans)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .testTag("submit_online_test_button")
            )
        }
    }
}
