package com.example.data.remote

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

/** Ball jadvalidagi katakcha (ustun). */
data class GradeColumn(val id: String, val name: String, val order: Int)

/** Jadval: katakchalar va "katakcha|o'quvchi" kaliti bo'yicha baholar. */
data class GradeTable(val columns: List<GradeColumn>, val scores: Map<String, Double>) {
    fun scoreOf(columnId: String, studentId: String): Double? = scores["$columnId|$studentId"]
}

object GradeTableRepository {
    suspend fun fetch(centerId: String): GradeTable {
        val query = "/api/center/grade-table?centerId=" + URLEncoder.encode(centerId, "UTF-8")
        val key = PortalApi.adminKey?.takeIf { it.isNotBlank() }
        val reply = if (key != null) {
            PortalApi.getWithKey(query, "X-Access-Key", key)
        } else {
            val token = PortalApi.bearerToken?.takeIf { it.isNotBlank() }
                ?: throw IOException("Sessiya tugagan. Kirish sahifasidan qayta kiring.")
            PortalApi.getWithKey(query, "Authorization", "Bearer $token")
        }
        val columns = reply.optJSONArray("columns").objects().map {
            GradeColumn(id = it.optString("id"), name = it.optString("name"), order = it.optInt("sort_order"))
        }
        val scores = reply.optJSONArray("scores").objects().associate {
            "${it.optString("column_id")}|${it.optString("student_id")}" to it.optDouble("score")
        }
        return GradeTable(columns, scores)
    }

    /** Saqlangan katakcha ID sini qaytaradi. */
    suspend fun saveColumn(centerId: String, id: String?, name: String): String {
        val reply = PortalApi.postAdmin(
            "/api/center/grade-columns/save",
            JSONObject().put("centerId", centerId).put("id", id ?: "").put("name", name)
        )
        return reply.optString("id")
    }

    suspend fun deleteColumn(centerId: String, id: String) {
        PortalApi.postAdmin("/api/center/grade-columns/delete", JSONObject().put("centerId", centerId).put("id", id))
    }

    /** score null bo'lsa baho o'chiriladi. */
    suspend fun saveScore(centerId: String, columnId: String, studentId: String, score: Double?) {
        PortalApi.postAuthorized(
            "/api/center/grade-scores/save",
            JSONObject()
                .put("centerId", centerId)
                .put("columnId", columnId)
                .put("studentId", studentId)
                .put("score", score ?: JSONObject.NULL)
        )
    }

    private fun JSONArray?.objects(): List<JSONObject> =
        if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
}
