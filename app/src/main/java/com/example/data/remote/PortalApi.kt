package com.example.data.remote

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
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
