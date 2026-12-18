package com.example.data.remote

import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val id: String,
    val channel: String,
    val studentId: String,
    val senderKind: String,
    val senderName: String,
    val body: String,
    val createdAtEpoch: Long,
    val mine: Boolean,
    val kind: String = "TEXT",
    val media: String = "",
    val verified: Boolean = false,
    val senderId: String = ""
)

/** Super Admin ro'yxatidagi bitta foydalanuvchi (admin, ustoz yoki o'quvchi). */
data class SuperChatUser(
    val key: String,
    val kind: String,
    val centerId: String,
    val centerName: String,
    val name: String,
    val last: ChatLast?,
    val verified: Boolean = false,
    val avatar: String = ""
)

/** Xabar yuboruvchining rasmi va ko'k belgisi. */
data class ChatProfile(val avatar: String, val verified: Boolean)

data class ChatStudent(val id: String, val fullName: String)

/** Sinfdosh (o'quvchi) qidiruv natijasi. */
data class ChatClassmate(val id: String, val fullName: String, val bio: String, val avatar: String)

/** O'quvchining o'z profili. */
data class StudentProfile(val fullName: String, val bio: String, val avatar: String)

/** Suhbatdagi oxirgi xabar (ro'yxat uchun). */
data class ChatLast(
    val body: String,
    val senderName: String,
    val mine: Boolean,
    val atEpoch: Long
)

/** Ro'yxatdagi bitta o'quvchi qatori. */
data class ChatStudentRow(val id: String, val fullName: String, val last: ChatLast?, val blocked: Boolean = false, val avatar: String = "", val verified: Boolean = false)

/** Chatlar ro'yxatining to'liq ma'lumoti. */
data class ChatThreads(
    val center: ChatLast?,
    val direct: ChatLast?,
    val students: List<ChatStudentRow>,
    val centerVerified: Boolean = false,
    val directBlocked: Boolean = false,
    val platform: ChatLast? = null,
    val peers: List<ChatPeer> = emptyList()
)

/** O'quvchi-sinfdosh suhbati (ro'yxat uchun). */
data class ChatPeer(val key: String, val studentId: String, val title: String, val last: ChatLast?, val avatar: String = "", val blocked: Boolean = false, val verified: Boolean = false)

/**
 * Kim yozayotgani. Ota-ona: portal kaliti. Admin: admin kaliti (accessKey).
 * Ustoz: ustoz UID'i (teacherUid). Markaz ID'si har doim kerak (ota-ona uchun server kalitdan oladi).
 */
data class ChatIdentity(
    val centerId: String = "",
    val portalKey: String = "",
    val accessKey: String = "",
    val teacherUid: String = "",
    val superToken: String = ""
) {
    val isParent: Boolean get() = portalKey.isNotBlank()

    fun headers(): Map<String, String> =
        if (superToken.isNotBlank()) {
            mapOf("authorization" to "Bearer $superToken", "x-center-id" to centerId)
        } else if (isParent) {
            mapOf("x-portal-key" to portalKey)
        } else if (accessKey.isNotBlank()) {
            mapOf("x-center-id" to centerId, "x-access-key" to accessKey)
        } else {
            // O'qituvchi: x-teacher-uid o'rniga imzolangan ustoz tokeni (serverda UID ga ishonilmaydi)
            mapOf(
                "x-center-id" to centerId,
                "authorization" to "Bearer ${PortalApi.bearerToken.orEmpty()}"
            )
        }
}

object ChatRepository {
    const val CHANNEL_CENTER = "center"
    const val CHANNEL_DIRECT = "direct"
    const val CHANNEL_PLATFORM = "platform"
    const val CHANNEL_PEER = "peer"
    const val MAX_LEN = 1000

