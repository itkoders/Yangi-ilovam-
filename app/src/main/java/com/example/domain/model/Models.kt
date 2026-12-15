package com.example.domain.model

import androidx.annotation.Keep
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class UserRole(val labelUz: String) {
    ADMIN("Administrator"),
    TEACHER("O'qituvchi")
}

enum class AttendanceStatus(val labelUz: String, val shortUz: String) {
    KELDI("Keldi", "Keldi"),
    KELMADI("Kelmadi", "Kelmadi"),
    KECHIKDI("Kechikdi", "Kechikdi"),
    SABABLI("Sababli kelmadi", "Sababli")
}

enum class HomeworkStatus(val labelUz: String) {
    BAJARILDI("Bajarildi"),
    QISMAN("Qisman bajarildi"),
    BAJARILMADI("Bajarilmadi")
}

enum class TestMode(val labelUz: String) {
    ONLAYN("Onlayn test"),
    QOGOZ_OMR("Qog'oz test (OMR)")
}

enum class PaymentType(val labelUz: String) {
    TOLIQ("To'liq to'lov"),
    QISMAN("Qisman to'lov"),
    OLDINDAN("Oldindan to'lov")
}

enum class NotificationType(val labelUz: String) {
    DAVOMAT("Davomat"),
    VAZIFA("Uy vazifasi"),
    TEST("Test natijasi"),
    TOLOV_MUDDAT("To'lov muddati"),
    QARZDORLIK("Qarzdorlik")
}

enum class ReportKind(val titleUz: String, val subtitleUz: String) {
    JURNAL("Elektron jurnal (Excel)", "Har bir sana uchun davomat (K, Kch, Y, S), uy vazifasi va baho"),
    OQUVCHILAR("O'quvchilar hisoboti", "Barcha o'quvchilar va guruh ma'lumotlari"),
    DAVOMAT("Davomat hisoboti", "Har bir o'quvchi uchun keldi, kechikdi va kelmagan darslar soni hamda foizi"),
    VAZIFALAR("Uy vazifalari hisoboti", "Har bir o'quvchining uy vazifalari bajarilishi va ballari"),
    TESTLAR("Test natijalari", "Onlayn va OMR testlar bo'yicha natijalar"),
    RASCH("Rasch tahlili", "Theta, qiyinlik darajasi, Infit/Outfit MNSQ"),
    REYTING("O'quvchilar reytingi", "Umumiy rivojlanish reytingi va akademik ballar"),
    OYLIK_TOLOVLAR("Oylik to'lovlar", "Har oy qancha to'lov tushgani va har bir to'lov sanasi"),
    QARZDORLAR("Qarzdorlar hisoboti", "Qarzdor o'quvchilar va qolgan summalar"),
    UMUMIY_MOLIYA("Umumiy moliyaviy hisobot", "Jami reja, chegirma, tushum va qarzdorlik")
}

enum class QuestionType(val labelUz: String, val shortBadgeUz: String) {
    YOPIQ("Yopiq (variantli)", "Yopiq"),
    OCHIQ("Ochiq (yozma javob)", "Ochiq")
}

enum class TestAvailabilityMode(val labelUz: String, val badgeUz: String) {
    DOIMIY("Doimiy (har doim ochiq)", "Doimiy"),
    CHEGARALANGAN("Chegaralangan (vaqtli oyna)", "Vaqtli")
}

enum class TestWindowStatus {
    OPEN,
    UPCOMING,
    EXPIRED
}

@Keep
data class UserProfile(
    val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.TEACHER.name,
    val centerId: String = "",
    val subject: String = "",
    val active: Boolean = true,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
) {
    fun roleEnum(): UserRole = UserRole.entries.firstOrNull { it.name == role } ?: UserRole.TEACHER
}

