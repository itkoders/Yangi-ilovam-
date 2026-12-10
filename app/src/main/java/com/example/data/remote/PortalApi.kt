package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Render'dagi veb-portal API'siga so'rov yuboruvchi klient.
 * Maxfiy ma'lumotlar (Neon paroli) ilovaga kirmaydi: login va parol tekshiruvi serverda bajariladi.
 */
/** Portal HTTP xatosi: server qaytargan status kodi bilan birga. */
class PortalHttpException(val code: Int, message: String) : IOException(message)

object PortalApi {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val jsonType = "application/json; charset=utf-8".toMediaType()

    private fun baseUrl(): String {
        val raw = BuildConfig.RENDER_PORTAL_URL.trim().trimEnd('/')
        if (raw.isBlank() || raw == "RENDER_PORTAL_URL_DEFAULT_VALUE") {
            throw IOException("Portal manzili sozlanmagan (RENDER_PORTAL_URL).")
        }
        return raw
    }

    /** Faol admin sessiyasining kaliti (saqlangan sessiyadan yoki kirishdan keyin o'rnatiladi). */
    @Volatile
    var adminKey: String? = null

    /** O'qituvchi/admin sessiya tokeni (serverda 12 soat). Dashboard so'rovlari uchun. */
    @Volatile
    var bearerToken: String? = null

    /** Rol bo'yicha markaz ma'lumoti (serverda o'qituvchiga faqat o'z guruhlari). */
    suspend fun getDashboard(): JSONObject {
        val token = bearerToken?.takeIf { it.isNotBlank() }
            ?: throw IOException("Sessiya tugagan. Kirish sahifasidan qayta kiring.")
        return getWithKey("/api/center/dashboard", "Authorization", "Bearer $token")
    }

