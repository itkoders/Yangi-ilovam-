package com.example.ui.components

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color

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
 * Ruxsat berilmaguncha ilova ichki qismini ko'rsatmaydi.
 * Har ON_RESUME da qayta tekshiriladi.
 */
@Composable
fun BatteryAccessGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(BatteryAccess.isUnrestricted(context)) }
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060C2A))
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Ilovadan foydalanish uchun ruxsat kerak",
            style = MaterialTheme.typography.titleLarge,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Bildirishnomalar ilova yopiq bo'lganda ham kelishi uchun batareya tejash va fon rejimiga ruxsat bering.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = {
            context.startActivity(BatteryAccess.requestIgnoreBatteryIntent(context))
        }) { Text("Batareya ruxsatini berish") }
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            context.startActivity(BatteryAccess.appSettingsIntent(context))
        }) { Text("Ilova sozlamalarini ochish") }
    }
}
