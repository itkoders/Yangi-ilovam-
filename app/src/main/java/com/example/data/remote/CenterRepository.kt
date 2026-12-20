package com.example.data.remote

import com.example.domain.text.UzLatin
import android.content.Context
import com.example.domain.model.AssessmentTest
import com.example.domain.model.AttendanceRecord
import com.example.domain.model.AttendanceStatus
import com.example.domain.model.CenterGlobalOverview
import com.example.domain.model.GlobalAnnouncement
import com.example.domain.model.HomeworkRecord
import com.example.domain.model.HomeworkStatus
import com.example.domain.model.NotificationRecord
import com.example.domain.model.NotificationType
import com.example.domain.model.ParentPortalSnapshot
import com.example.domain.model.PaymentRecord
import com.example.domain.model.PaymentType
import com.example.domain.model.PortalAvailableTest
import com.example.domain.model.PortalTestsBundle
import com.example.domain.model.QuestionType
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import com.example.domain.model.StudyGroup
import com.example.domain.model.SuperAdminGlobalStats
import com.example.domain.model.TeacherInvite
import com.example.domain.model.TeacherRecord
import com.example.domain.model.TestAttempt
import com.example.domain.model.TestAvailabilityMode
import com.example.domain.model.TestMode
import com.example.domain.model.TestQuestion
import com.example.domain.model.TutoringCenter
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.portal.PortalCredentialsGenerator
import com.example.domain.rasch.RaschEngine
import com.example.domain.update.AppUpdateChecker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class CenterCloudSnapshot(
    val center: TutoringCenter?,
    val teachers: List<TeacherRecord>,
    val groups: List<StudyGroup>,
    val students: List<StudentRecord>,
    val attendance: List<AttendanceRecord>,
    val homework: List<HomeworkRecord>,
    val tests: List<AssessmentTest>,
    val attempts: List<TestAttempt>,
    val payments: List<PaymentRecord>,
    val notifications: List<NotificationRecord>
)