    /** Markaz jadvalidagi qatorlarni serverdan o'qiydi (faqat admin sessiyasi uchun). */
    suspend fun getCenterRows(table: String, centerId: String): List<JSONObject> = withContext(Dispatchers.IO) {
        val key = adminKey?.takeIf { it.isNotBlank() }
            ?: throw IOException("Sessiya tugagan. Kirish sahifasidan qayta kiring.")
        val url = baseUrl() + "/api/center/read/" + table +
            "?centerId=" + URLEncoder.encode(centerId, "UTF-8")
        val request = Request.Builder()
            .url(url)
            .header("X-Access-Key", key)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful) {
                throw PortalHttpException(
                    response.code,
                    json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                )
            }
            val arr = json.optJSONArray("rows") ?: JSONArray()
            List(arr.length()) { i -> arr.getJSONObject(i) }
        }
    }

    /** Admin sessiyasi bilan yozish so'rovi (X-Access-Key sarlavhasi). */
    /** Admin kaliti yoki o'qituvchi tokeni bilan POST (ball jadvali uchun). */
    suspend fun postAuthorized(path: String, body: JSONObject): JSONObject {
        val key = adminKey?.takeIf { it.isNotBlank() }
        val token = bearerToken?.takeIf { it.isNotBlank() }
        return when {
            key != null -> postAdmin(path, body)
            token != null -> withContext(Dispatchers.IO) {
                val request = Request.Builder()
                    .url(baseUrl() + path)
                    .header("Authorization", "Bearer $token")
                    .post(body.toString().toRequestBody(jsonType))
                    .build()
                client.newCall(request).execute().use { response ->
                    val text = response.body?.string().orEmpty()
                    val json = try { JSONObject(text) } catch (_: Exception) { JSONObject() }
                    if (!response.isSuccessful) {
                        throw PortalHttpException(
                            response.code,
                            json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                        )
                    }
                    json
                }
            }
            else -> throw IOException("Sessiya tugagan. Kirish sahifasidan qayta kiring.")
        }
    }

    suspend fun postAdmin(path: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val key = adminKey?.takeIf { it.isNotBlank() }
            ?: throw IOException("Sessiya tugagan. Kirish sahifasidan qayta kiring.")
        val request = Request.Builder()
            .url(baseUrl() + path)
            .header("X-Access-Key", key)
            .post(body.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful) {
                throw PortalHttpException(
                    response.code,
                    json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                )
            }
            json
        }
    }

    /**
     * Ota-ona kabineti uchun GET: kalit (portal key) sarlavhada yuboriladi.
     * Faqat o'quvchining o'z ma'lumotini qaytaradigan endpointlar uchun ishlatiladi.
     */
    suspend fun getWithKey(path: String, headerName: String, key: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(baseUrl() + path)
            .header(headerName, key)
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful) {
                throw PortalHttpException(
                    response.code,
                    json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                )
            }
            json
        }
    }

    /** Ota-ona kaliti sarlavhada yuboriladigan POST (masalan, test topshirish). */
    suspend fun postWithKey(path: String, headerName: String, key: String, body: JSONObject): JSONObject =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url(baseUrl() + path)
                .header(headerName, key)
                .post(body.toString().toRequestBody(jsonType))
                .build()
            client.newCall(request).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = try {
                    JSONObject(text)
                } catch (_: Exception) {
                    JSONObject()
                }
                if (!response.isSuccessful) {
                    throw PortalHttpException(
                        response.code,
                        json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                    )
                }
                json
            }
        }

    /** Ochiq (kalit talab qilmaydigan) GET so'rovi. */
    suspend fun get(path: String): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(baseUrl() + path).get().build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful) {
                throw PortalHttpException(
                    response.code,
                    json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                )
            }
            json
        }
    }

    /** Chat uchun GET: kerakli sarlavhalar va so'rov parametrlari bilan. */
    suspend fun getWithHeaders(
        path: String,
        headers: Map<String, String>,
        params: Map<String, String> = emptyMap()
    ): JSONObject = withContext(Dispatchers.IO) {
        val url = (baseUrl() + path).toHttpUrl().newBuilder().apply {
            params.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        val builder = Request.Builder().url(url).get()
        headers.forEach { (k, v) -> builder.header(k, v) }
        executeJson(builder.build())
    }

    /** Chat uchun POST: kerakli sarlavhalar bilan. */
    suspend fun postWithHeaders(
        path: String,
        headers: Map<String, String>,
        body: JSONObject
    ): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(baseUrl() + path)
            .post(body.toString().toRequestBody(jsonType))
        headers.forEach { (k, v) -> builder.header(k, v) }
        executeJson(builder.build())
    }

    suspend fun putWithHeaders(
        path: String,
        headers: Map<String, String>,
        body: JSONObject
    ): JSONObject = withContext(Dispatchers.IO) {
        val builder = Request.Builder()
            .url(baseUrl() + path)
            .put(body.toString().toRequestBody(jsonType))
        headers.forEach { (k, v) -> builder.header(k, v) }
        executeJson(builder.build())
    }

    private fun executeJson(request: Request): JSONObject =
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful) {
                throw PortalHttpException(
                    response.code,
                    json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                )
            }
            json
        }

    /** Super Admin sessiya tokeni (serverda 12 soatga beriladi). */
    @Volatile
    var superToken: String? = null

    /** Super Admin so'rovi: Bearer token bilan. Token eskirsa aniq xabar beriladi. */
    suspend fun superRequest(method: String, path: String, body: JSONObject? = null): JSONObject =
        withContext(Dispatchers.IO) {
            val token = superToken?.takeIf { it.isNotBlank() }
                ?: throw IOException("Super Admin sessiyasi tugagan. Qayta kiring.")
            val builder = Request.Builder()
                .url(baseUrl() + path)
                .header("Authorization", "Bearer $token")
            val payload = body?.toString()?.toRequestBody(jsonType)
            when (method) {
                "GET" -> builder.get()
                "POST" -> builder.post(payload ?: "{}".toRequestBody(jsonType))
                "PATCH" -> builder.patch(payload ?: "{}".toRequestBody(jsonType))
                "PUT" -> builder.put(payload ?: "{}".toRequestBody(jsonType))
                "DELETE" -> if (payload != null) builder.delete(payload) else builder.delete()
                else -> throw IllegalArgumentException("Noto'g'ri so'rov turi: $method")
            }
            client.newCall(builder.build()).execute().use { response ->
                val text = response.body?.string().orEmpty()
                val json = try {
                    JSONObject(text)
                } catch (_: Exception) {
                    JSONObject()
                }
                if (response.code == 401) {
                    superToken = null
                    throw PortalHttpException(401, "Super Admin sessiyasi tugagan. Qayta kiring.")
                }
                if (!response.isSuccessful) {
                    throw PortalHttpException(
                        response.code,
                        json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                    )
                }
                json
            }
        }

    suspend fun post(path: String, body: JSONObject): JSONObject = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(baseUrl() + path)
            .post(body.toString().toRequestBody(jsonType))
            .build()
        client.newCall(request).execute().use { response ->
            val text = response.body?.string().orEmpty()
            val json = try {
                JSONObject(text)
            } catch (_: Exception) {
                JSONObject()
            }
            if (!response.isSuccessful) {
                throw PortalHttpException(
                    response.code,
                    json.optString("error").ifBlank { "Portal xatosi: HTTP ${response.code}" }
                )
            }
            json
        }
    }
}
