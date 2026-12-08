package com.example.data.remote

import org.json.JSONArray
import org.json.JSONObject

/**
 * Tarif va to'lov (Uzum karta + chek) bilan ishlash.
 * Markaz admini: tarifni ko'radi va chek yuboradi.
 * Super admin: tariflarni, karta ma'lumotini va to'lov so'rovlarini boshqaradi.
 */
object BillingRepository {

    data class Tariff(
        val id: String,
        val name: String,
        val priceUzs: Long,
        val maxStudents: Long,
        val durationDays: Long,
        val features: String,
        val isFree: Boolean,
        val active: Boolean,
        val recommended: Boolean = false
    )

    data class PaymentRequest(
        val id: String,
        val centerId: String,
        val centerName: String,
        val planName: String,
        val amountUzs: Long,
        val reference: String,
        val status: String,
        val hasReceipt: Boolean,
        val createdAt: Long,
        val decidedAt: Long
    )

    data class CenterBilling(
        val plan: String,
        val maxStudents: Long,
        val planExpiresAt: Long,
        val tariffs: List<Tariff>,
        val cardNumber: String,
        val cardHolder: String,
        val requests: List<PaymentRequest>,
        val hasPending: Boolean
    )

    data class SuperBilling(
        val tariffs: List<Tariff>,
        val cardNumber: String,
        val cardHolder: String,
        val requests: List<PaymentRequest>
    )

    private fun parseTariffs(arr: JSONArray?): List<Tariff> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Tariff(
                id = o.optString("id"),
                name = o.optString("name"),
                priceUzs = o.optLong("priceUzs"),
                maxStudents = o.optLong("maxStudents"),
                durationDays = o.optLong("durationDays"),
                features = o.optString("features"),
                isFree = o.optBoolean("isFree"),
                active = o.optBoolean("active", true),
                recommended = o.optBoolean("recommended")
            )
        }
    }

    private fun parseRequests(arr: JSONArray?): List<PaymentRequest> {
        if (arr == null) return emptyList()
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            PaymentRequest(
                id = o.optString("id"),
                centerId = o.optString("centerId"),
                centerName = o.optString("centerName"),
                planName = o.optString("planName"),
                amountUzs = o.optLong("amountUzs"),
                reference = o.optString("reference"),
                status = o.optString("status"),
                hasReceipt = o.optBoolean("hasReceipt"),
                createdAt = o.optLong("createdAt"),
                decidedAt = o.optLong("decidedAt")
            )
        }
    }

    suspend fun fetchCenter(identity: ChatIdentity): Result<CenterBilling> = runCatching {
        val o = PortalApi.getWithHeaders("/api/center/billing", identity.headers())
        CenterBilling(
            plan = o.optString("plan"),
            maxStudents = o.optLong("maxStudents"),
            planExpiresAt = o.optLong("planExpiresAt"),
            tariffs = parseTariffs(o.optJSONArray("tariffs")),
            cardNumber = o.optJSONObject("card")?.optString("number").orEmpty(),
            cardHolder = o.optJSONObject("card")?.optString("holder").orEmpty(),
            requests = parseRequests(o.optJSONArray("requests")),
            hasPending = o.optBoolean("hasPending")
        )
    }

    suspend fun submitRequest(
        identity: ChatIdentity,
        planId: String,
        reference: String,
        receiptDataUrl: String
    ): Result<Unit> = runCatching {
        val body = JSONObject()
            .put("planId", planId)
            .put("reference", reference.trim().take(120))
            .put("receiptDataUrl", receiptDataUrl)
        PortalApi.postWithHeaders("/api/center/billing/request", identity.headers(), body)
        Unit
    }

    suspend fun fetchSuper(): Result<SuperBilling> = runCatching {
        val o = PortalApi.superRequest("GET", "/api/super-admin/billing")
        SuperBilling(
            tariffs = parseTariffs(o.optJSONArray("tariffs")),
            cardNumber = o.optJSONObject("card")?.optString("number").orEmpty(),
            cardHolder = o.optJSONObject("card")?.optString("holder").orEmpty(),
            requests = parseRequests(o.optJSONArray("requests"))
        )
    }

    suspend fun fetchReceipt(requestId: String): Result<String> = runCatching {
        PortalApi.superRequest("GET", "/api/super-admin/billing/requests/$requestId/receipt")
            .optString("receiptDataUrl")
    }

    suspend fun saveTariff(
        id: String?,
        name: String,
        priceUzs: Long,
        maxStudents: Long,
        durationDays: Long,
        features: String,
        isFree: Boolean,
        active: Boolean,
        recommended: Boolean = false
    ): Result<Unit> = runCatching {
        val body = JSONObject()
            .put("id", id.orEmpty())
            .put("name", name.trim().take(40))
            .put("priceUzs", priceUzs)
            .put("maxStudents", maxStudents)
            .put("durationDays", durationDays)
            .put("features", features.trim().take(2000))
            .put("isFree", isFree)
            .put("active", active)
            .put("recommended", recommended)
        PortalApi.superRequest("POST", "/api/super-admin/tariffs", body)
        Unit
    }

    suspend fun deactivateTariff(id: String): Result<Unit> = runCatching {
        PortalApi.superRequest("DELETE", "/api/super-admin/tariffs/$id")
        Unit
    }

    suspend fun saveCard(number: String, holder: String): Result<Unit> = runCatching {
        val body = JSONObject()
            .put("cardNumber", number.filter { it.isDigit() })
            .put("cardHolder", holder.trim().take(80))
        PortalApi.superRequest("PUT", "/api/super-admin/payment-settings", body)
        Unit
    }

    suspend fun decide(requestId: String, approve: Boolean): Result<Unit> = runCatching {
        PortalApi.superRequest(
            "POST",
            "/api/super-admin/payment-requests/$requestId/decide",
            JSONObject().put("approve", approve)
        )
        Unit
    }
}

/** Yangi markaz ro'yxatdan o'tganda bir marta tarif reklamasini ko'rsatish uchun belgi. */
object PlanPromoState {
    @Volatile private var pending = false

    fun markNew() { pending = true }

    /** Belgi bo'lsa true qaytaradi va uni o'chiradi (reklama faqat bir marta chiqadi). */
    fun consume(): Boolean {
        val was = pending
        pending = false
        return was
    }
}