@Keep
data class TutoringCenter(
    val id: String = "",
    val ownerUid: String = "",
    val name: String = "Ta'lim Nazorati Markazi",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val adminCodeHash: String = "",
    val lastAdminKey: String = "",
    val testWeight: Long = 50L,
    val attendanceWeight: Long = 25L,
    val homeworkWeight: Long = 25L,
    val parentPortalEnabled: Boolean = true,
    val lastInviteKey: String = "",
    val latestAppVersionCode: Long = 0L,
    val latestAppVersionName: String = "",
    val updateDownloadUrl: String = "",
    val updateNotes: String = "",
    val githubUpdateRepo: String = "",
    val status: String = "ACTIVE",
    val plan: String = "PRO",
    val planId: String = "",
    val maxStudents: Long = 500L,
    val renderPortalUrl: String = "",
    val paymentDueDay: Long = 10L,
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
)

@Keep
data class AdminPortal(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val centerId: String = "",
    val centerName: String = "",
    val active: Boolean = true,
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
)

@Keep
data class TeacherRecord(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val subject: String = "",
    val active: Boolean = true,
    val portalLogin: String = "",
    val portalCode: String = "",
    val inviteKey: String = "",
    val lastInviteKey: String = "",
    val assignedGroupIds: List<String> = emptyList(),
    val canManageStudents: Boolean = true,
    val canManageTests: Boolean = true,
    val canManagePayments: Boolean = false,
    val salaryPercent: Double = 40.0,
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
) {
    fun isClaimedByTeacher(): Boolean =
        teacherUid.isNotBlank() && !teacherUid.startsWith("pending_") && !teacherUid.startsWith("teacher_")
}

@Keep
data class TeacherInvite(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val centerId: String = "",
    val centerName: String = "",
    val teacherRecordId: String = "",
    val fullName: String = "",
    val phone: String = "",
    val subject: String = "",
    val portalLogin: String = "",
    val active: Boolean = true,
    val claimedUid: String = "",
    val claimedEmail: String = "",
    val canManageStudents: Boolean = true,
    val canManageTests: Boolean = true,
    val canManagePayments: Boolean = false,
    val salaryPercent: Double = 40.0,
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
)

@Keep
data class StudyGroup(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val subject: String = "",
    val teacherName: String = "",
    val scheduleDays: String = "",
    val lessonTime: String = "",
    val assignedTeacherId: String = "",
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
)

@Keep
data class StudentRecord(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val fullName: String = "",
    val phone: String = "",
    val parentPhone: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val subject: String = "",
    val enrolledDate: String = "",
    val monthlyFee: Double = 0.0,
    val discountPercent: Double = 0.0,
    val portalLogin: String = "",
    val portalCode: String = "",
    val portalKey: String = "",
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L,
    /** O'quvchi rasmi (base64, kichik JPEG). Reytingda ko'rsatiladi. */
    val avatar: String = ""
) {
    fun netMonthlyFee(): Double = (monthlyFee * (1.0 - (discountPercent.coerceIn(0.0, 100.0) / 100.0)))
}

@Keep
data class AttendanceRecord(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val studentId: String = "",
    val groupId: String = "",
    val date: String = "",
    val monthKey: String = "",
    val status: String = AttendanceStatus.KELDI.name,
    val note: String = "",
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
) {
    fun statusEnum(): AttendanceStatus =
        AttendanceStatus.entries.firstOrNull { it.name == status } ?: AttendanceStatus.KELDI
}

@Keep
data class HomeworkRecord(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val studentId: String = "",
    val groupId: String = "",
    val assignedDate: String = "",
    val title: String = "",
    val content: String = "",
    val completionStatus: String = HomeworkStatus.BAJARILDI.name,
    val readinessScore: Long = 100L,
    val teacherComment: String = "",
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
) {
    fun statusEnum(): HomeworkStatus =
        HomeworkStatus.entries.firstOrNull { it.name == completionStatus } ?: HomeworkStatus.BAJARILDI
}

