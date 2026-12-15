package com.example.data.remote

import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** Mavjud testni boshqa sinfga (guruhga) biriktirish. groupId bo'sh bo'lsa barcha guruhlar uchun. */
object TestGroupRepository {
    suspend fun assign(identity: ChatIdentity, testId: String, groupId: String): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/center/tests/assign-group",
            identity.headers(),
            JSONObject().put("testId", testId).put("groupId", groupId)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Testni alohida o'quvchilarga tayinlash. Bo'sh ro'yxat tayinlashni olib tashlaydi (sinf/hammaga qaytadi). */
    suspend fun assignStudents(identity: ChatIdentity, testId: String, studentIds: List<String>): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/center/tests/assign-students",
            identity.headers(),
            JSONObject().put("testId", testId).put("studentIds", org.json.JSONArray(studentIds))
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
