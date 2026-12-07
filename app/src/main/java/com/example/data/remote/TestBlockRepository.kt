package com.example.data.remote

import android.content.Context
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.net.URLEncoder

/**
 * Test bloklash: test vaqtida ilovadan chiqqan o'quvchi testdan bloklanadi.
 * O'quvchi tomoni x-portal-key bilan, o'qituvchi tomoni chat sarlavhalari bilan ishlaydi.
 */
/**
 * Ilova fonga o'tganda blok avval telefonda sinxron belgilanadi (tarmoq so'rovi uzilsa ham yo'qolmaydi).
 * Serverga muvaffaqiyatli yetgach belgi o'chiriladi. Keyingi ochilishda kutilayotgan bloklar qayta yuboriladi.
 */
object TestBlockPending {
    private const val PREFS = "test_block_pending"

    private fun key(portalKey: String, testId: String) = "${portalKey.take(16)}|$testId"

    fun mark(context: Context, portalKey: String, testId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(key(portalKey, testId), true).commit()
    }

    fun clear(context: Context, portalKey: String, testId: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(key(portalKey, testId)).apply()
    }

    fun pending(context: Context, portalKey: String): List<String> {
        val prefix = "${portalKey.take(16)}|"
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).all.keys
            .filter { it.startsWith(prefix) }
            .map { it.removePrefix(prefix) }
    }
}

object TestBlockRepository {

    data class StudentBlockState(val blocked: Boolean, val reason: String, val message: String)

    data class TeacherBlockItem(
        val id: String,
        val studentName: String,
        val testTitle: String,
        val reason: String,
        val blockedAtEpoch: Long
    )

    suspend fun fetchStudentBlock(portalKey: String, testId: String): Result<StudentBlockState> = try {
        val query = URLEncoder.encode(testId, "UTF-8")
        val j = PortalApi.getWithKey("/api/parent/test-block?testId=$query", "x-portal-key", portalKey)
        Result.success(
            StudentBlockState(
                blocked = j.optBoolean("blocked", false),
                reason = j.optString("reason"),
                message = j.optString("message")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Kutilayotgan (serverga yetmagan) bloklarni yuboradi. Qaytaradi: kamida bitta blok yozildimi. */
    suspend fun flushPending(context: Context, portalKey: String): Boolean {
        var anyBlocked = false
        for (testId in TestBlockPending.pending(context, portalKey)) {
            val res = reportLeftApp(portalKey, testId)
            if (res.isSuccess) {
                TestBlockPending.clear(context, portalKey, testId)
                anyBlocked = true
            }
        }
        return anyBlocked
    }

    /** Ilova fonga o'tganda chaqiriladi. Server blokni yozadi va sababini qaytaradi. */
    suspend fun reportLeftApp(portalKey: String, testId: String): Result<StudentBlockState> = try {
        val j = PortalApi.postWithKey(
            "/api/parent/test-violation",
            "x-portal-key",
            portalKey,
            JSONObject().put("testId", testId)
        )
        Result.success(
            StudentBlockState(
                blocked = true,
                reason = j.optString("reason"),
                message = j.optString("message")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** O'qituvchi (va admin) ko'radi: faol bloklar ro'yxati, sababi bilan. */
    suspend fun fetchBlocks(identity: ChatIdentity): Result<List<TeacherBlockItem>> = try {
        val j = PortalApi.getWithHeaders("/api/chat/test-blocks", identity.headers())
        val arr = j.optJSONArray("blocks")
        val items = if (arr == null) emptyList() else List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            TeacherBlockItem(
                id = o.optString("id"),
                studentName = o.optString("studentName"),
                testTitle = o.optString("testTitle"),
                reason = o.optString("reason"),
                blockedAtEpoch = o.optLong("blockedAtEpoch", 0L)
            )
        }
        Result.success(items)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Faqat o'qituvchi ochadi; server admin urinishini rad etadi. */
    suspend fun unblock(identity: ChatIdentity, blockId: String): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/chat/test-blocks/${URLEncoder.encode(blockId, "UTF-8")}/unblock",
            identity.headers(),
            JSONObject()
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
