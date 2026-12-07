package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.net.URLEncoder

/** Testga biriktirilgan PDF (savollar varaqi). Yuklash o'qituvchida, ko'rish o'quvchida. */
object TestPdfRepository {

    data class PickedPdf(val fileName: String, val dataBase64: String, val sizeBytes: Long)

    data class StoredPdf(val fileName: String, val dataBase64: String)

    /** Tanlangan faylni (content:// uri) o'qib, base64 ko'rinishida qaytaradi. */
    fun readPicked(context: Context, uri: Uri): PickedPdf? {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }.orEmpty().ifBlank { "test.pdf" }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.isEmpty()) return null
        return PickedPdf(
            fileName = name,
            dataBase64 = Base64.encodeToString(bytes, Base64.NO_WRAP),
            sizeBytes = bytes.size.toLong()
        )
    }

    /** O'qituvchi/admin: testga PDF biriktiradi yoki almashtiradi. */
    suspend fun upload(identity: ChatIdentity, testId: String, fileName: String, dataBase64: String): Result<Unit> = try {
        PortalApi.postWithHeaders(
            "/api/center/tests/pdf",
            identity.headers(),
            JSONObject()
                .put("testId", testId)
                .put("fileName", fileName)
                .put("dataBase64", dataBase64)
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /** O'quvchi: testning PDF'ini oladi. PDF bo'lmasa xato qaytaradi. */
    suspend fun fetch(portalKey: String, testId: String): Result<StoredPdf> = try {
        val query = URLEncoder.encode(testId, "UTF-8")
        val j = PortalApi.getWithKey("/api/parent/test-pdf?testId=$query", "x-portal-key", portalKey)
        Result.success(StoredPdf(fileName = j.optString("fileName"), dataBase64 = j.optString("dataBase64")))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
