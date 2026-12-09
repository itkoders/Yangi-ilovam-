package com.example.notifications

import android.content.Context
import com.example.data.remote.PortalApi
import kotlinx.coroutines.runBlocking
import org.json.JSONObject

/**
 * Oxirgi muvaffaqiyatli token ro'yxatdan o'tkazish kimligini saqlaydi.
 * Ilova yopiq bo'lganda FCM tokeni almashsa, shu kimlik bilan serverga yangi token yuboriladi.
 */
object PushIdentityStore {
    @Volatile
    var appContext: Context? = null

    private const val PREFS = "push_identity"
    private const val KEY = "headers"

    fun remember(headers: Map<String, String>) {
        val ctx = appContext ?: return
        val json = JSONObject()
        headers.forEach { (k, v) -> json.put(k, v) }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.toString()).apply()
    }

    fun reregister(ctx: Context, token: String) {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val headers = json.keys().asSequence().associateWith { json.getString(it) }
        runBlocking {
            runCatching {
                PortalApi.postWithHeaders("/api/push/token", headers, JSONObject().put("token", token))
            }
        }
    }
}