@Keep
data class TestQuestion(
    val index: Long = 1L,
    val text: String = "",
    val optionA: String = "",
    val optionB: String = "",
    val optionC: String = "",
    val optionD: String = "",
    val correctOption: String = "A",
    val anchorId: String = "",
    val optionE: String = "",
    val type: String = QuestionType.YOPIQ.name,
    val points: Double = 1.0
) {
    fun typeEnum(): QuestionType =
        QuestionType.entries.firstOrNull { it.name.equals(type, ignoreCase = true) } ?: QuestionType.YOPIQ

    fun availableOptions(): List<Pair<String, String>> {
        if (typeEnum() == QuestionType.OCHIQ) return emptyList()
        val base = mutableListOf(
            "A" to optionA,
            "B" to optionB,
            "C" to optionC,
            "D" to optionD
        )
        if (optionE.isNotBlank() || correctOption.trim().equals("E", ignoreCase = true)) {
            base += "E" to optionE.ifBlank { "E" }
        }
        return base
    }

    fun isAnswerCorrect(given: String): Boolean {
        val rawGiven = given.trim()
        if (rawGiven.isEmpty()) return false
        return if (typeEnum() == QuestionType.YOPIQ) {
            rawGiven.uppercase() == correctOption.trim().uppercase()
        } else {
            val accepted = correctOption.split(';', '|')
                .map { normalizeOpenAnswer(it) }
                .filter { it.isNotEmpty() }
            if (accepted.isEmpty()) return false
            val normGiven = normalizeOpenAnswer(rawGiven)
            if (accepted.any { it == normGiven }) return true
            val givenNum = normGiven.toDoubleOrNull()
            if (givenNum != null) {
                accepted.any { acc ->
                    val accNum = acc.toDoubleOrNull()
                    accNum != null && kotlin.math.abs(givenNum - accNum) <= 1e-6
                }
            } else {
                false
            }
        }
    }

    companion object {
        fun normalizeOpenAnswer(raw: String): String =
            raw.trim()
                .replace(',', '.')
                .replace(Regex("\\s+"), " ")
                .lowercase()
    }
}