    private fun JSONObject.toChatMessage() = ChatMessage(
        id = optString("id"),
        channel = optString("channel"),
        studentId = optString("studentId"),
        senderKind = optString("senderKind"),
        senderName = optString("senderName"),
        body = optString("body"),
        createdAtEpoch = optLong("createdAtEpoch"),
        mine = optBoolean("mine", false),
        kind = optString("kind", "TEXT"),
        media = optString("media"),
        verified = optBoolean("verified", false),
        senderId = optString("senderId")
    )

    /** Xabarlar va (so'ralsa) yuboruvchilar profili (rasm, ko'k belgi). */
    suspend fun fetchThreadMessages(
        identity: ChatIdentity,
        channel: String,
        studentId: String,
        withProfiles: Boolean,
        sinceEpoch: Long = 0L
    ): Result<Pair<List<ChatMessage>, Map<String, ChatProfile>>> = try {
        val query = buildMap {
            put("channel", channel)
            if (studentId.isNotBlank()) put("studentId", studentId)
            if (withProfiles) put("profiles", "1")
            // Faqat sinceEpoch'dan yangi xabarlar: har 2 soniyada butun ro'yxat yuklanmaydi.
            if (sinceEpoch > 0L) put("since", sinceEpoch.toString())
        }
        val reply = PortalApi.getWithHeaders("/api/chat/messages", identity.headers(), query)
        val arr = reply.optJSONArray("messages") ?: JSONArray()
        val messages = List(arr.length()) { i -> arr.getJSONObject(i).toChatMessage() }
        val profilesObj = reply.optJSONObject("profiles")
        val profiles = buildMap {
            profilesObj?.let { po ->
                po.keys().forEach { key ->
                    val o = po.optJSONObject(key) ?: return@forEach
                    put(key, ChatProfile(avatar = o.optString("avatar"), verified = o.optBoolean("verified", false)))
                }
            }
        }
        Result.success(messages to profiles)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Ota-ona: o'chirib qo'yilgan bildirishnoma turlari. */
    suspend fun getPushDisabledKinds(identity: ChatIdentity): Result<Set<String>> = try {
        val json = PortalApi.getWithHeaders("/api/push/preferences", identity.headers())
        val arr = json.optJSONArray("disabled")
        val kinds = arr?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty().toSet()
        Result.success(kinds)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Ota-ona: bitta bildirishnoma turini yoqish/o'chirish. */
    suspend fun setPushPreference(identity: ChatIdentity, kind: String, enabled: Boolean): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/push/preferences",
            identity.headers(),
            JSONObject().put("kind", kind).put("enabled", enabled)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Qurilmaning bildirishnoma (FCM) tokenini serverga saqlaydi. */
    suspend fun registerPushToken(identity: ChatIdentity, token: String): Result<Unit> = try {
        PortalApi.postWithHeaders("/api/push/token", identity.headers(), JSONObject().put("token", token))
        com.example.notifications.PushIdentityStore.remember(identity.headers())
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Super Admin: foydalanuvchiga ko'k belgi qo'yish yoki olib tashlash. */
    suspend fun setUserVerified(token: String, key: String, verified: Boolean): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/super-admin/users/verify",
            mapOf("authorization" to "Bearer $token"),
            JSONObject().put("key", key).put("verified", verified)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun fetchMessages(
        identity: ChatIdentity,
        channel: String,
        studentId: String = ""
    ): Result<List<ChatMessage>> = try {
        val query = buildMap {
            put("channel", channel)
            if (studentId.isNotBlank()) put("studentId", studentId)
        }
        val reply = PortalApi.getWithHeaders("/api/chat/messages", identity.headers(), query)
        val arr = reply.optJSONArray("messages") ?: JSONArray()
        Result.success(List(arr.length()) { i -> arr.getJSONObject(i).toChatMessage() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun send(
        identity: ChatIdentity,
        channel: String,
        studentId: String,
        text: String
    ): Result<ChatMessage> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Xabar bo'sh bo'lmasin."))
        if (clean.length > MAX_LEN) return Result.failure(IllegalArgumentException("Xabar $MAX_LEN belgidan oshmasin."))
        return try {
            val body = JSONObject().put("channel", channel).put("body", clean)
            if (studentId.isNotBlank()) body.put("studentId", studentId)
            val reply = PortalApi.postWithHeaders("/api/chat/messages", identity.headers(), body)
            val msg = reply.optJSONObject("message")
                ?: return Result.failure(IllegalStateException("Xabar yuborilmadi."))
            Result.success(msg.toChatMessage())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchThreads(identity: ChatIdentity): Result<ChatThreads> = try {
        val reply = PortalApi.getWithHeaders("/api/chat/threads", identity.headers())
        fun JSONObject?.toLast(): ChatLast? = if (this == null) null else ChatLast(
            body = optString("body"),
            senderName = optString("senderName"),
            mine = optBoolean("mine", false),
            atEpoch = optLong("at")
        )
        val students = reply.optJSONArray("students") ?: JSONArray()
        Result.success(
            ChatThreads(
                center = reply.optJSONObject("center").toLast(),
                direct = reply.optJSONObject("direct").toLast(),
                students = List(students.length()) { i ->
                    val o = students.getJSONObject(i)
                    ChatStudentRow(
                        id = o.optString("id"),
                        fullName = o.optString("fullName"),
                        last = o.optJSONObject("last").toLast(),
                        blocked = o.optBoolean("blocked", false),
                        avatar = o.optString("avatar"),
                        verified = o.optBoolean("verified", false)
                    )
                },
                centerVerified = reply.optBoolean("centerVerified", false),
                directBlocked = reply.optBoolean("directBlocked", false),
                platform = reply.optJSONObject("platform").toLast(),
                peers = reply.optJSONArray("peers").let { arr ->
                    if (arr == null) emptyList() else List(arr.length()) { i ->
                        val o = arr.getJSONObject(i)
                        ChatPeer(
                            key = o.optString("key"),
                            studentId = o.optString("studentId"),
                            title = o.optString("title"),
                            last = o.optJSONObject("last").toLast(),
                            avatar = o.optString("avatar"),
                            blocked = o.optBoolean("blocked", false),
                            verified = o.optBoolean("verified", false)
                        )
                    }
                }
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Ustoz/admin: o'quvchilar ro'yxati (ustoz uchun faqat o'zining o'quvchilari). */
    suspend fun fetchStudents(identity: ChatIdentity): Result<List<ChatStudent>> = try {
        val reply = PortalApi.getWithHeaders("/api/chat/students", identity.headers())
        val arr = reply.optJSONArray("students") ?: JSONArray()
        Result.success(
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ChatStudent(id = o.optString("id"), fullName = o.optString("fullName"))
            }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Shaxsiy chatni bloklash yoki blokdan chiqarish. Qaytaradi: hozirgi holat (blokda bo'lsa true). */
    suspend fun setBlocked(
        identity: ChatIdentity,
        studentId: String,
        blocked: Boolean,
        channel: String = CHANNEL_DIRECT
    ): Result<Boolean> = try {
        val body = JSONObject().put("channel", channel).put("blocked", blocked)
        if (studentId.isNotBlank()) body.put("studentId", studentId)
        val reply = PortalApi.postWithHeaders("/api/chat/block", identity.headers(), body)
        Result.success(reply.optBoolean("blocked", false))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Ustoz/admin: bitta xabarni o'quvchilarning hammasiga yuboradi. Qaytaradi: yuborilganlar soni. */
    suspend fun broadcast(identity: ChatIdentity, text: String): Result<Int> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Xabar bo'sh bo'lmasin."))
        if (clean.length > MAX_LEN) return Result.failure(IllegalArgumentException("Xabar $MAX_LEN belgidan oshmasin."))
        return try {
            val reply = PortalApi.postWithHeaders(
                "/api/chat/broadcast",
                identity.headers(),
                JSONObject().put("body", clean)
            )
            Result.success(reply.optInt("sent", 0))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** Xabar turi bilan yuborish: GIFT, STICKER (media = kod) yoki VOICE (media = base64 audio). */
    suspend fun sendMedia(
        identity: ChatIdentity,
        channel: String,
        studentId: String,
        kind: String,
        body: String,
        media: String
    ): Result<ChatMessage> {
        return try {
            val json = JSONObject().put("channel", channel).put("kind", kind).put("body", body).put("media", media)
            if (studentId.isNotBlank()) json.put("studentId", studentId)
            val reply = PortalApi.postWithHeaders("/api/chat/messages", identity.headers(), json)
            val msg = reply.optJSONObject("message")
                ?: return Result.failure(IllegalStateException("Xabar yuborilmadi."))
            Result.success(msg.toChatMessage())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /** O'quvchi qidiruvi (sinfdoshlar). Ota-ona kaliti bilan ishlaydi. */
    suspend fun fetchDirectory(identity: ChatIdentity, query: String): Result<List<ChatClassmate>> = try {
        val reply = PortalApi.getWithHeaders(
            "/api/chat/directory",
            identity.headers(),
            mapOf("q" to query.trim())
        )
        val arr = reply.optJSONArray("students") ?: JSONArray()
        Result.success(
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ChatClassmate(
                    id = o.optString("id"),
                    fullName = o.optString("fullName"),
                    bio = o.optString("bio"),
                    avatar = o.optString("avatar")
                )
            }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun fetchOwnProfile(identity: ChatIdentity): Result<StudentProfile> = try {
        val reply = PortalApi.getWithHeaders("/api/student/profile", identity.headers())
        Result.success(
            StudentProfile(
                fullName = reply.optString("fullName"),
                bio = reply.optString("bio"),
                avatar = reply.optString("avatar")
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Bio va (o'zgargan bo'lsa) rasmni saqlaydi. avatar = null bo'lsa rasm o'zgarmaydi. */
    suspend fun saveOwnProfile(identity: ChatIdentity, bio: String, avatar: String?): Result<Unit> = try {
        val json = JSONObject().put("bio", bio.trim())
        if (avatar != null) json.put("avatar", avatar)
        PortalApi.putWithHeaders("/api/student/profile", identity.headers(), json)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Super Admin: barcha foydalanuvchilar ro'yxati (token bilan). */
    suspend fun fetchSuperUsers(token: String): Result<List<SuperChatUser>> = try {
        val reply = PortalApi.getWithHeaders(
            "/api/super-admin/chat/users",
            mapOf("authorization" to "Bearer $token")
        )
        val arr = reply.optJSONArray("users") ?: JSONArray()
        Result.success(
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                val l = o.optJSONObject("last")
                SuperChatUser(
                    key = o.optString("key"),
                    kind = o.optString("kind"),
                    centerId = o.optString("centerId"),
                    centerName = o.optString("centerName"),
                    name = o.optString("name"),
                    last = if (l == null) null else ChatLast(
                        body = l.optString("body"),
                        senderName = "Super Admin",
                        mine = l.optBoolean("mine", false),
                        atEpoch = l.optLong("at")
                    ),
                    verified = o.optBoolean("verified", false),
                    avatar = o.optString("avatar")
                )
            }
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** Super Admin: hammaga bir xil xabar yuboradi. Qaytaradi: yuborilganlar soni. */
    suspend fun broadcastSuper(token: String, text: String): Result<Int> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Xabar bo'sh bo'lmasin."))
        if (clean.length > MAX_LEN) return Result.failure(IllegalArgumentException("Xabar $MAX_LEN belgidan oshmasin."))
        return try {
            val reply = PortalApi.postWithHeaders(
                "/api/super-admin/chat/broadcast",
                mapOf("authorization" to "Bearer $token"),
                JSONObject().put("body", clean)
            )
            Result.success(reply.optInt("sent", 0))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
