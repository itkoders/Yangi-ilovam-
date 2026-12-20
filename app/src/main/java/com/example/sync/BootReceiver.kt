package com.example.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Telefon yoqilganda va ilova yangilanganda orqa fon xizmatini qayta ishga tushiradi.
 * Sozlamada o'chirilgan bo'lsa, xizmat o'zi to'xtaydi.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        try {
            BackgroundSyncService.startIfPermitted(context)
        } catch (e: Exception) {
            Log.w("BootReceiver", "Could not restart background sync: ${e.message}")
        }
    }
}