@Keep
data class AssessmentTest(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val subject: String = "",
    val groupId: String = "",
    val durationMinutes: Long = 30L,
    val questionCount: Long = 0L,
    val questions: List<TestQuestion> = emptyList(),
    val anchorCalibrated: Boolean = false,
    val availabilityMode: String = TestAvailabilityMode.DOIMIY.name,
    val windowStartEpoch: Long = 0L,
    val windowEndEpoch: Long = 0L,
    val assignedStudentIds: List<String> = emptyList(),
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
) {
    fun closedQuestions(): List<TestQuestion> =
        questions.sortedBy { it.index }.filter { it.typeEnum() == QuestionType.YOPIQ }

    fun openQuestions(): List<TestQuestion> =
        questions.sortedBy { it.index }.filter { it.typeEnum() == QuestionType.OCHIQ }

    fun maxOptionCount(): Int {
        val closed = closedQuestions()
        val hasE = closed.any { it.optionE.isNotBlank() || it.correctOption.trim().equals("E", ignoreCase = true) }
        return if (hasE) 5 else 4
    }

    fun availabilityEnum(): TestAvailabilityMode =
        TestAvailabilityMode.entries.firstOrNull { it.name.equals(availabilityMode, ignoreCase = true) }
            ?: TestAvailabilityMode.DOIMIY

    fun isTimeLimited(): Boolean =
        availabilityEnum() == TestAvailabilityMode.CHEGARALANGAN && windowEndEpoch > 0L

    fun windowStatusAt(nowEpochSec: Long = System.currentTimeMillis() / 1000L): TestWindowStatus {
        if (!isTimeLimited()) return TestWindowStatus.OPEN
        return when {
            windowStartEpoch > 0L && nowEpochSec < windowStartEpoch -> TestWindowStatus.UPCOMING
            nowEpochSec >= windowEndEpoch -> TestWindowStatus.EXPIRED
            else -> TestWindowStatus.OPEN
        }
    }

    fun isAvailableAt(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Boolean =
        windowStatusAt(nowEpochSec) == TestWindowStatus.OPEN

    fun effectiveDurationSeconds(nowEpochSec: Long = System.currentTimeMillis() / 1000L): Int {
        val baseSec = (durationMinutes.coerceIn(1L, 360L) * 60L).toInt()
        if (!isTimeLimited()) return baseSec
        val remainingWindowSec = (windowEndEpoch - nowEpochSec)
            .coerceAtLeast(1L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        return minOf(baseSec, remainingWindowSec)
    }

    fun formatWindowRangeUz(): String {
        if (!isTimeLimited()) return "Doimiy ochiq"
        val dayFmt = SimpleDateFormat("dd.MM.yyyy", Locale.US)
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US)
        val fullShortFmt = SimpleDateFormat("dd.MM HH:mm", Locale.US)
        val startDate = Date(windowStartEpoch * 1000L)
        val endDate = Date(windowEndEpoch * 1000L)
        return if (dayFmt.format(startDate) == dayFmt.format(endDate)) {
            "${dayFmt.format(startDate)} • ${timeFmt.format(startDate)} – ${timeFmt.format(endDate)}"
        } else {
            "${fullShortFmt.format(startDate)} – ${fullShortFmt.format(endDate)}"
        }
    }

    fun formatScheduleSummaryUz(nowEpochSec: Long = System.currentTimeMillis() / 1000L): String {
        if (!isTimeLimited()) return "Doimiy • ${durationMinutes} daq"
        val statusSuffix = when (windowStatusAt(nowEpochSec)) {
            TestWindowStatus.OPEN -> "Hozir ochiq"
            TestWindowStatus.UPCOMING -> "Kutilmoqda"
            TestWindowStatus.EXPIRED -> "Tugagan"
        }
        return "${formatWindowRangeUz()} • $statusSuffix"
    }
}

@Keep
data class TestAttempt(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val attemptKey: String = "",
    val testId: String = "",
    val testTitle: String = "",
    val studentId: String = "",
    val groupId: String = "",
    val mode: String = TestMode.ONLAYN.name,
    val answers: List<String> = emptyList(),
    val correctCount: Long = 0L,
    val wrongCount: Long = 0L,
    val percentage: Double = 0.0,
    val wrongQuestions: List<Long> = emptyList(),
    val uncertainQuestions: List<Long> = emptyList(),
    val raschTheta: Double = 0.0,
    val raschSe: Double = 0.0,
    val submittedAtEpoch: Long = 0L,
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
) {
    fun modeEnum(): TestMode = TestMode.entries.firstOrNull { it.name == mode } ?: TestMode.ONLAYN
}

@Keep
data class PaymentRecord(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val studentId: String = "",
    val studentName: String = "",
    val monthKey: String = "",
    val monthlyFee: Double = 0.0,
    val discountAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val debtAmount: Double = 0.0,
    val paymentDate: String = "",
    val paymentType: String = PaymentType.TOLIQ.name,
    val note: String = "",
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
) {
    fun typeEnum(): PaymentType = PaymentType.entries.firstOrNull { it.name == paymentType } ?: PaymentType.TOLIQ
}

@Keep
data class NotificationRecord(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val studentId: String = "",
    val studentName: String = "",
    val type: String = NotificationType.TEST.name,
    val title: String = "",
    val message: String = "",
    val read: Boolean = false,
    val sentTelegram: Boolean = false,
    val createdAtEpoch: Long = 0L,
    val version: Long = 1L,
    val updatedAtEpoch: Long = 0L
) {
    fun typeEnum(): NotificationType =
        NotificationType.entries.firstOrNull { it.name == type } ?: NotificationType.TEST
}

@Keep
data class ParentPortalSnapshot(
    val id: String = "",
    val ownerUid: String = "",
    val teacherUid: String = "",
    val memberUids: List<String> = emptyList(),
    val centerId: String = "",
    val centerName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val groupName: String = "",
    val subject: String = "",
    val teacherName: String = "",
    val teacherVerified: Boolean = false,
    val todayDate: String = "",
    val todayTestPercent: Double = 0.0,
    val todayHomeworkScore: Double = 0.0,
    val todayAttendanceLabel: String = "",
    val todayRating: Double = 0.0,
    val enrolledDate: String = "",
    val portalLogin: String = "",
    val parentPortalEnabled: Boolean = true,
    val overallRatingScore: Double = 0.0,
    val averageTestPercent: Double = 0.0,
    val attendancePercent: Double = 0.0,
    val homeworkCompletionPercent: Double = 0.0,
    val averageReadinessScore: Double = 0.0,
    val raschTheta: Double = 0.0,
    val hasRaschTheta: Boolean = false,
    val raschLevelUz: String = "",
    val presentCount: Long = 0L,
    val absentCount: Long = 0L,
    val lateCount: Long = 0L,
    val excusedCount: Long = 0L,
    val currentMonthDue: Double = 0.0,
    val currentMonthPaid: Double = 0.0,
    val currentMonthDebt: Double = 0.0,
    val testScoresHistory: List<Double> = emptyList(),
    val recentTestsJson: String = "[]",
    val recentAttendanceJson: String = "[]",
    val recentHomeworkJson: String = "[]",
    val recentPaymentsJson: String = "[]",
    val recentAlertsJson: String = "[]",
    val groupRank: Long = 0L,
    val groupSize: Long = 0L,
    val groupTopJson: String = "[]",
    val centerRank: Long = 0L,
    val centerSize: Long = 0L,
    val centerTopJson: String = "[]",
    val version: Long = 1L,
    val createdAtEpoch: Long = 0L,
    val updatedAtEpoch: Long = 0L
)

// Derived Analytics Models
data class StudentAnalytics(
    val student: StudentRecord,
    val averageTestPercent: Double,
    val academicKnowledgeScore: Double,
    val attendancePercent: Double,
    val presentCount: Int,
    val absentCount: Int,
    val lateCount: Int,
    val excusedCount: Int,
    val homeworkCompletionPercent: Double,
    val averageReadinessScore: Double,
    val raschTheta: Double?,
    val raschSe: Double?,
    val raschLevelUz: String,
    val overallRatingScore: Double,
    val currentMonthPaid: Double,
    val currentMonthDue: Double,
    val currentMonthDebt: Double,
    val missedQuestionsSummary: List<Pair<String, Int>>
)

data class DashboardSummary(
    val totalStudents: Int = 0,
    val totalTests: Int = 0,
    val averageTestScore: Double = 0.0,
    val todayAttendancePercent: Double = 0.0,
    val completedHomeworkPercent: Double = 0.0,
    val averageOverallRating: Double = 0.0,
    val totalDebtAmount: Double = 0.0,
    val unreadNotifications: Int = 0
)

data class RaschPersonMetric(
    val studentId: String,
    val studentName: String,
    val rawScore: Int,
    val totalItems: Int,
    val theta: Double,
    val standardError: Double,
    val infitMnsq: Double,
    val outfitMnsq: Double,
    val abilityLevelUz: String,
    val extremeScore: Boolean
)

data class RaschItemMetric(
    val questionIndex: Int,
    val questionText: String,
    val anchorId: String,
    val correctRatio: Double,
    val difficulty: Double,
    val standardError: Double,
    val infitMnsq: Double,
    val outfitMnsq: Double,
    val fitStatusUz: String,
    val isAnchored: Boolean
)

data class RaschAnalysisResult(
    val testId: String,
    val testTitle: String,
    val isReliable: Boolean,
    val isCalibratedOnCommonScale: Boolean,
    val warnings: List<String>,
    val persons: List<RaschPersonMetric>,
    val items: List<RaschItemMetric>,
    val iterationsUsed: Int
)

data class OmrNormalizedBounds(
    val left: Float = 0f,
    val top: Float = 0f,
    val width: Float = 1f,
    val height: Float = 1f,
    val tlX: Float = left,
    val tlY: Float = top,
    val trX: Float = left + width,
    val trY: Float = top,
    val blX: Float = left,
    val blY: Float = top + height,
    val brX: Float = left + width,
    val brY: Float = top + height,
    val lockedCorners: Int = 4,
    val perspectiveDetected: Boolean = true
)

data class OmrQuestionDetection(
    val questionIndex: Int,
    val detectedOption: String?,
    val optionConfidences: Map<String, Float>,
    val uncertain: Boolean,
    val reasonUz: String,
    val rowNormalizedY: Float = 0f,
    val optionNormalizedXs: Map<String, Float> = emptyMap(),
    val optionNormalizedYs: Map<String, Float> = emptyMap(),
    val radiusNormalized: Float = 0.018f
)

data class OmrScanResult(
    val detections: List<OmrQuestionDetection>,
    val uncertainCount: Int,
    val previewSummaryUz: String,
    val optionCount: Int = 4,
    val sheetBounds: OmrNormalizedBounds = OmrNormalizedBounds(),
    val imageWidth: Int = 0,
    val imageHeight: Int = 0,
    val qualityWarningsUz: List<String> = emptyList()
)

data class CenterGlobalOverview(
    val center: TutoringCenter,
    val studentCount: Int = 0,
    val teacherCount: Int = 0,
    val groupCount: Int = 0,
    val attemptCount: Int = 0,
    val collectedRevenue: Double = 0.0,
    val debtAmount: Double = 0.0,
    val verified: Boolean = false,
    /** true bo'lsa markaz avto tozalashdan himoyalangan. */
    val keepForever: Boolean = false
)

data class SuperAdminGlobalStats(
    val totalCenters: Int = 0,
    val activeCenters: Int = 0,
    val suspendedCenters: Int = 0,
    val totalStudents: Int = 0,
    val totalTeachers: Int = 0,
    val totalAttempts: Int = 0,
    val totalRevenue: Double = 0.0
)

@Keep
data class GlobalAnnouncement(
    val id: String = "",
    val title: String = "",
    val message: String = "",
    val targetPlan: String = "ALL",
    val createdAtEpoch: Long = 0L
)

data class OmrBlankSheetConfig(
    val title: String = "OMR Javob Varaqasi",
    val centerName: String = "Ta'lim Nazorati Markazi",
    val subject: String = "Umumiy",
    val studentName: String? = null,
    val variantLabel: String = "",
    val closedQuestionCount: Int = 30,
    val optionCount: Int = 4,
    val openQuestionCount: Int = 0,
    val includeVariantGrid: Boolean = true,
    val includeStudentCodeGrid: Boolean = true,
    val answerKeyPreview: List<String> = emptyList()
)

data class TeacherKpiSummary(
    val teacher: TeacherRecord,
    val groupCount: Int,
    val studentCount: Int,
    val averageTestPercent: Double,
    val attendancePercent: Double,
    val collectedRevenue: Double,
    val debtAmount: Double,
    val calculatedSalary: Double,
    val isClaimed: Boolean
)

data class PortalAvailableTest(
    val test: AssessmentTest,
    val latestAttempt: TestAttempt? = null
)

data class PortalTestsBundle(
    val student: StudentRecord? = null,
    val items: List<PortalAvailableTest> = emptyList()
)

data class AdminFinanceSummary(
    val totalExpectedRevenue: Double = 0.0,
    val totalCollectedRevenue: Double = 0.0,
    val totalDebtAmount: Double = 0.0,
    val collectionRatePercent: Double = 0.0,
    val totalTeacherSalaries: Double = 0.0,
    val netCenterProfit: Double = 0.0
)

data class GroupComparisonStat(
    val group: StudyGroup,
    val studentCount: Int,
    val averageTestPercent: Double,
    val attendancePercent: Double,
    val averageRatingScore: Double
)

data class QuestionAccuracyStat(
    val questionIndex: Int,
    val questionText: String,
    val correctOption: String,
    val attemptCount: Int,
    val correctCount: Int,
    val accuracyPercent: Double
)
