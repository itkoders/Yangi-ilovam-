package com.example.notifications

import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * FCM xizmati. Token o'zgarganda uni saqlaydi; chat ekrani ochilganda serverga yuboriladi.
 * Bildirishnoma ko'rinishi tizim tomonidan (ilova fonda bo'lganda) boshqariladi.
 */
class ChatPushService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        super.onNewToken(token)
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(KEY_TOKEN, token).apply()
        // Ilova yopiq bo'lsa ham serverdagi eski token o'rniga yangisini yuboramiz
        PushIdentityStore.reregister(applicationContext, token)
    }

    companion object {
        const val PREFS = "push_prefs"
        const val KEY_TOKEN = "fcm_token"
    }
}

/** Joriy FCM tokenini qaytaradi (yo'q yoki Firebase ishlamasa null). */
suspend fun currentFcmToken(): String? = suspendCancellableCoroutine { cont ->
    try {
        FirebaseMessaging.getInstance().token
            .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
            .addOnFailureListener { if (cont.isActive) cont.resume(null) }
    } catch (e: Exception) {
        if (cont.isActive) cont.resume(null)
    }
}
