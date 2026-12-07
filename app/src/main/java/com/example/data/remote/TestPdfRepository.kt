package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import java.io.File
import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.net.URLEncoder

/** Testga biriktirilgan PDF (savollar varaqi). Yuklash o'qituvchida, ko'rish o'quvchida. */
object TestPdfRepository {

    /** Savollar PDF'i uchun yuqori chegara: Neon bepul limitini tejash uchun. */
    const val MAX_PDF_BYTES = 10L * 1024L * 1024L

    data class PickedPdf(val fileName: String, val dataBase64: String, val sizeBytes: Long)

    data class StoredPdf(val fileName: String, val dataBase64: String)

    /** Tanlangan faylni (content:// uri) o'qib, base64 ko'rinishida qaytaradi. */
    fun readPicked(context: Context, uri: Uri): PickedPdf? {
        val resolver = context.contentResolver
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }.orEmpty().ifBlank { "test.pdf" }
        val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_PDF_BYTES) return null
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

    /** O'qituvchi/admin: test savollari PDF'ini ko'radi. */
    suspend fun fetchForStaff(identity: ChatIdentity, testId: String): Result<StoredPdf> = try {
        val j = PortalApi.getWithHeaders("/api/chat/test-pdf", identity.headers(), mapOf("testId" to testId))
        Result.success(StoredPdf(fileName = j.optString("fileName"), dataBase64 = j.optString("dataBase64")))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    /**
     * O'quvchi: testning PDF'ini oladi. Avval yengil meta so'raladi; agar bu versiya qurilmada
     * saqlangan bo'lsa, tarmoqdan qayta yuklanmaydi (Neon trafigi tejaladi).
     */
    suspend fun fetch(context: Context, portalKey: String, testId: String): Result<StoredPdf> = try {
        val query = URLEncoder.encode(testId, "UTF-8")
        val meta = PortalApi.getWithKey("/api/parent/test-pdf-meta?testId=$query", "x-portal-key", portalKey)
        val uploadedAt = meta.optLong("uploadedAt")
        val fileName = meta.optString("fileName", "test.pdf")
        val dir = File(context.cacheDir, "test_pdfs").apply { mkdirs() }
        val cached = File(dir, "${testId.filter { it.isLetterOrDigit() }}_$uploadedAt.pdf")
        if (cached.exists() && cached.length() > 0L) {
            val bytes = cached.readBytes()
            return Result.success(StoredPdf(fileName, Base64.encodeToString(bytes, Base64.NO_WRAP)))
        }
        val j = PortalApi.getWithKey("/api/parent/test-pdf?testId=$query", "x-portal-key", portalKey)
        val b64 = j.optString("dataBase64")
        val bytes = Base64.decode(b64, Base64.DEFAULT)
        // Eski versiyalarni o'chiramiz, faqat eng so'nggisi qoladi
        dir.listFiles { f -> f.name.startsWith("${testId.filter { it.isLetterOrDigit() }}_") }
            ?.forEach { it.delete() }
        cached.writeBytes(bytes)
        Result.success(StoredPdf(fileName = j.optString("fileName", fileName), dataBase64 = b64))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }
}