class CenterRepository(
    @Suppress("unused") context: Context? = null
) {
    private val refreshSignals = MutableSharedFlow<String>(extraBufferCapacity = 32)

    private fun nowEpochSec(): Long = System.currentTimeMillis() / 1000L

    /** Admin: tanlangan o'quvchilarni ustozga biriktiradi. Qaytaradi: yangilangan o'quvchilar soni. */
    suspend fun assignStudentsToTeacher(center: TutoringCenter, teacherUid: String, studentIds: List<String>): Result<Int> {
        return try {
            val res = PortalApi.postAdmin(
                "/api/center/students/assign-teacher",
                JSONObject()
                    .put("centerId", center.id)
                    .put("teacherUid", teacherUid)
                    .put("studentIds", JSONArray(studentIds))
            )
            notifyCenterUpdated(center.id)
            Result.success(res.optInt("updated"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun notifyCenterUpdated(centerId: String) {
        if (centerId.isNotBlank()) {
            refreshSignals.tryEmit(centerId)
        }
    }

    fun triggerRefresh(centerId: String) = notifyCenterUpdated(centerId)

    fun observeCenterSnapshot(centerId: String): Flow<CenterCloudSnapshot> {
        if (centerId.isBlank()) {
            return flow {
                emit(
                    CenterCloudSnapshot(
                        center = null,
                        teachers = emptyList(),
                        groups = emptyList(),
                        students = emptyList(),
                        attendance = emptyList(),
                        homework = emptyList(),
                        tests = emptyList(),
                        attempts = emptyList(),
                        payments = emptyList(),
                        notifications = emptyList()
                    )
                )
            }
        }
        return flow {
            var failures = 0
            while (true) {
                try {
                    // Kalit yo'q bo'lsa (kirish sahifasi, sessiya tiklanmoqda) so'rov yuborilmaydi va
                    // flow xato bilan tugamaydi: kalit paydo bo'lishi bilan yuklash davom etadi.
                    if (PortalApi.adminKey.isNullOrBlank() && PortalApi.bearerToken.isNullOrBlank()) {
                        kotlinx.coroutines.delay(500L)
                        continue
                    }
                    emit(fetchCenterSnapshot(centerId))
                    failures = 0
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logNeonError(e, NeonOperationType.LIST, "centers/$centerId")
                    // Vaqtinchalik uzilish (tarmoq, server) xato ekranini darhol chiqarmaydi:
                    // 3 marta qayta uriniladi, shundan keyin haqiqiy xato ko'rsatiladi.
                    failures++
                    if (failures < 3) {
                        kotlinx.coroutines.delay(2_000L)
                        continue
                    }
                    throw e
                }
                withTimeoutOrNull(POLL_INTERVAL_MS) {
                    refreshSignals.filter { it == centerId || it == REFRESH_ALL }.first()
                }
            }
        }.flowOn(Dispatchers.IO)
    }

    private suspend fun fetchCenterSnapshot(centerId: String): CenterCloudSnapshot {
        // Admin kaliti yo'q, o'qituvchi tokeni bor: rol bo'yicha dashboard orqali yuklanadi
        if (PortalApi.adminKey.isNullOrBlank() && !PortalApi.bearerToken.isNullOrBlank()) {
            return fetchDashboardSnapshot(centerId)
        }
        return fetchAdminSnapshot(centerId)
    }

    private suspend fun fetchDashboardSnapshot(centerId: String): CenterCloudSnapshot {
        val d = PortalApi.getDashboard()
        fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }
        val c = d.optJSONObject("center")
        val center = TutoringCenter(
            id = c?.optString("id").orEmpty().ifBlank { centerId },
            name = c?.optString("name").orEmpty().ifBlank { "Ta'lim Nazorati Markazi" },
            plan = c?.optString("plan").orEmpty().ifBlank { "PRO" },
            status = c?.optString("status").orEmpty().ifBlank { "ACTIVE" },
            renderPortalUrl = c?.optString("renderPortalUrl").orEmpty(),
            createdAtEpoch = c?.optLong("createdAtEpoch", 0L) ?: 0L,
            paymentDueDay = c?.optLong("paymentDueDay", 10L) ?: 10L
        )
        return CenterCloudSnapshot(
            center = center,
            teachers = d.optJSONArray("teachers")?.objects()?.map { it.toTeacherRecord() } ?: emptyList(),
            groups = d.optJSONArray("groups")?.objects()?.map { it.toStudyGroup() } ?: emptyList(),
            students = d.optJSONArray("students")?.objects()?.map { it.toStudentRecord() } ?: emptyList(),
            attendance = d.optJSONArray("attendance")?.objects()?.map { it.toAttendanceRecord() } ?: emptyList(),
            homework = d.optJSONArray("homework")?.objects()?.map { it.toHomeworkRecord() } ?: emptyList(),
            tests = d.optJSONArray("tests")?.objects()?.map { it.toAssessmentTest() } ?: emptyList(),
            attempts = d.optJSONArray("attempts")?.objects()?.map { it.toTestAttempt() } ?: emptyList(),
            payments = d.optJSONArray("payments")?.objects()?.map { it.toPaymentRecord() } ?: emptyList(),
            notifications = d.optJSONArray("notifications")?.objects()?.map { it.toNotificationRecord() } ?: emptyList()
        )
    }

    private suspend fun fetchAdminSnapshot(centerId: String): CenterCloudSnapshot = coroutineScope {
        val centerDef = async { fetchCenterById(centerId) }
        val teachersDef = async { fetchTeachers(centerId) }
        val groupsDef = async { fetchGroups(centerId) }
        val studentsDef = async { fetchStudents(centerId) }
        val attendanceDef = async { fetchAttendance(centerId) }
        val homeworkDef = async { fetchHomework(centerId) }
        val testsDef = async { fetchTests(centerId) }
        val attemptsDef = async { fetchTestAttempts(centerId) }
        val paymentsDef = async { fetchPayments(centerId) }
        val notificationsDef = async { fetchNotifications(centerId) }

        CenterCloudSnapshot(
            center = centerDef.await(),
            teachers = teachersDef.await(),
            groups = groupsDef.await(),
            students = studentsDef.await(),
            attendance = attendanceDef.await(),
            homework = homeworkDef.await(),
            tests = testsDef.await(),
            attempts = attemptsDef.await(),
            payments = paymentsDef.await(),
            notifications = notificationsDef.await()
        )
    }

    private suspend fun fetchCenterById(centerId: String): TutoringCenter? {
        val res = PortalApi.getCenterRows("centers", centerId)
        return res.firstOrNull()?.toTutoringCenter()
    }

    private suspend fun fetchTeachers(centerId: String): List<TeacherRecord> {
        val res = PortalApi.getCenterRows("teachers", centerId)
        return res.map { it.toTeacherRecord() }
    }

    private suspend fun fetchGroups(centerId: String): List<StudyGroup> {
        val res = PortalApi.getCenterRows("study_groups", centerId)
        return res.map { it.toStudyGroup() }
    }

    private suspend fun fetchStudents(centerId: String): List<StudentRecord> {
        val res = PortalApi.getCenterRows("students", centerId)
        return res.map { it.toStudentRecord() }
    }

    private suspend fun fetchAttendance(centerId: String): List<AttendanceRecord> {
        val res = PortalApi.getCenterRows("attendance_records", centerId)
        return res.map { it.toAttendanceRecord() }
    }

    private suspend fun fetchHomework(centerId: String): List<HomeworkRecord> {
        val res = PortalApi.getCenterRows("homework_records", centerId)
        return res.map { it.toHomeworkRecord() }
    }

    private suspend fun fetchTests(centerId: String): List<AssessmentTest> {
        val res = PortalApi.getCenterRows("assessment_tests", centerId)
        return res.map { it.toAssessmentTest() }
    }

    private suspend fun fetchTestAttempts(centerId: String): List<TestAttempt> {
        val res = PortalApi.getCenterRows("test_attempts", centerId)
        return res.map { it.toTestAttempt() }
    }

    private suspend fun fetchPayments(centerId: String): List<PaymentRecord> {
        val res = PortalApi.getCenterRows("payment_records", centerId)
        return res.map { it.toPaymentRecord() }
    }

    private suspend fun fetchNotifications(centerId: String): List<NotificationRecord> {
        val res = PortalApi.getCenterRows("notification_records", centerId)
        return res.map { it.toNotificationRecord() }
    }

    suspend fun fetchNotificationsOnce(centerId: String): List<NotificationRecord> {
        if (centerId.isBlank()) return emptyList()
        return runCatching { fetchNotifications(centerId) }.getOrDefault(emptyList())
    }

    suspend fun fetchParentPortalOnce(portalKey: String): ParentPortalSnapshot? {
        if (!portalKey.matches(Regex("^[a-f0-9]{64}$"))) return null
        return runCatching {
            PortalApi.getWithKey("/api/parent/snapshot-key", "x-portal-key", portalKey)
                .optJSONObject("row")?.toParentPortalSnapshot()
        }.getOrNull()
    }

    /**
     * Initializes the active session from Neon PostgreSQL using the stored centerId & role.
     */
    suspend fun ensureSessionInitialized(
        preferredCenterId: String?,
        role: String = UserRole.ADMIN.name,
        accessKey: String = ""
    ): Result<Pair<UserProfile, TutoringCenter>> {
        val cleanCenterId = preferredCenterId?.trim().orEmpty()
        if (cleanCenterId.isBlank()) {
            return Result.failure(IllegalStateException("Sessiya topilmadi. Qaytadan kiriş kodini kiriting."))
        }
        if (role.equals(UserRole.ADMIN.name, ignoreCase = true) && accessKey.isNotBlank()) {
            PortalApi.adminKey = accessKey.trim()
        } else if (!role.equals(UserRole.ADMIN.name, ignoreCase = true)) {
            // Boshqa rol sessiyasida eski admin kaliti qolib ketmasligi uchun
            PortalApi.adminKey = null
        }
        return try {
            val isTeacherSession = role.equals(UserRole.TEACHER.name, ignoreCase = true)
            var teacherRecord: TeacherRecord? = null
            // O'qituvchi markaz ma'lumotini admin kaliti bilan emas, token bilan (dashboard) oladi
            val center: TutoringCenter = if (isTeacherSession) {
                val teacherReply = PortalApi.post(
                    "/api/center/teacher-session",
                    JSONObject().put("centerId", cleanCenterId).put("teacherUid", accessKey)
                )
                teacherRecord = teacherReply.optJSONObject("row")?.toTeacherRecord()
                if (teacherRecord != null && !teacherRecord.active) {
                    return Result.failure(
                        IllegalStateException("Sizning öqituvçi hisobingiz administrator tomonidan vaqtinça bloklangan.")
                    )
                }
                PortalApi.bearerToken = teacherReply.optString("token").takeIf { it.isNotBlank() }
                    ?: return Result.failure(
                        IllegalStateException("Sessiya tiklanmadi. Kiriş sahifasidan qayta kiring.")
                    )
                val c = PortalApi.getDashboard().optJSONObject("center")
                    ?: return Result.failure(IllegalStateException("Markaz topilmadi. Kiriş sahifasidan qayta kiring."))
                TutoringCenter(
                    id = c.optString("id").ifBlank { cleanCenterId },
                    name = c.optString("name").ifBlank { "Ta'lim Nazorati Markazi" },
                    plan = c.optString("plan").ifBlank { "PRO" },
                    status = c.optString("status").ifBlank { "ACTIVE" },
                    renderPortalUrl = c.optString("renderPortalUrl")
                )
            } else {
                fetchCenterById(cleanCenterId)
                    ?: return Result.failure(IllegalStateException("Markaz topilmadi. Kiriş sahifasidan qayta kiring."))
            }
            if (center.status.equals("SUSPENDED", ignoreCase = true)) {
                return Result.failure(
                    IllegalStateException("Uşbu markaz faoliyati Super Admin tomonidan vaqtinça töxtatilgan.")
                )
            }

            if (isTeacherSession) {
                val teacher = teacherRecord
                val uid = accessKey.ifBlank { "claimed_teacher" }
                val profile = UserProfile(
                    id = uid,
                    userId = uid,
                    email = teacher?.email.orEmpty(),
                    displayName = teacher?.fullName?.ifBlank { "O'qituvchi" } ?: "O'qituvchi",
                    role = UserRole.TEACHER.name,
                    centerId = center.id,
                    subject = teacher?.subject?.ifBlank { "Umumiy" } ?: "Umumiy",
                    active = true
                )
                Result.success(profile to center)
            } else {
                val adminUid = center.ownerUid.ifBlank { "admin_${center.id}" }
                val profile = UserProfile(
                    id = adminUid,
                    userId = adminUid,
                    email = "",
                    displayName = "Administrator",
                    role = UserRole.ADMIN.name,
                    centerId = center.id,
                    subject = "Boshqaruv",
                    active = true
                )
                Result.success(profile to center)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.GET, "centers/$cleanCenterId")
            Result.failure(e)
        }
    }

    fun observeCenter(centerId: String, viewerUid: String): Flow<TutoringCenter?> =
        observeCenterSnapshot(centerId).map { it.center }

    fun observeTeachers(centerId: String, uid: String): Flow<List<TeacherRecord>> =
        observeCenterSnapshot(centerId).map { it.teachers }

    fun observeGroups(centerId: String, uid: String): Flow<List<StudyGroup>> =
        observeCenterSnapshot(centerId).map { it.groups }

    fun observeStudents(centerId: String, uid: String): Flow<List<StudentRecord>> =
        observeCenterSnapshot(centerId).map { it.students }

    fun observeAttendance(centerId: String, uid: String): Flow<List<AttendanceRecord>> =
        observeCenterSnapshot(centerId).map { it.attendance }

    fun observeHomework(centerId: String, uid: String): Flow<List<HomeworkRecord>> =
        observeCenterSnapshot(centerId).map { it.homework }

    fun observeTests(centerId: String, uid: String): Flow<List<AssessmentTest>> =
        observeCenterSnapshot(centerId).map { it.tests }

    fun observeTestAttempts(centerId: String, uid: String): Flow<List<TestAttempt>> =
        observeCenterSnapshot(centerId).map { it.attempts }

    fun observePayments(centerId: String, uid: String): Flow<List<PaymentRecord>> =
        observeCenterSnapshot(centerId).map { it.payments }

    fun observeNotifications(centerId: String, uid: String): Flow<List<NotificationRecord>> =
        observeCenterSnapshot(centerId).map { it.notifications }

    // --- AUTHENTICATION (CODE-ONLY + NEON) ---

    suspend fun verifyOrCreateAdminAccess(
        codeInput: String,
        createNewCenterName: String? = null,
        googleIdToken: String? = null
    ): Result<Pair<String, String>> {
        val cleanCode = PortalCredentialsGenerator.normalizeAdminCode(codeInput)
        if (!PortalCredentialsGenerator.isValidAdminCode(cleanCode)) {
            return Result.failure(IllegalArgumentException("Admin kodi kamida 6 ta belgidan iborat bölişi kerak."))
        }
        val adminKey = PortalCredentialsGenerator.computeAdminKey(cleanCode)
        PortalApi.adminKey = adminKey
        return try {
            val requestedName = createNewCenterName?.trim()?.take(120).orEmpty()
            val centerId: String = if (requestedName.isBlank()) {
                loginAdminPortal(cleanCode)
            } else {
                try {
                    // Yangi markaz: serverda ro'yxatdan o'tkaziladi (/api/center/register)
                    val body = JSONObject().put("code", cleanCode).put("centerName", requestedName)
                    if (!googleIdToken.isNullOrBlank()) body.put("googleIdToken", googleIdToken)
                    val reply = PortalApi.post("/api/center/register", body)
                    if (reply.optBoolean("isNew")) PlanPromoState.markNew()
                    reply.optString("centerId").ifBlank { throw IOException("Markaz yaratilmadi.") }
                } catch (e: PortalHttpException) {
                    // Kod allaqachon bor bo'lsa, oddiy kirish
                    if (e.code == 409) loginAdminPortal(cleanCode) else throw e
                }
            }
            Result.success(centerId to adminKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun loginAdminPortal(code: String): String {
        val reply = PortalApi.post(
            "/api/center/login",
            JSONObject().put("mode", "ADMIN").put("code", code)
        )
        return reply.optString("centerId").ifBlank { throw IOException("Markaz topilmadi.") }
    }

    suspend fun updateAdminAccessCode(center: TutoringCenter, newCodeInput: String): Result<String> {
        val cleanCode = PortalCredentialsGenerator.normalizeAdminCode(newCodeInput)
        if (!PortalCredentialsGenerator.isValidAdminCode(cleanCode)) {
            return Result.failure(IllegalArgumentException("Yangi Admin kodi kamida 6 ta belgidan iborat bölişi kerak."))
        }
        val newKey = PortalCredentialsGenerator.computeAdminKey(cleanCode)
        val now = nowEpochSec()
        return try {
            PortalApi.postAdmin(
                "/api/center/settings/admin-code",
                JSONObject().put("centerId", center.id).put("code", cleanCode)
            )
            PortalApi.adminKey = newKey
            notifyCenterUpdated(center.id)
            Result.success(newKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "admin_portals/$newKey")
            Result.failure(e)
        }
    }

    suspend fun verifyAndClaimTeacherInvite(loginInput: String, codeInput: String): Result<TeacherInvite> {
        val cleanLogin = PortalCredentialsGenerator.normalizeLogin(loginInput)
        val cleanCode = PortalCredentialsGenerator.normalizeCode(codeInput)
        if (cleanLogin.isBlank() || cleanCode.isBlank()) {
            return Result.failure(IllegalArgumentException("Login va kiriş kodini töliq kiriting."))
        }
        return try {
            // Ustoz kirishi serverda tekshiriladi va UID'i saqlanadi: /api/center/login (mode=TEACHER)
            val reply = PortalApi.post(
                "/api/center/login",
                JSONObject().put("mode", "TEACHER").put("login", cleanLogin).put("code", cleanCode)
            )
            val inv = reply.optJSONObject("invite")
                ?: return Result.failure(IllegalArgumentException("Login yoki kiriş kodi notöğri. Markaz administratoridan tekşiring."))
            PortalApi.adminKey = null
            PortalApi.bearerToken = reply.optString("token").takeIf { it.isNotBlank() }
            // Kirishdan oldin markaz ma'lumoti yuklanishi tekshiriladi: aks holda foydalanuvchi
            // bo'sh "Sessiya tugagan" ekraniga tushib qolardi.
            try {
                PortalApi.getDashboard()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PortalApi.bearerToken = null
                return Result.failure(
                    IllegalStateException("Markaz malumotini yuklab bölmadi. Internetni tekşirib, qayta urinib köring.")
                )
            }
            Result.success(inv.toTeacherInviteFromPortal())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- MUTATIONS ---

    suspend fun updateCenterWeights(
        center: TutoringCenter,
        name: String,
        testWeight: Int,
        attendanceWeight: Int,
        homeworkWeight: Int,
        parentPortalEnabled: Boolean
    ): Result<Unit> {
        return try {
            require(testWeight + attendanceWeight + homeworkWeight == 100) {
                "Baholash foizlari yig'indisi 100% bo'lishi shart."
            }
            PortalApi.postAdmin(
                "/api/center/settings/weights",
                JSONObject()
                    .put("centerId", center.id)
                    .put("name", name.trim().take(120))
                    .put("testWeight", testWeight)
                    .put("attendanceWeight", attendanceWeight)
                    .put("homeworkWeight", homeworkWeight)
                    .put("parentPortalEnabled", parentPortalEnabled)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "centers/${center.id}")
            Result.failure(e)
        }
    }

    suspend fun updateCenterUpdateConfig(
        center: TutoringCenter,
        latestVersionCode: Long,
        latestVersionName: String,
        downloadUrl: String,
        updateNotes: String,
        githubRepo: String
    ): Result<Unit> {
        return try {
            val cleanUrl = downloadUrl.trim().take(300)
            require(cleanUrl.isEmpty() || AppUpdateChecker.isSafeHttpsUrl(cleanUrl)) {
                "Yuklab olish havolasi https:// bilan boshlanishi shart."
            }
            val normalizedRepo = if (githubRepo.isBlank()) {
                ""
            } else {
                AppUpdateChecker.normalizeGithubRepo(githubRepo).also {
                    require(it.isNotBlank()) {
                        "GitHub ombori formati noto'g'ri (masalan: username/talim-nazorati)."
                    }
                }
            }
            val safeCode = latestVersionCode.coerceIn(0L, 1_000_000L)
            PortalApi.postAdmin(
                "/api/center/settings/update-config",
                JSONObject()
                    .put("centerId", center.id)
                    .put("latestVersionCode", safeCode)
                    .put("latestVersionName", latestVersionName.trim().take(32))
                    .put("downloadUrl", cleanUrl)
                    .put("updateNotes", updateNotes.trim().take(500))
                    .put("githubRepo", normalizedRepo.take(120))
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "centers/${center.id}")
            Result.failure(e)
        }
    }

    private fun mergedMembers(center: TutoringCenter, extraUid: String? = null): List<String> =
        (center.memberUids + center.ownerUid + center.adminUids + listOfNotNull(extraUid))
            .filter { it.isNotBlank() && !it.startsWith("pending_") }
            .distinct()
            .take(50)

    suspend fun addTeacher(
        center: TutoringCenter,
        fullName: String,
        email: String,
        phone: String,
        subject: String,
        teacherUidInput: String
    ): Result<Unit> {
        return createOrUpdateTeacherWithCredentials(
            center = center,
            existingTeacher = null,
            fullName = fullName,
            phone = phone,
            subject = subject,
            salaryPercent = 40.0,
            canManageStudents = true,
            canManageTests = true,
            canManagePayments = false,
            assignedGroupIds = emptyList(),
            allGroups = emptyList(),
            allStudents = emptyList(),
            emailHint = email,
            explicitTeacherUid = teacherUidInput
        ).map { }
    }

    suspend fun createOrUpdateTeacherWithCredentials(
        center: TutoringCenter,
        existingTeacher: TeacherRecord?,
        fullName: String,
        phone: String,
        subject: String,
        salaryPercent: Double,
        canManageStudents: Boolean,
        canManageTests: Boolean,
        canManagePayments: Boolean,
        assignedGroupIds: List<String>,
        allGroups: List<StudyGroup>,
        allStudents: List<StudentRecord>,
        customLogin: String = "",
        customCode: String = "",
        regenerateCode: Boolean = false,
        emailHint: String = "",
        explicitTeacherUid: String = ""
    ): Result<TeacherRecord> {
        val cleanName = fullName.trim().take(120)
        val id = existingTeacher?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        return try {
            val cleanSubject = subject.trim().ifBlank { "Umumiy" }.take(100)
            val cleanPhone = phone.trim().take(40)
            val cleanSalary = salaryPercent.coerceIn(0.0, 100.0)
            val cleanGroupIds = assignedGroupIds.distinct().take(50)

            val generated = PortalCredentialsGenerator.generateForTeacher(cleanName)
            val finalLogin = PortalCredentialsGenerator.normalizeLogin(customLogin)
                .ifBlank { existingTeacher?.portalLogin?.takeIf { it.isNotBlank() } ?: generated.login }
                .take(64)
            val finalCode = if (regenerateCode) {
                generated.code
            } else {
                PortalCredentialsGenerator.normalizeCode(customCode)
                    .ifBlank { existingTeacher?.portalCode?.takeIf { it.isNotBlank() } ?: generated.code }
            }.take(32)
            val finalInviteKey = PortalCredentialsGenerator.computePortalKey(finalLogin, finalCode)

            val resolvedTeacherUid = existingTeacher?.teacherUid?.takeIf { it.isNotBlank() }
                ?: explicitTeacherUid.trim().takeIf { it.isNotBlank() }
                ?: "claimed_$id"
            val isActive = existingTeacher?.active ?: true
            val resolvedEmail = existingTeacher?.email?.ifBlank { emailHint.trim() } ?: emailHint.trim().take(200)
            val resolvedMembers = mergedMembers(center, resolvedTeacherUid)
            val nextVersion = if (existingTeacher == null) 1L else existingTeacher.version + 1L
            val now = nowEpochSec()

            PortalApi.postAdmin(
                "/api/center/teachers/save-admin",
                JSONObject()
                    .put("centerId", center.id)
                    .put("id", id)
                    .put("teacherUid", resolvedTeacherUid)
                    .put("fullName", cleanName)
                    .put("email", resolvedEmail)
                    .put("phone", cleanPhone)
                    .put("subject", cleanSubject)
                    .put("active", isActive)
                    .put("portalLogin", finalLogin)
                    .put("portalCode", finalCode)
                    .put("assignedGroupIds", JSONArray(cleanGroupIds))
                    .put("canManageStudents", canManageStudents)
                    .put("canManageTests", canManageTests)
                    .put("canManagePayments", canManagePayments)
                    .put("salaryPercent", cleanSalary)
                    .put("version", nextVersion)
            )
            notifyCenterUpdated(center.id)
            Result.success(
                TeacherRecord(
                    id = id,
                    ownerUid = center.ownerUid,
                    teacherUid = resolvedTeacherUid,
                    memberUids = resolvedMembers,
                    fullName = cleanName,
                    email = resolvedEmail,
                    phone = cleanPhone,
                    subject = cleanSubject,
                    active = isActive,
                    portalLogin = finalLogin,
                    portalCode = finalCode,
                    inviteKey = finalInviteKey,
                    assignedGroupIds = cleanGroupIds,
                    canManageStudents = canManageStudents,
                    canManageTests = canManageTests,
                    canManagePayments = canManagePayments,
                    salaryPercent = cleanSalary,
                    version = nextVersion
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "teachers/$id")
            Result.failure(e)
        }
    }

    suspend fun toggleTeacherActiveStatus(
        center: TutoringCenter,
        teacher: TeacherRecord,
        active: Boolean,
        allGroups: List<StudyGroup>,
        allStudents: List<StudentRecord>
    ): Result<Unit> {
        return try {
            PortalApi.postAdmin(
                "/api/center/teachers/toggle-admin",
                JSONObject().put("centerId", center.id).put("teacherId", teacher.id).put("active", active)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "teachers/${teacher.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteTeacherAndRevokeInvite(
        center: TutoringCenter,
        teacher: TeacherRecord
    ): Result<Unit> {
        return try {
            PortalApi.postAdmin(
                "/api/center/teachers/delete-admin",
                JSONObject().put("centerId", center.id).put("teacherId", teacher.id)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.DELETE, "teachers/${teacher.id}")
            Result.failure(e)
        }
    }

    suspend fun syncTeacherMembershipToAssignedDocs(
        center: TutoringCenter,
        teacher: TeacherRecord,
        groups: List<StudyGroup>,
        students: List<StudentRecord>
    ) {
        if (!teacher.isClaimedByTeacher() || !teacher.active) return
        val groupIds = JSONArray(
            groups.filter { it.assignedTeacherId == teacher.id || it.id in teacher.assignedGroupIds }.map { it.id }
        )
        try {
            PortalApi.postAdmin(
                "/api/center/teachers/sync-admin",
                JSONObject()
                    .put("centerId", center.id)
                    .put("teacherId", teacher.id)
                    .put("teacherUid", teacher.teacherUid)
                    .put("groupIds", groupIds)
            )
        } catch (_: Exception) {
        }
    }

    suspend fun addOrUpdateGroup(
        center: TutoringCenter,
        existingGroup: StudyGroup?,
        name: String,
        subject: String,
        teacherName: String,
        scheduleDays: String,
        lessonTime: String,
        assignedTeacher: TeacherRecord? = null,
        actingTeacherUid: String = ""
    ): Result<Unit> {
        val id = existingGroup?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        return try {
            val resolvedTeacherId = assignedTeacher?.id ?: existingGroup?.assignedTeacherId.orEmpty()
            val resolvedTeacherName = assignedTeacher?.fullName ?: teacherName.trim().take(120)
            val resolvedTeacherUid = when {
                assignedTeacher != null && assignedTeacher.isClaimedByTeacher() -> assignedTeacher.teacherUid
                actingTeacherUid.isNotBlank() -> actingTeacherUid
                existingGroup != null && existingGroup.teacherUid.isNotBlank() -> existingGroup.teacherUid
                else -> center.ownerUid.ifBlank { "admin_${center.id}" }
            }
            val resolvedMembers = mergedMembers(center, resolvedTeacherUid)
            val now = nowEpochSec()
            val nextVersion = if (existingGroup == null) 1L else existingGroup.version + 1L

            PortalApi.postAuthorized(
                "/api/center/groups/save",
                JSONObject()
                    .put("centerId", center.id)
                    .put("id", id)
                    .put("teacherUid", resolvedTeacherUid)
                    .put("name", name)
                    .put("subject", subject)
                    .put("teacherName", resolvedTeacherName)
                    .put("scheduleDays", scheduleDays)
                    .put("lessonTime", lessonTime)
                    .put("assignedTeacherId", resolvedTeacherId)
                    .put("version", nextVersion)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "study_groups/$id")
            Result.failure(e)
        }
    }

    suspend fun deleteGroup(center: TutoringCenter, groupId: String): Result<Unit> {
        return try {
            PortalApi.postAuthorized(
                "/api/center/groups/delete",
                JSONObject().put("centerId", center.id).put("groupId", groupId)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.DELETE, "study_groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun transferStudentToGroup(
        center: TutoringCenter,
        student: StudentRecord,
        targetGroup: StudyGroup
    ): Result<StudentRecord> {
        return try {
            val now = nowEpochSec()
            val resolvedTeacherUid = targetGroup.teacherUid.takeIf {
                it.isNotBlank() && !it.startsWith("pending_")
            } ?: center.ownerUid.ifBlank { "admin_${center.id}" }
            val resolvedMembers = mergedMembers(center, resolvedTeacherUid)
            val resolvedSubject = targetGroup.subject.trim().ifBlank { student.subject.ifBlank { "Umumiy" } }
            val nextVersion = student.version + 1L

            PortalApi.postAuthorized(
                "/api/center/students/transfer",
                JSONObject()
                    .put("centerId", center.id)
                    .put("studentId", student.id)
                    .put("groupId", targetGroup.id)
                    .put("groupName", targetGroup.name)
                    .put("subject", resolvedSubject)
                    .put("teacherUid", resolvedTeacherUid)
                    .put("version", nextVersion)
            )
            notifyCenterUpdated(center.id)
            Result.success(
                student.copy(
                    groupId = targetGroup.id,
                    groupName = targetGroup.name,
                    subject = resolvedSubject,
                    teacherUid = resolvedTeacherUid,
                    memberUids = resolvedMembers,
                    version = nextVersion,
                    updatedAtEpoch = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "students/${student.id}")
            Result.failure(e)
        }
    }

    suspend fun addOrUpdateStudent(
        center: TutoringCenter,
        existingStudent: StudentRecord?,
        fullName: String,
        phone: String,
        parentPhone: String,
        group: StudyGroup?,
        subject: String,
        enrolledDate: String,
        monthlyFee: Double,
        discountPercent: Double,
        portalLogin: String = "",
        portalCode: String = "",
        staffIdentity: ChatIdentity? = null
    ): Result<StudentRecord> {
        val id = existingStudent?.id?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString().replace("-", "").take(20)
        return try {
            val resolvedGroupId = group?.id.orEmpty()
            val resolvedGroupName = group?.name ?: existingStudent?.groupName.orEmpty().ifBlank { "Guruhsiz" }
            val resolvedSubject = subject.trim().ifBlank { group?.subject.orEmpty().ifBlank { "Umumiy" } }
            val resolvedTeacherUid = group?.teacherUid?.takeIf {
                it.isNotBlank() && !it.startsWith("pending_")
            } ?: center.ownerUid.ifBlank { "admin_${center.id}" }
            val resolvedMembers = mergedMembers(center, resolvedTeacherUid)

            val generated = PortalCredentialsGenerator.generateForStudent(fullName)
            val finalLogin = PortalCredentialsGenerator.normalizeLogin(portalLogin)
                .ifBlank { existingStudent?.portalLogin?.takeIf { it.isNotBlank() } ?: generated.login }
                .take(64)
            val finalCode = PortalCredentialsGenerator.normalizeCode(portalCode)
                .ifBlank { existingStudent?.portalCode?.takeIf { it.isNotBlank() } ?: generated.code }
                .take(32)
            val finalPortalKey = PortalCredentialsGenerator.computePortalKey(finalLogin, finalCode)
            val savedVersion = if (existingStudent == null) 1L else existingStudent.version + 1L
            val now = nowEpochSec()

            val studentPayload = JSONObject()
                    .put("centerId", center.id)
                    .put("id", id)
                    .put("teacherUid", resolvedTeacherUid)
                    .put("fullName", fullName)
                    .put("phone", phone)
                    .put("parentPhone", parentPhone)
                    .put("groupId", resolvedGroupId)
                    .put("groupName", resolvedGroupName)
                    .put("subject", resolvedSubject)
                    .put("enrolledDate", enrolledDate)
                    .put("monthlyFee", monthlyFee)
                    .put("discountPercent", discountPercent)
                    .put("portalLogin", finalLogin)
                    .put("portalCode", finalCode)
                    .put("version", savedVersion)
                    .put("oldPortalKey", existingStudent?.portalKey.orEmpty())
            // O'qituvchi o'z identifikatori bilan yuboradi (admin kaliti uning qo'lida yo'q)
            if (staffIdentity != null) {
                PortalApi.postWithHeaders("/api/center/students/save-staff", staffIdentity.headers(), studentPayload)
            } else {
                PortalApi.postAuthorized("/api/center/students/save", studentPayload)
            }

            notifyCenterUpdated(center.id)
            Result.success(
                StudentRecord(
                    id = id,
                    ownerUid = existingStudent?.ownerUid?.ifBlank { center.ownerUid } ?: center.ownerUid,
                    teacherUid = resolvedTeacherUid,
                    memberUids = resolvedMembers,
                    fullName = fullName.trim().take(120),
                    phone = phone.trim().take(40),
                    parentPhone = parentPhone.trim().take(40),
                    groupId = resolvedGroupId,
                    groupName = resolvedGroupName,
                    subject = resolvedSubject.take(100),
                    enrolledDate = enrolledDate.trim().take(32),
                    monthlyFee = monthlyFee.coerceAtLeast(0.0),
                    discountPercent = discountPercent.coerceIn(0.0, 100.0),
                    portalLogin = finalLogin,
                    portalCode = finalCode,
                    portalKey = finalPortalKey,
                    version = savedVersion
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "students/$id")
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(center: TutoringCenter, studentId: String, portalKey: String = ""): Result<Unit> {
        return try {
            PortalApi.postAuthorized(
                "/api/center/students/delete",
                JSONObject()
                    .put("centerId", center.id)
                    .put("studentId", studentId)
                    .put("portalKey", portalKey)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.DELETE, "students/$studentId")
            Result.failure(e)
        }
    }

    suspend fun syncParentPortalSnapshot(
        center: TutoringCenter,
        student: StudentRecord,
        analytics: StudentAnalytics,
        teacherName: String,
        attempts: List<TestAttempt>,
        attendance: List<AttendanceRecord>,
        homework: List<HomeworkRecord>,
        payments: List<PaymentRecord>,
        notifications: List<NotificationRecord>,
        groupRank: Int = 0,
        groupSize: Int = 0,
        groupTopJson: String = "[]",
        centerRank: Int = 0,
        centerSize: Int = 0,
        centerTopJson: String = "[]"
    ): Result<Unit> {
        val portalKey = student.portalKey.takeIf { it.matches(Regex("^[a-f0-9]{64}$")) }
            ?: run {
                if (student.portalLogin.isBlank() || student.portalCode.isBlank()) {
                    return Result.success(Unit)
                }
                PortalCredentialsGenerator.computePortalKey(student.portalLogin, student.portalCode)
            }
        return try {
            val stuAttempts = attempts.filter { it.studentId == student.id }.sortedByDescending { it.submittedAtEpoch }
            val stuAttendance = attendance.filter { it.studentId == student.id }.sortedByDescending { it.date }
            val stuHomework = homework.filter { it.studentId == student.id }.sortedByDescending { it.assignedDate }
            val stuPayments = payments.filter { it.studentId == student.id }.sortedByDescending { it.paymentDate }
            val stuAlerts = notifications
                .filter { it.studentId == student.id || it.studentId.isBlank() }
                .sortedByDescending { it.createdAtEpoch }

            val scoresHistory = stuAttempts.sortedBy { it.submittedAtEpoch }
                .takeLast(30)
                .map { it.percentage.coerceIn(0.0, 100.0) }

            val testsJson = JSONArray(
                stuAttempts.take(12).map { a ->
                    JSONObject().apply {
                        put("title", a.testTitle)
                        put("mode", a.modeEnum().labelUz)
                        put("correct", a.correctCount)
                        put("total", a.correctCount + a.wrongCount)
                        put("pct", a.percentage)
                        put("theta", a.raschTheta)
                        put("wrong", a.wrongQuestions.joinToString(", "))
                        put("epoch", a.submittedAtEpoch)
                    }
                }
            ).toString().take(14800)

            val attJson = JSONArray(
                stuAttendance.take(15).map { att ->
                    JSONObject().apply {
                        put("date", att.date)
                        put("status", att.statusEnum().labelUz)
                        put("statusKey", att.status)
                        put("note", att.note)
                    }
                }
            ).toString().take(14800)

            val hwJson = JSONArray(
                stuHomework.take(12).map { hw ->
                    JSONObject().apply {
                        put("date", hw.assignedDate)
                        put("title", hw.title)
                        put("status", hw.statusEnum().labelUz)
                        put("statusKey", hw.completionStatus)
                        put("score", hw.readinessScore)
                        put("comment", hw.teacherComment)
                    }
                }
            ).toString().take(14800)

            val payJson = JSONArray(
                stuPayments.take(12).map { p ->
                    JSONObject().apply {
                        put("date", p.paymentDate)
                        put("month", p.monthKey)
                        put("amount", p.paidAmount)
                        put("debt", p.debtAmount)
                        put("type", p.typeEnum().labelUz)
                        put("note", p.note)
                    }
                }
            ).toString().take(14800)

            val alertJson = JSONArray(
                stuAlerts.take(10).map { n ->
                    JSONObject().apply {
                        put("type", n.typeEnum().labelUz)
                        put("title", n.title)
                        put("message", n.message)
                        put("epoch", n.createdAtEpoch)
                    }
                }
            ).toString().take(14800)

            val now = nowEpochSec()
            val rowJson = JSONObject()
                .put("center_id", center.id)
                .put("center_name", center.name.trim().ifBlank { "Ta'lim Nazorati Markazi" }.take(120))
                .put("student_id", student.id)
                .put("student_name", student.fullName.trim().ifBlank { "O'quvchi" }.take(120))
                .put("group_name", student.groupName.trim().ifBlank { "Guruhsiz" }.take(100))
                .put("subject", student.subject.trim().ifBlank { "Umumiy" }.take(100))
                .put("teacher_name", teacherName.trim().take(120))
                .put("enrolled_date", student.enrolledDate.trim().take(32))
                .put("portal_login", student.portalLogin.trim().ifBlank { "oquvchi" }.take(64))
                .put("parent_portal_enabled", center.parentPortalEnabled)
                .put("overall_rating_score", analytics.overallRatingScore.coerceIn(0.0, 100.0))
                .put("average_test_percent", analytics.averageTestPercent.coerceIn(0.0, 100.0))
                .put("attendance_percent", analytics.attendancePercent.coerceIn(0.0, 100.0))
                .put("homework_completion_percent", analytics.homeworkCompletionPercent.coerceIn(0.0, 100.0))
                .put("average_readiness_score", analytics.averageReadinessScore.coerceIn(0.0, 100.0))
                .put("rasch_theta", analytics.raschTheta ?: 0.0)
                .put("has_rasch_theta", analytics.raschTheta != null)
                .put("rasch_level_uz", analytics.raschLevelUz.take(80))
                .put("present_count", analytics.presentCount.toLong().coerceAtLeast(0L))
                .put("absent_count", analytics.absentCount.toLong().coerceAtLeast(0L))
                .put("late_count", analytics.lateCount.toLong().coerceAtLeast(0L))
                .put("excused_count", analytics.excusedCount.toLong().coerceAtLeast(0L))
                .put("current_month_due", analytics.currentMonthDue.coerceAtLeast(0.0))
                .put("current_month_paid", analytics.currentMonthPaid.coerceAtLeast(0.0))
                .put("current_month_debt", analytics.currentMonthDebt.coerceAtLeast(0.0))
                .put("test_scores_history_json", JSONArray(scoresHistory).toString())
                .put("recent_tests_json", testsJson)
                .put("recent_attendance_json", attJson)
                .put("recent_homework_json", hwJson)
                .put("recent_payments_json", payJson)
                .put("recent_alerts_json", alertJson)
                .put("group_rank", groupRank)
                .put("group_size", groupSize)
                .put("group_top_json", groupTopJson.take(4000))
                .put("center_rank", centerRank)
                .put("center_size", centerSize)
                .put("center_top_json", centerTopJson.take(4000))
            PortalApi.postAdmin(
                "/api/center/parent-snapshot/save-admin",
                JSONObject()
                    .put("centerId", center.id)
                    .put("portalKey", portalKey)
                    .put("row", rowJson)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "parent_portals/$portalKey")
            Result.failure(e)
        }
    }

    fun observeParentPortal(portalKey: String): Flow<ParentPortalSnapshot?> = flow {
        if (!portalKey.matches(Regex("^[a-f0-9]{64}$"))) {
            emit(null)
            return@flow
        }
        while (true) {
            try {
                val res = PortalApi.getWithKey("/api/parent/snapshot-key", "x-portal-key", portalKey)
                emit(res.optJSONObject("row")?.toParentPortalSnapshot())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logNeonError(e, NeonOperationType.GET, "parent_portals/$portalKey")
                throw e
            }
            withTimeoutOrNull(POLL_INTERVAL_MS) {
                refreshSignals.filter { it == portalKey || it == REFRESH_ALL }.first()
            }
        }
    }.flowOn(Dispatchers.IO)

    suspend fun verifyParentPortal(login: String, code: String): Result<Pair<String, ParentPortalSnapshot>> {
        val cleanLogin = PortalCredentialsGenerator.normalizeLogin(login)
        val cleanCode = PortalCredentialsGenerator.normalizeCode(code)
        if (cleanLogin.isBlank() || cleanCode.isBlank()) {
            return Result.failure(IllegalArgumentException("Login va kiriş kodini kiriting."))
        }
        val portalKey = PortalCredentialsGenerator.computePortalKey(cleanLogin, cleanCode)
        return try {
            // Parol tekshiruvi serverda: /api/parent/login (Neon ulanishi ilovada emas)
            val reply = PortalApi.post(
                "/api/parent/login",
                JSONObject().put("login", cleanLogin).put("code", cleanCode)
            )
            val snapshotJson = reply.optJSONObject("snapshot")
                ?: return Result.failure(IllegalArgumentException("Login yoki kiriş kodi notöğri. Öqituvçingizdan tekşiring."))
            val snapshot = snapshotJson.toParentPortalSnapshot()
            if (!snapshot.parentPortalEnabled) {
                return Result.failure(IllegalStateException("Uşbu öquv markazida ota-ona kabineti vaqtinça öçirilgan."))
            }
            Result.success(portalKey to snapshot)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordAttendance(
        center: TutoringCenter,
        student: StudentRecord,
        date: String,
        status: AttendanceStatus,
        note: String,
        existingRecord: AttendanceRecord?
    ): Result<Unit> {
        val docId = existingRecord?.id?.takeIf { it.isNotBlank() }
            ?: "${student.id}_${date.replace("-", "")}"
        return try {
            // Davomat serverda saqlanadi: /api/center/attendance/save (admin kaliti yoki ustoz tokeni bilan)
            PortalApi.postAuthorized(
                "/api/center/attendance/save",
                JSONObject()
                    .put("centerId", center.id)
                    .put("studentId", student.id)
                    .put("groupId", student.groupId)
                    .put("date", date)
                    .put("status", status.name)
                    .put("note", note.trim().take(300))
                    .put("version", (existingRecord?.version ?: 0L) + 1L)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveHomework(
        center: TutoringCenter,
        student: StudentRecord,
        assignedDate: String,
        title: String,
        content: String,
        status: HomeworkStatus,
        readinessScore: Int,
        comment: String,
        existingId: String? = null,
        upsertByStudentDate: Boolean = false
    ): Result<Unit> {
        val id = when {
            !existingId.isNullOrBlank() -> existingId
            upsertByStudentDate -> "hw_${student.id}_${assignedDate.replace("-", "")}"
            else -> UUID.randomUUID().toString().replace("-", "").take(20)
        }
        return try {
            val now = nowEpochSec()
            val uid = center.ownerUid.ifBlank { "admin_${center.id}" }
            PortalApi.postAuthorized(
                "/api/center/homework/save",
                JSONObject()
                    .put("centerId", center.id)
                    .put("id", id)
                    .put("studentId", student.id)
                    .put("assignedDate", assignedDate)
                    .put("title", title.trim().take(150))
                    .put("content", content.trim().take(1000))
                    .put("status", status.name)
                    .put("readinessScore", readinessScore.coerceIn(0, 100))
                    .put("comment", comment.trim().take(500))
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "homework_records/$id")
            Result.failure(e)
        }
    }

    suspend fun markGroupAttendanceBulk(
        center: TutoringCenter,
        students: List<StudentRecord>,
        date: String,
        status: AttendanceStatus,
        existingByStudent: Map<String, AttendanceRecord> = emptyMap(),
        note: String = ""
    ): Result<Int> {
        if (students.isEmpty()) return Result.success(0)
        return try {
            val monthKey = date.take(7)
            val now = nowEpochSec()
            val uid = center.ownerUid.ifBlank { "admin_${center.id}" }
            val membersJson = JSONArray(mergedMembers(center, uid)).toString()
            val items = JSONArray()
            students.forEach { stu ->
                val existing = existingByStudent[stu.id]
                items.put(
                    JSONObject()
                        .put("id", stu.id)
                        .put("docId", existing?.id?.takeIf { it.isNotBlank() } ?: "${stu.id}_${date.replace("-", "")}")
                        .put("version", existing?.version ?: 0L)
                )
            }
            PortalApi.postAuthorized(
                "/api/center/attendance/bulk",
                JSONObject()
                    .put("centerId", center.id)
                    .put("date", date)
                    .put("status", status.name)
                    .put("note", note.trim().take(300))
                    .put("students", items)
            )
            notifyCenterUpdated(center.id)
            Result.success(students.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "attendance_records/bulk_$date")
            Result.failure(e)
        }
    }

    suspend fun batchUpsertGroupHomework(
        center: TutoringCenter,
        students: List<StudentRecord>,
        assignedDate: String,
        title: String,
        status: HomeworkStatus,
        readinessScore: Int,
        comment: String
    ): Result<Int> {
        if (students.isEmpty()) return Result.success(0)
        return try {
            val now = nowEpochSec()
            val uid = center.ownerUid.ifBlank { "admin_${center.id}" }
            val membersJson = JSONArray(mergedMembers(center, uid)).toString()
            val safeDate = assignedDate.replace("-", "")
            val idArray = JSONArray()
            students.forEach { idArray.put(it.id) }
            PortalApi.postAuthorized(
                "/api/center/homework/bulk",
                JSONObject()
                    .put("centerId", center.id)
                    .put("assignedDate", assignedDate)
                    .put("title", title.trim().take(150))
                    .put("status", status.name)
                    .put("readinessScore", readinessScore.coerceIn(0, 100))
                    .put("comment", comment.trim().take(500))
                    .put("studentIds", idArray)
            )
            notifyCenterUpdated(center.id)
            Result.success(students.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.WRITE, "homework_records/bulk_$assignedDate")
            Result.failure(e)
        }
    }

    suspend fun saveTest(
        center: TutoringCenter,
        title: String,
        subject: String,
        groupId: String,
        durationMinutes: Int,
        questions: List<TestQuestion>,
        actingTeacherUid: String = "",
        availabilityMode: String = TestAvailabilityMode.DOIMIY.name,
        windowStartEpoch: Long = 0L,
        windowEndEpoch: Long = 0L
    ): Result<AssessmentTest> {
        val id = UUID.randomUUID().toString().replace("-", "").take(20)
        return try {
            val now = nowEpochSec()
            val resolvedMode = if (availabilityMode.equals(TestAvailabilityMode.CHEGARALANGAN.name, ignoreCase = true)) {
                TestAvailabilityMode.CHEGARALANGAN.name
            } else {
                TestAvailabilityMode.DOIMIY.name
            }
            val resolvedStart = if (resolvedMode == TestAvailabilityMode.CHEGARALANGAN.name) windowStartEpoch.coerceAtLeast(0L) else 0L
            val resolvedEnd = if (resolvedMode == TestAvailabilityMode.CHEGARALANGAN.name) windowEndEpoch.coerceAtLeast(0L) else 0L
            if (resolvedMode == TestAvailabilityMode.CHEGARALANGAN.name && (resolvedStart <= 0L || resolvedEnd <= resolvedStart)) {
                return Result.failure(
                    IllegalArgumentException("Çegaralangan test uçun boşlaniş va tugaş vaqtini töğri belgilang.")
                )
            }

            val uid = actingTeacherUid.ifBlank { center.ownerUid.ifBlank { "admin_${center.id}" } }
            val normalizedQuestions = questions.mapIndexed { idx, q ->
                val isOpen = q.typeEnum() == QuestionType.OCHIQ
                q.copy(
                    index = (idx + 1).toLong(),
                    text = q.text.trim(),
                    optionA = if (isOpen) "" else q.optionA.trim(),
                    optionB = if (isOpen) "" else q.optionB.trim(),
                    optionC = if (isOpen) "" else q.optionC.trim(),
                    optionD = if (isOpen) "" else q.optionD.trim(),
                    optionE = if (isOpen) "" else q.optionE.trim(),
                    correctOption = if (isOpen) q.correctOption.trim() else q.correctOption.trim().uppercase(),
                    anchorId = q.anchorId.trim(),
                    type = q.typeEnum().name
                )
            }
            val qJson = JSONArray(
                normalizedQuestions.map { q ->
                    JSONObject().apply {
                        put("index", q.index)
                        put("text", q.text)
                        put("optionA", q.optionA)
                        put("optionB", q.optionB)
                        put("optionC", q.optionC)
                        put("optionD", q.optionD)
                        put("optionE", q.optionE)
                        put("correctOption", q.correctOption)
                        put("anchorId", q.anchorId)
                        put("type", q.type)
                        put("points", q.points)
                    }
                }
            ).toString()
            val anchorCalibrated = normalizedQuestions.any { it.anchorId.isNotBlank() }
            val safeTitle = title.trim().take(160)
            val safeSubject = subject.trim().take(100)
            val safeDuration = durationMinutes.coerceIn(1, 360).toLong()
            val members = mergedMembers(center, uid)

            PortalApi.postAuthorized(
                "/api/center/tests/save-admin",
                JSONObject()
                    .put("centerId", center.id)
                    .put("id", id)
                    .put("title", safeTitle)
                    .put("subject", safeSubject)
                    .put("groupId", groupId)
                    .put("durationMinutes", safeDuration)
                    .put("availabilityMode", resolvedMode)
                    .put("windowStartEpoch", resolvedStart)
                    .put("windowEndEpoch", resolvedEnd)
                    .put("questions", JSONArray(qJson))
            )
            notifyCenterUpdated(center.id)
            Result.success(
                AssessmentTest(
                    id = id,
                    ownerUid = center.ownerUid,
                    teacherUid = uid,
                    memberUids = members,
                    title = safeTitle,
                    subject = safeSubject,
                    groupId = groupId,
                    durationMinutes = safeDuration,
                    questionCount = normalizedQuestions.size.toLong(),
                    questions = normalizedQuestions,
                    anchorCalibrated = anchorCalibrated,
                    availabilityMode = resolvedMode,
                    windowStartEpoch = resolvedStart,
                    windowEndEpoch = resolvedEnd,
                    version = 1L,
                    createdAtEpoch = now,
                    updatedAtEpoch = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "assessment_tests/$id")
            Result.failure(e)
        }
    }

    suspend fun deleteTest(center: TutoringCenter, testId: String): Result<Unit> {
        return try {
            PortalApi.postAuthorized(
                "/api/center/tests/delete-admin",
                JSONObject().put("centerId", center.id).put("testId", testId)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.DELETE, "assessment_tests/$testId")
            Result.failure(e)
        }
    }

    suspend fun submitTestAttempt(
        center: TutoringCenter,
        attemptKey: String,
        test: AssessmentTest,
        student: StudentRecord,
        mode: TestMode,
        answers: List<String>,
        uncertainQuestions: List<Int>,
        raschTheta: Double,
        raschSe: Double
    ): Result<TestAttempt> {
        val safeKey = attemptKey.replace(Regex("[^a-zA-Z0-9_-]"), "").ifBlank {
            UUID.randomUUID().toString().replace("-", "").take(24)
        }
        return try {
            val sortedQuestions = test.questions.sortedBy { it.index }
            var correctCount = 0
            val wrongIndices = mutableListOf<Long>()
            sortedQuestions.forEachIndexed { idx, q ->
                val given = answers.getOrNull(idx).orEmpty()
                if (q.isAnswerCorrect(given)) {
                    correctCount++
                } else {
                    wrongIndices += q.index
                }
            }
            val total = sortedQuestions.size.coerceAtLeast(1)
            val wrongCount = total - correctCount
            val pct = (correctCount.toDouble() / total.toDouble()) * 100.0
            val nowEpoch = nowEpochSec()
            val uid = center.ownerUid.ifBlank { "admin_${center.id}" }

            PortalApi.postAuthorized(
                "/api/center/attempts/save-admin",
                JSONObject()
                    .put("centerId", center.id)
                    .put("attemptKey", safeKey)
                    .put("testId", test.id)
                    .put("studentId", student.id)
                    .put("mode", mode.name)
                    .put("answers", JSONArray(answers))
                    .put("correctCount", correctCount)
                    .put("wrongCount", wrongCount)
                    .put("percentage", pct)
                    .put("wrongQuestions", JSONArray(wrongIndices))
                    .put("uncertainQuestions", JSONArray(uncertainQuestions))
                    .put("raschTheta", raschTheta)
                    .put("raschSe", raschSe)
            )
            notifyCenterUpdated(center.id)

            Result.success(
                TestAttempt(
                    id = safeKey,
                    ownerUid = center.ownerUid,
                    teacherUid = uid,
                    memberUids = center.memberUids,
                    attemptKey = safeKey,
                    testId = test.id,
                    testTitle = test.title,
                    studentId = student.id,
                    groupId = student.groupId,
                    mode = mode.name,
                    answers = answers,
                    correctCount = correctCount.toLong(),
                    wrongCount = wrongCount.toLong(),
                    percentage = pct,
                    wrongQuestions = wrongIndices,
                    uncertainQuestions = uncertainQuestions.map { it.toLong() },
                    raschTheta = raschTheta,
                    raschSe = raschSe,
                    submittedAtEpoch = nowEpoch
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "test_attempts/$safeKey")
            Result.failure(e)
        }
    }

    suspend fun recordPayment(
        center: TutoringCenter,
        student: StudentRecord,
        monthKey: String,
        paidAmount: Double,
        alreadyPaidThisMonth: Double,
        paymentDate: String,
        paymentType: PaymentType,
        note: String
    ): Result<Unit> {
        val id = UUID.randomUUID().toString().replace("-", "").take(20)
        return try {
            val discountAmount = student.monthlyFee * (student.discountPercent.coerceIn(0.0, 100.0) / 100.0)
            val netFee = (student.monthlyFee - discountAmount).coerceAtLeast(0.0)
            val newDebt = (netFee - (alreadyPaidThisMonth + paidAmount)).coerceAtLeast(0.0)
            val now = nowEpochSec()
            val uid = center.ownerUid.ifBlank { "admin_${center.id}" }

            PortalApi.postAuthorized(
                "/api/center/payments/record-admin",
                JSONObject()
                    .put("centerId", center.id)
                    .put("studentId", student.id)
                    .put("studentName", student.fullName)
                    .put("monthKey", monthKey)
                    .put("monthlyFee", student.monthlyFee)
                    .put("discountAmount", discountAmount)
                    .put("paidAmount", paidAmount.coerceAtLeast(0.0))
                    .put("debtAmount", newDebt)
                    .put("paymentDate", paymentDate)
                    .put("paymentType", paymentType.name)
                    .put("note", note.trim().take(300))
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "payment_records/$id")
            Result.failure(e)
        }
    }

    suspend fun createNotification(
        center: TutoringCenter,
        studentId: String,
        studentName: String,
        type: NotificationType,
        title: String,
        message: String,
        sentTelegram: Boolean
    ): Result<Unit> {
        val id = UUID.randomUUID().toString().replace("-", "").take(20)
        return try {
            val now = nowEpochSec()
            val uid = center.ownerUid.ifBlank { "admin_${center.id}" }
            PortalApi.postAuthorized(
                "/api/center/notifications/create",
                JSONObject()
                    .put("centerId", center.id)
                    .put("studentId", studentId)
                    .put("studentName", studentName.take(120))
                    .put("type", type.name)
                    .put("title", title.trim().take(160))
                    .put("message", message.trim().take(800))
                    .put("sentTelegram", sentTelegram)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "notification_records/$id")
            Result.failure(e)
        }
    }

    /** Jurnalda qo'lda kiritilgan test foizi (ustoz yoki admin). */
    suspend fun saveManualTestScore(
        center: TutoringCenter,
        studentId: String,
        date: String,
        title: String,
        percentage: Int
    ): Result<Unit> {
        return try {
            PortalApi.postAuthorized(
                "/api/center/journal/test-score",
                JSONObject()
                    .put("centerId", center.id)
                    .put("studentId", studentId)
                    .put("date", date)
                    .put("title", title)
                    .put("percentage", percentage.toDouble())
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "test_attempts/$studentId/$date")
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(center: TutoringCenter, notification: NotificationRecord): Result<Unit> {
        return try {
            PortalApi.postAuthorized(
                "/api/center/notifications/read",
                JSONObject().put("centerId", center.id).put("notificationId", notification.id)
            )
            notifyCenterUpdated(center.id)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "notification_records/${notification.id}")
            Result.failure(e)
        }
    }

    /**
     * Ota-ona testlari: server o'quvchi kalitini tekshirib, faqat shu o'quvchiga tegishli
     * ma'lumotni qaytaradi (markaz ID va o'quvchi ID ilovadan yuborilmaydi).
     */
    suspend fun fetchParentPortalTests(portalKey: String): Result<PortalTestsBundle> {
        if (!portalKey.matches(Regex("^[a-f0-9]{64}$"))) {
            return Result.success(PortalTestsBundle())
        }
        return try {
            val res = PortalApi.getWithKey("/api/parent/tests-key", "x-portal-key", portalKey)
            val student = res.optJSONObject("student")?.toStudentRecord()
            val allTests = (res.optJSONArray("tests") ?: org.json.JSONArray()).let { arr ->
                List(arr.length()) { i -> arr.getJSONObject(i).toAssessmentTest() }
            }
            val stuAttempts = (res.optJSONArray("attempts") ?: org.json.JSONArray()).let { arr ->
                List(arr.length()) { i -> arr.getJSONObject(i).toTestAttempt() }
            }
            val eligible = filterPortalEligibleTests(allTests, student)
            val items = eligible.map { test ->
                val latest = stuAttempts.firstOrNull { it.testId == test.id }
                PortalAvailableTest(test = test, latestAttempt = latest)
            }
            Result.success(PortalTestsBundle(student = student, items = items))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.LIST, "portal_tests")
            Result.failure(e)
        }
    }

    /**
     * Ota-ona test topshiradi. Ball va Rasch hisobi serverda hisoblanadi (javoblar ilovaga yuborilmaydi).
     * Server o'quvchining o'z ballarini va ota-ona snapshot'ini yangilaydi.
     */
    suspend fun submitParentPortalTestAttempt(
        portalKey: String,
        test: AssessmentTest,
        answers: List<String>,
        attemptKey: String
    ): Result<TestAttempt> {
        if (!portalKey.matches(Regex("^[a-f0-9]{64}$"))) {
            return Result.failure(IllegalStateException("Ota-ona kabineti topilmadi."))
        }
        return try {
            val reply = PortalApi.postWithKey(
                "/api/parent/submit-test",
                "x-portal-key",
                portalKey,
                JSONObject()
                    .put("testId", test.id)
                    .put("answers", JSONArray(answers))
            )
            val total = reply.optLong("totalCount", 0L)
            val correct = reply.optLong("correctCount", 0L)
            val attempt = TestAttempt(
                testId = test.id,
                testTitle = test.title,
                attemptKey = attemptKey,
                mode = TestMode.ONLAYN.name,
                answers = answers,
                correctCount = correct,
                wrongCount = (total - correct).coerceAtLeast(0L),
                percentage = reply.optDouble("percentage", 0.0),
                raschTheta = reply.optDouble("raschTheta", 0.0),
                submittedAtEpoch = nowEpochSec()
            )
            refreshSignals.tryEmit(portalKey)
            Result.success(attempt)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "parent/submit-test")
            Result.failure(e)
        }
    }

    // --- SUPER ADMIN GLOBAL MANAGEMENT ---


    suspend fun isSuperAdminConfiguredInCloudOrEnv(): Result<Boolean> {
        return try {
            val reply = PortalApi.get("/api/super-admin/status")
            Result.success(reply.optBoolean("configured", false))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun verifyOrClaimSuperAdmin(
        codeInput: String,
        setupNewMasterCode: Boolean = false
    ): Result<String> {
        val clean = PortalCredentialsGenerator.normalizeAdminCode(codeInput)
        if (clean.length < 6) {
            return Result.failure(IllegalArgumentException("Super Admin kaliti kamida 6 ta belgidan iborat bölişi kerak."))
        }
        return try {
            // Kalit serverda tekshiriladi; ilovaga faqat vaqtinchalik token saqlanadi
            val reply = PortalApi.post(
                "/api/super-admin/login",
                JSONObject().put("code", clean).put("setupFirstTime", setupNewMasterCode)
            )
            val token = reply.optString("token").takeIf { it.isNotBlank() }
                ?: return Result.failure(IllegalStateException("Super Admin kirişi amalga oşmadi."))
            PortalApi.superToken = token
            Result.success(token)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchSuperAdminOverview(): Result<Triple<SuperAdminGlobalStats, List<CenterGlobalOverview>, List<GlobalAnnouncement>>> {
        return try {
            val json = PortalApi.superRequest("GET", "/api/super-admin/overview")
            val s = json.optJSONObject("stats") ?: JSONObject()
            val stats = SuperAdminGlobalStats(
                totalCenters = s.optInt("totalCenters"),
                activeCenters = s.optInt("activeCenters"),
                suspendedCenters = s.optInt("suspendedCenters"),
                totalStudents = s.optInt("totalStudents"),
                totalTeachers = s.optInt("totalTeachers"),
                totalAttempts = s.optInt("totalAttempts"),
                totalRevenue = s.optDouble("totalRevenue", 0.0)
            )
            val centersArr = json.optJSONArray("centers") ?: JSONArray()
            val overviews = List(centersArr.length()) { i -> centersArr.getJSONObject(i).toCenterOverviewFromPortal() }
            val annArr = json.optJSONArray("announcements") ?: JSONArray()
            val announcements = List(annArr.length()) { i -> annArr.getJSONObject(i).toGlobalAnnouncement() }
            Result.success(Triple(stats, overviews, announcements))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.LIST, "super_admin/overview")
            Result.failure(e)
        }
    }

    suspend fun createCenterBySuperAdmin(
        centerName: String,
        adminCode: String,
        plan: String = "PRO",
        maxStudents: Long = 500L,
        renderPortalUrl: String = "",
        planId: String = ""
    ): Result<TutoringCenter> {
        val cleanName = centerName.trim().take(120)
        val cleanCode = PortalCredentialsGenerator.normalizeAdminCode(adminCode)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Markaz nomini kiriting."))
        }
        if (!PortalCredentialsGenerator.isValidAdminCode(cleanCode)) {
            return Result.failure(IllegalArgumentException("Admin kodi kamida 6 ta belgidan iborat bölişi kerak."))
        }
        val cleanUrl = renderPortalUrl.trim().take(300)
        if (cleanUrl.isNotEmpty() && !AppUpdateChecker.isSafeHttpsUrl(cleanUrl)) {
            return Result.failure(IllegalArgumentException("Render portal havolasi https:// bilan boshlanishi kerak."))
        }
        val safePlan = plan.uppercase(Locale.US).ifBlank { "PRO" }.take(24)
        val safeQuota = maxStudents.coerceIn(10L, 100_000L)
        return try {
            val reply = PortalApi.superRequest(
                "POST",
                "/api/super-admin/centers",
                JSONObject()
                    .put("name", cleanName)
                    .put("adminCode", cleanCode)
                    .put("plan", safePlan)
                    .apply { if (planId.isNotBlank()) put("planId", planId.trim()) }
                    .put("maxStudents", safeQuota)
                    .put("renderPortalUrl", cleanUrl)
            )
            val centerId = reply.optString("id")
            if (centerId.isBlank()) return Result.failure(IllegalStateException("Markaz yaratilmadi."))
            val now = nowEpochSec()
            Result.success(
                TutoringCenter(
                    id = centerId,
                    ownerUid = "admin_$centerId",
                    name = cleanName,
                    status = "ACTIVE",
                    plan = safePlan,
                    maxStudents = safeQuota,
                    renderPortalUrl = cleanUrl,
                    createdAtEpoch = now,
                    updatedAtEpoch = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "super_admin/centers")
            Result.failure(e)
        }
    }

    suspend fun updateCenterBySuperAdmin(
        centerId: String,
        status: String,
        plan: String,
        maxStudents: Long,
        renderPortalUrl: String,
        latestVersionCode: Long,
        latestVersionName: String,
        updateDownloadUrl: String,
        githubRepo: String,
        planId: String = ""
    ): Result<Unit> {
        val cleanPortalUrl = renderPortalUrl.trim().take(300)
        if (cleanPortalUrl.isNotEmpty() && !AppUpdateChecker.isSafeHttpsUrl(cleanPortalUrl)) {
            return Result.failure(IllegalArgumentException("Render portal havolasi https:// bilan boshlanishi kerak."))
        }
        val cleanUpdateUrl = updateDownloadUrl.trim().take(300)
        if (cleanUpdateUrl.isNotEmpty() && !AppUpdateChecker.isSafeHttpsUrl(cleanUpdateUrl)) {
            return Result.failure(IllegalArgumentException("APK yuklash havolasi https:// bilan boshlanishi kerak."))
        }
        val normalizedRepo = if (githubRepo.isBlank()) "" else AppUpdateChecker.normalizeGithubRepo(githubRepo)
        return try {
            PortalApi.superRequest(
                "PATCH",
                "/api/super-admin/centers/$centerId",
                JSONObject()
                    .put("status", if (status.equals("SUSPENDED", ignoreCase = true)) "SUSPENDED" else "ACTIVE")
                    .put("plan", plan.trim().uppercase(Locale.US).ifBlank { "PRO" }.take(24))
                    .apply { if (planId.isNotBlank()) put("planId", planId.trim()) }
                    .put("maxStudents", maxStudents.coerceIn(10L, 100_000L))
                    .put("renderPortalUrl", cleanPortalUrl)
                    .put("latestVersionCode", latestVersionCode.coerceIn(0L, 1_000_000L))
                    .put("latestVersionName", latestVersionName.trim().take(32))
                    .put("updateDownloadUrl", cleanUpdateUrl)
                    .put("githubRepo", normalizedRepo.take(120))
            )
            notifyCenterUpdated(centerId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "super_admin/centers/$centerId")
            Result.failure(e)
        }
    }

    /** Super Admin: markazga ko'k tasdiqlash belgisini qo'yish yoki olib tashlash. */
    /** Markazni barcha ma'lumotlari bilan birga to'liq o'chiradi. confirmName markaz nomi bilan mos bo'lishi shart. */
    suspend fun deleteCenterBySuperAdmin(centerId: String, confirmName: String): Result<Unit> = runCatching {
        PortalApi.superRequest(
            "DELETE",
            "/api/super-admin/centers/$centerId",
            JSONObject().put("confirmName", confirmName)
        )
        notifyCenterUpdated(centerId)
        Unit
    }

    /** Super Admin: markazni avto tozalashdan himoyalash yoki himoyani olib tashlash. */
    suspend fun setCenterKeepForeverBySuperAdmin(centerId: String, keep: Boolean): Result<Unit> = runCatching {
        PortalApi.superRequest(
            "POST",
            "/api/super-admin/centers/$centerId/keep-forever",
            JSONObject().put("keep", keep)
        )
        notifyCenterUpdated(centerId)
        Unit
    }

    suspend fun setCenterVerifiedBySuperAdmin(centerId: String, verified: Boolean): Result<Unit> {
        return try {
            PortalApi.superRequest(
                "POST",
                "/api/super-admin/centers/$centerId/verify",
                JSONObject().put("verified", verified)
            )
            notifyCenterUpdated(centerId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "super_admin/verify/$centerId")
            Result.failure(e)
        }
    }

    suspend fun resetCenterAdminKeyBySuperAdmin(
        centerId: String,
        centerName: String,
        ownerUid: String,
        newAdminCode: String
    ): Result<Unit> {
        val cleanCode = PortalCredentialsGenerator.normalizeAdminCode(newAdminCode)
        if (!PortalCredentialsGenerator.isValidAdminCode(cleanCode)) {
            return Result.failure(IllegalArgumentException("Yangi Admin kodi kamida 6 ta belgidan iborat bölişi kerak."))
        }
        return try {
            PortalApi.superRequest(
                "POST",
                "/api/super-admin/centers/$centerId/reset-key",
                JSONObject().put("newAdminCode", cleanCode)
            )
            notifyCenterUpdated(centerId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "super_admin/reset_key/$centerId")
            Result.failure(e)
        }
    }

    suspend fun pushGlobalOtaToAllCenters(
        latestVersionCode: Long,
        latestVersionName: String,
        downloadUrl: String,
        updateNotes: String,
        githubRepo: String,
        renderPortalUrl: String
    ): Result<Int> {
        val cleanUpdateUrl = downloadUrl.trim().take(300)
        if (cleanUpdateUrl.isNotEmpty() && !AppUpdateChecker.isSafeHttpsUrl(cleanUpdateUrl)) {
            return Result.failure(IllegalArgumentException("APK havolasi https:// bilan boshlanishi kerak."))
        }
        val cleanRenderUrl = renderPortalUrl.trim().take(300)
        if (cleanRenderUrl.isNotEmpty() && !AppUpdateChecker.isSafeHttpsUrl(cleanRenderUrl)) {
            return Result.failure(IllegalArgumentException("Render portal havolasi https:// bilan boshlanishi kerak."))
        }
        val normalizedRepo = if (githubRepo.isBlank()) "" else AppUpdateChecker.normalizeGithubRepo(githubRepo)
        return try {
            val reply = PortalApi.superRequest(
                "POST",
                "/api/super-admin/ota",
                JSONObject()
                    .put("latestVersionCode", latestVersionCode.coerceIn(0L, 1_000_000L))
                    .put("latestVersionName", latestVersionName.trim().take(32))
                    .put("downloadUrl", cleanUpdateUrl)
                    .put("updateNotes", updateNotes.trim().take(500))
                    .put("githubRepo", normalizedRepo.take(120))
                    .put("renderPortalUrl", cleanRenderUrl)
            )
            refreshSignals.tryEmit(REFRESH_ALL)
            Result.success(reply.optInt("updated", 0).coerceAtLeast(1))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.UPDATE, "super_admin/ota_broadcast")
            Result.failure(e)
        }
    }

    suspend fun publishGlobalAnnouncement(
        title: String,
        message: String,
        targetPlan: String = "ALL",
        alsoNotifyCenters: Boolean = true
    ): Result<Unit> {
        val cleanTitle = title.trim().take(160)
        val cleanMsg = message.trim().take(800)
        if (cleanTitle.isBlank() || cleanMsg.isBlank()) {
            return Result.failure(IllegalArgumentException("Elon sarlavhasi va matnini kiriting."))
        }
        return try {
            PortalApi.superRequest(
                "POST",
                "/api/super-admin/broadcast",
                JSONObject()
                    .put("title", cleanTitle)
                    .put("message", cleanMsg)
                    .put("targetPlan", targetPlan.uppercase(Locale.US).take(24))
                    .put("alsoNotifyCenters", alsoNotifyCenters)
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.CREATE, "global_announcements")
            Result.failure(e)
        }
    }

    suspend fun fetchLatestGlobalAnnouncements(): Result<List<GlobalAnnouncement>> {
        return try {
            val arr = PortalApi.get("/api/announcements/latest").optJSONArray("rows") ?: JSONArray()
            Result.success(List(arr.length()) { i -> arr.getJSONObject(i).toGlobalAnnouncement() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logNeonError(e, NeonOperationType.LIST, "global_announcements")
            Result.failure(e)
        }
    }
    companion object {
        private const val POLL_INTERVAL_MS = 30_000L
        const val REFRESH_ALL = "__refresh_all__"

        fun filterPortalEligibleTests(
            allTests: List<AssessmentTest>,
            student: StudentRecord?
        ): List<AssessmentTest> {
            val nonEmptyTests = allTests.filter { it.questions.isNotEmpty() || it.questionCount > 0L }
            if (student == null) return nonEmptyTests
            return nonEmptyTests.filter { test ->
                test.groupId.isBlank() ||
                    test.groupId.equals("ALL", ignoreCase = true) ||
                    test.groupId == student.groupId
            }
        }
    }
}

private fun JSONObject.toTutoringCenter() = TutoringCenter(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    name = colStr("name", "Ta'lim Nazorati Markazi"),
    memberUids = colStringList("member_uids"),
    adminUids = colStringList("admin_uids"),
    adminCodeHash = colStr("admin_code_hash"),
    lastAdminKey = colStr("last_admin_key"),
    testWeight = colLong("test_weight", 50L),
    attendanceWeight = colLong("attendance_weight", 25L),
    homeworkWeight = colLong("homework_weight", 25L),
    parentPortalEnabled = colBool("parent_portal_enabled", true),
    lastInviteKey = colStr("last_invite_key"),
    latestAppVersionCode = colLong("latest_app_version_code", 0L),
    latestAppVersionName = colStr("latest_app_version_name"),
    updateDownloadUrl = colStr("update_download_url"),
    updateNotes = colStr("update_notes"),
    githubUpdateRepo = colStr("github_update_repo"),
    status = colStr("status", "ACTIVE"),
    plan = colStr("plan", "PRO"),
    maxStudents = colLong("max_students", 500L),
    renderPortalUrl = colStr("render_portal_url"),
    paymentDueDay = colLong("payment_due_day", 10L),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toCenterOverviewFromPortal(): CenterGlobalOverview {
    val c = optJSONObject("center") ?: JSONObject()
    return CenterGlobalOverview(
        center = TutoringCenter(
            id = c.optString("id"),
            ownerUid = c.optString("ownerUid"),
            name = c.optString("name", "Ta'lim Nazorati Markazi"),
            status = c.optString("status", "ACTIVE"),
            plan = c.optString("plan", "PRO"),
            planId = c.optString("planId", ""),
            maxStudents = c.optLong("maxStudents", 500L),
            renderPortalUrl = c.optString("renderPortalUrl"),
            latestAppVersionCode = c.optLong("latestAppVersionCode", 0L),
            latestAppVersionName = c.optString("latestAppVersionName"),
            updateDownloadUrl = c.optString("updateDownloadUrl"),
            githubUpdateRepo = c.optString("githubUpdateRepo"),
            createdAtEpoch = c.optLong("createdAtEpoch", 0L)
        ),
        studentCount = optInt("studentCount"),
        teacherCount = optInt("teacherCount"),
        groupCount = optInt("groupCount"),
        attemptCount = optInt("attemptCount"),
        collectedRevenue = optDouble("collectedRevenue", 0.0),
        verified = c.optBoolean("verified", false),
        keepForever = c.optBoolean("keepForever", false)
    )
}

private fun JSONObject.toGlobalAnnouncement() = GlobalAnnouncement(
    id = colStr("id"),
    title = UzLatin.toNew(colStr("title")),
    message = UzLatin.toNew(colStr("message")),
    targetPlan = colStr("target_plan", "ALL"),
    createdAtEpoch = colLong("created_at_epoch", 0L)
)

private fun JSONObject.toTeacherRecord() = TeacherRecord(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    fullName = UzLatin.toNew(colStr("full_name")),
    email = colStr("email"),
    phone = colStr("phone"),
    subject = colStr("subject"),
    active = colBool("active", true),
    portalLogin = colStr("portal_login"),
    portalCode = colStr("portal_code"),
    inviteKey = colStr("invite_key"),
    lastInviteKey = colStr("last_invite_key"),
    assignedGroupIds = colStringList("assigned_group_ids"),
    canManageStudents = colBool("can_manage_students", true),
    canManageTests = colBool("can_manage_tests", true),
    canManagePayments = colBool("can_manage_payments", false),
    salaryPercent = colDouble("salary_percent", 40.0),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toStudyGroup() = StudyGroup(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    name = colStr("name"),
    subject = colStr("subject"),
    teacherName = colStr("teacher_name"),
    scheduleDays = colStr("schedule_days"),
    lessonTime = colStr("lesson_time"),
    assignedTeacherId = colStr("assigned_teacher_id"),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toStudentRecord() = StudentRecord(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    fullName = UzLatin.toNew(colStr("full_name")),
    phone = colStr("phone"),
    parentPhone = colStr("parent_phone"),
    groupId = colStr("group_id"),
    groupName = colStr("group_name"),
    subject = colStr("subject"),
    enrolledDate = colStr("enrolled_date"),
    monthlyFee = colDouble("monthly_fee", 0.0),
    discountPercent = colDouble("discount_percent", 0.0),
    portalLogin = colStr("portal_login"),
    portalCode = colStr("portal_code"),
    portalKey = colStr("portal_key"),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L),
    avatar = colStr("avatar")
)

private fun JSONObject.toAttendanceRecord() = AttendanceRecord(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    studentId = colStr("student_id"),
    groupId = colStr("group_id"),
    date = colStr("date"),
    monthKey = colStr("month_key"),
    status = colStr("status", AttendanceStatus.KELDI.name),
    note = colStr("note"),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toHomeworkRecord() = HomeworkRecord(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    studentId = colStr("student_id"),
    groupId = colStr("group_id"),
    assignedDate = colStr("assigned_date"),
    title = UzLatin.toNew(colStr("title")),
    content = colStr("content"),
    completionStatus = colStr("completion_status", HomeworkStatus.BAJARILDI.name),
    readinessScore = colLong("readiness_score", 100L),
    teacherComment = colStr("teacher_comment"),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toAssessmentTest(): AssessmentTest {
    val qArr = colJsonArray("questions_json")
    val questions = buildList(qArr.length()) {
        for (i in 0 until qArr.length()) {
            val obj = qArr.optJSONObject(i) ?: continue
            add(
                TestQuestion(
                    index = obj.colLong("index", (i + 1).toLong()),
                    text = obj.colStr("text"),
                    optionA = obj.colStr("optionA"),
                    optionB = obj.colStr("optionB"),
                    optionC = obj.colStr("optionC"),
                    optionD = obj.colStr("optionD"),
                    optionE = obj.colStr("optionE"),
                    correctOption = obj.colStr("correctOption", "A"),
                    anchorId = obj.colStr("anchorId"),
                    type = obj.colStr("type", QuestionType.YOPIQ.name),
                    points = obj.colDouble("points", 1.0)
                )
            )
        }
    }
    return AssessmentTest(
        id = colStr("id"),
        ownerUid = colStr("owner_uid"),
        teacherUid = colStr("teacher_uid"),
        memberUids = colStringList("member_uids"),
        title = UzLatin.toNew(colStr("title")),
        subject = colStr("subject"),
        groupId = colStr("group_id"),
        durationMinutes = colLong("duration_minutes", 30L),
        questionCount = colLong("question_count", questions.size.toLong()),
        questions = questions,
        anchorCalibrated = colBool("anchor_calibrated", false),
        availabilityMode = colStr("availability_mode", TestAvailabilityMode.DOIMIY.name)
            .ifBlank { TestAvailabilityMode.DOIMIY.name },
        windowStartEpoch = colLong("window_start_epoch", 0L),
        windowEndEpoch = colLong("window_end_epoch", 0L),
        assignedStudentIds = colStringList("assigned_student_ids_json"),
        version = colLong("version", 1L),
        createdAtEpoch = colLong("created_at_epoch", 0L),
        updatedAtEpoch = colLong("updated_at_epoch", 0L)
    )
}

private fun JSONObject.toTestAttempt() = TestAttempt(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    attemptKey = colStr("attempt_key"),
    testId = colStr("test_id"),
    testTitle = colStr("test_title"),
    studentId = colStr("student_id"),
    groupId = colStr("group_id"),
    mode = colStr("mode", TestMode.ONLAYN.name),
    answers = colStringList("answers_json"),
    correctCount = colLong("correct_count", 0L),
    wrongCount = colLong("wrong_count", 0L),
    percentage = colDouble("percentage", 0.0),
    wrongQuestions = colLongList("wrong_questions_json"),
    uncertainQuestions = colLongList("uncertain_questions_json"),
    raschTheta = colDouble("rasch_theta", 0.0),
    raschSe = colDouble("rasch_se", 0.0),
    submittedAtEpoch = colLong("submitted_at_epoch", 0L),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toPaymentRecord() = PaymentRecord(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    studentId = colStr("student_id"),
    studentName = colStr("student_name"),
    monthKey = colStr("month_key"),
    monthlyFee = colDouble("monthly_fee", 0.0),
    discountAmount = colDouble("discount_amount", 0.0),
    paidAmount = colDouble("paid_amount", 0.0),
    debtAmount = colDouble("debt_amount", 0.0),
    paymentDate = colStr("payment_date"),
    paymentType = colStr("payment_type", PaymentType.TOLIQ.name),
    note = colStr("note"),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toNotificationRecord() = NotificationRecord(
    id = colStr("id"),
    ownerUid = colStr("owner_uid"),
    teacherUid = colStr("teacher_uid"),
    memberUids = colStringList("member_uids"),
    studentId = colStr("student_id"),
    studentName = colStr("student_name"),
    type = colStr("type", NotificationType.TEST.name),
    title = UzLatin.toNew(colStr("title")),
    message = UzLatin.toNew(colStr("message")),
    read = colBool("read", false),
    sentTelegram = colBool("sent_telegram", false),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    version = colLong("version", 1L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)

private fun JSONObject.toTeacherInviteFromPortal(): TeacherInvite {
    val members = optJSONArray("memberUids")?.let { arr ->
        List(arr.length()) { i -> arr.optString(i) }
    } ?: emptyList()
    return TeacherInvite(
        id = optString("id"),
        ownerUid = optString("ownerUid"),
        teacherUid = optString("teacherUid"),
        memberUids = members,
        centerId = optString("centerId"),
        centerName = optString("centerName"),
        teacherRecordId = optString("teacherRecordId"),
        fullName = optString("fullName"),
        phone = optString("phone"),
        subject = optString("subject"),
        portalLogin = optString("portalLogin"),
        active = optBoolean("active", true),
        claimedUid = optString("claimedUid"),
        claimedEmail = optString("claimedEmail"),
        canManageStudents = optBoolean("canManageStudents", true),
        canManageTests = optBoolean("canManageTests", true),
        canManagePayments = optBoolean("canManagePayments", false),
        salaryPercent = optDouble("salaryPercent", 40.0),
        version = optLong("version", 1L),
        createdAtEpoch = optLong("createdAtEpoch", 0L),
        updatedAtEpoch = optLong("updatedAtEpoch", 0L)
    )
}

private fun JSONObject.toParentPortalSnapshot() = ParentPortalSnapshot(
    id = colStr("portal_key"),
    centerId = colStr("center_id"),
    centerName = colStr("center_name"),
    studentId = colStr("student_id"),
    studentName = colStr("student_name"),
    groupName = colStr("group_name"),
    subject = colStr("subject"),
    teacherName = colStr("teacher_name"),
    teacherVerified = optBoolean("teacher_verified", false),
    todayDate = colStr("today_date"),
    todayTestPercent = colDouble("today_test_percent", 0.0),
    todayHomeworkScore = colDouble("today_homework_score", 0.0),
    todayAttendanceLabel = colStr("today_attendance_label"),
    todayRating = colDouble("today_rating", 0.0),
    enrolledDate = colStr("enrolled_date"),
    portalLogin = colStr("portal_login"),
    parentPortalEnabled = colBool("parent_portal_enabled", true),
    overallRatingScore = colDouble("overall_rating_score", 0.0),
    averageTestPercent = colDouble("average_test_percent", 0.0),
    attendancePercent = colDouble("attendance_percent", 0.0),
    homeworkCompletionPercent = colDouble("homework_completion_percent", 0.0),
    averageReadinessScore = colDouble("average_readiness_score", 0.0),
    raschTheta = colDouble("rasch_theta", 0.0),
    hasRaschTheta = colBool("has_rasch_theta", false),
    raschLevelUz = colStr("rasch_level_uz"),
    presentCount = colLong("present_count", 0L),
    absentCount = colLong("absent_count", 0L),
    lateCount = colLong("late_count", 0L),
    excusedCount = colLong("excused_count", 0L),
    currentMonthDue = colDouble("current_month_due", 0.0),
    currentMonthPaid = colDouble("current_month_paid", 0.0),
    currentMonthDebt = colDouble("current_month_debt", 0.0),
    testScoresHistory = colDoubleList("test_scores_history_json"),
    recentTestsJson = colStr("recent_tests_json", "[]"),
    recentAttendanceJson = colStr("recent_attendance_json", "[]"),
    recentHomeworkJson = colStr("recent_homework_json", "[]"),
    recentPaymentsJson = colStr("recent_payments_json", "[]"),
    recentAlertsJson = colStr("recent_alerts_json", "[]"),
    groupRank = colLong("group_rank", 0L),
    groupSize = colLong("group_size", 0L),
    groupTopJson = colStr("group_top_json", "[]"),
    centerRank = colLong("center_rank", 0L),
    centerSize = colLong("center_size", 0L),
    centerTopJson = colStr("center_top_json", "[]"),
    version = colLong("version", 1L),
    createdAtEpoch = colLong("created_at_epoch", 0L),
    updatedAtEpoch = colLong("updated_at_epoch", 0L)
)
