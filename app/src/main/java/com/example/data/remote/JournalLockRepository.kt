package com.example.data.remote

import kotlinx.coroutines.CancellationException
import org.json.JSONObject

/** Baho jadvali muzlatilishi: o'tgan kunlar har kuni 00:00 da qulflanadi. Admin 24 soatga ochadi. */
object JournalLockRepository {

    data class UnlockRequest(
        val id: String,
        val date: String,
        val teacherName: String,
        val reason: String,
        val status: String,
        val createdAtEpoch: Long
    )

    data class HistoryEntry(
        val date: String,
        val action: String,
        val actor: String,
        val reason: String,
        val atEpoch: Long
    )

    data class Snapshot(
        val today: String,
        val nextFreezeAt: Long,
        val canUnlock: Boolean,
        val unlocked: Set<String>,
        val requests: List<UnlockRequest>,
        val history: List<HistoryEntry>
    )

    suspend fun fetch(identity: ChatIdentity): Result<Snapshot> = try {
        val j = PortalApi.getWithHeaders("/api/center/journal/unlocks", identity.headers())
        val unlockRows = j.optJSONArray("unlocks")
        val unlocked = buildSet {
            if (unlockRows != null) for (i in 0 until unlockRows.length()) add(unlockRows.getJSONObject(i).optString("date"))
        }
        val reqRows = j.optJSONArray("requests")
        val requests = buildList {
            if (reqRows != null) for (i in 0 until reqRows.length()) {
                val r = reqRows.getJSONObject(i)
                add(
                    UnlockRequest(
                        id = r.optString("id"),
                        date = r.optString("date"),
                        teacherName = r.optString("teacher_name"),
                        reason = r.optString("reason"),
                        status = r.optString("status"),
                        createdAtEpoch = r.optLong("created_at_epoch")
                    )
                )
            }
        }
        val histRows = j.optJSONArray("history")
        val history = buildList {
            if (histRows != null) for (i in 0 until histRows.length()) {
                val h = histRows.getJSONObject(i)
                add(
                    HistoryEntry(
                        date = h.optString("date"),
                        action = h.optString("action"),
                        actor = h.optString("actor_name"),
                        reason = h.optString("reason"),
                        atEpoch = h.optLong("at_epoch")
                    )
                )
            }
        }
        Result.success(
            Snapshot(
                today = j.optString("today"),
                nextFreezeAt = j.optLong("nextFreezeAt"),
                canUnlock = j.optBoolean("canUnlock"),
                unlocked = unlocked,
                requests = requests,
                history = history
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Admin: kunni 24 soatga ochadi (unlock = true) yoki qayta muzlatadi (unlock = false). */
    suspend fun setUnlocked(identity: ChatIdentity, date: String, unlock: Boolean, reason: String): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/center/journal/unlock",
            identity.headers(),
            JSONObject().put("date", date).put("unlock", unlock).put("reason", reason)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** O'qituvchi: muzlatilgan kunni ochishni so'raydi. */
    suspend fun requestUnlock(identity: ChatIdentity, date: String, reason: String): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/center/journal/unlock-request",
            identity.headers(),
            JSONObject().put("date", date).put("reason", reason)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Admin: o'qituvchi so'rovini tasdiqlaydi yoki rad etadi. */
    suspend fun decideRequest(identity: ChatIdentity, requestId: String, approve: Boolean): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/center/journal/unlock-request/decide",
            identity.headers(),
            JSONObject().put("id", requestId).put("approve", approve)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
