package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** Batareya optimizatsiyasi va fon cheklovi ruxsatini tekshiradi. */
object BatteryAccess {
    fun isUnrestricted(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryOk = pm.isIgnoringBatteryOptimizations(context.packageName)
        var backgroundOk = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val am: ActivityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val restricted: Boolean = am.isBackgroundRestricted
            backgroundOk = !restricted
        }
        return batteryOk && backgroundOk
    }

    fun requestIgnoreBatteryIntent(context: Context): Intent =
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))

    fun appSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
}

/**
 * Ilova kirganda ruxsat so'raydigan oyna chiqadi.
 * Ruxsat berilgach ilova odatdagidek ochiladi va oyna boshqa chiqmaydi.
 * Ruxsat berilmasa, ilovaning ichki qismi ochilmaydi. Har ON_RESUME da qayta tekshiriladi.
 */
@Composable
fun BatteryAccessGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(BatteryAccess.isUnrestricted(context)) }
    // Tizim so'rovini bir marta avtomatik ochamiz (sikl bo'lmasligi uchun)
    var autoAsked by rememberSaveable { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) allowed = BatteryAccess.isUnrestricted(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    if (allowed) {
        content()
        return
    }
    LaunchedEffect(Unit) {
        if (!autoAsked) {
            autoAsked = true
            runCatching { context.startActivity(BatteryAccess.requestIgnoreBatteryIntent(context)) }
        }
    }
    // Fon: ilova ochilmaydi. Oyna yopilmaydi, faqat ruxsat yoki sozlama orqali o'tiladi.
    androidx.compose.foundation.layout.Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFF060C2A))
    )
    AlertDialog(
        onDismissRequest = {},
        title = { Text("Ruxsat kerak") },
        text = {
            Text("Bildirishnomalar ilova yopiq bo'lganda ham kelishi uchun batareya tejash va fon rejimiga ruxsat bering. Ruxsat berilmaguncha ilova ochilmaydi.")
        },
        confirmButton = {
            TextButton(onClick = {
                runCatching { context.startActivity(BatteryAccess.requestIgnoreBatteryIntent(context)) }
            }) { Text("Ruxsat berish") }
        },
        dismissButton = {
            TextButton(onClick = {
                runCatching { context.startActivity(BatteryAccess.appSettingsIntent(context)) }
            }) { Text("Sozlamalar") }
        }
    )
}
