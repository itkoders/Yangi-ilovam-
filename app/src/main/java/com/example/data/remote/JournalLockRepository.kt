package com.example.data.remote

import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** Baho jadvali muzlatilishi: o'tgan kunlar har kuni 00:00 da qulflanadi, faqat markaz admini ochadi. */
object JournalLockRepository {

    data class Snapshot(
        val today: String,
        val nextFreezeAt: Long,
        val canUnlock: Boolean,
        val unlocked: Set<String>
    )

    suspend fun fetch(identity: ChatIdentity): Result<Snapshot> = try {
        val j = PortalApi.getWithHeaders("/api/center/journal/unlocks", identity.headers())
        val rows = j.optJSONArray("unlocks")
        val unlocked = buildSet {
            if (rows != null) for (i in 0 until rows.length()) add(rows.getJSONObject(i).optString("date"))
        }
        Result.success(
            Snapshot(
                today = j.optString("today"),
                nextFreezeAt = j.optLong("nextFreezeAt"),
                canUnlock = j.optBoolean("canUnlock"),
                unlocked = unlocked
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Admin: kunni ochadi (unlock = true) yoki qayta muzlatadi (unlock = false). */
    suspend fun setUnlocked(identity: ChatIdentity, date: String, unlock: Boolean): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/center/journal/unlock",
            identity.headers(),
            JSONObject().put("date", date).put("unlock", unlock)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
