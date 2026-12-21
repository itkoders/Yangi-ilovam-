package com.example.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Ilova batareya cheklovidan chiqarilmagan bo'lsa, bir necha marta so'raydi.
 * Shunda bildirishnomalar ilova yopiq bo'lganda ham tizim tomonidan to'xtatilmaydi.
 */
@Composable
fun BatteryOptimizationGate() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("battery_prompt", Context.MODE_PRIVATE) }
    var show by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val asked = prefs.getInt("asked", 0)
        if (!pm.isIgnoringBatteryOptimizations(context.packageName) && asked < 5) {
            prefs.edit().putInt("asked", asked + 1).apply()
            show = true
        }
    }

    if (show) {
        AlertDialog(
            onDismissRequest = { show = false },
            title = { Text("Fonda ishlash") },
            text = {
                Text(
                    "Bildirishnomalar ilova yopiq bo'lganda ham kelishi uchun batareya cheklovini o'chiring. " +
                        "Keyingi oynada \"Ruxsat berish\" ni tanlang."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    show = false
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }) { Text("Ruxsat berish") }
            },
            dismissButton = {
                TextButton(onClick = { show = false }) { Text("Keyinroq") }
            }
        )
    }
}
