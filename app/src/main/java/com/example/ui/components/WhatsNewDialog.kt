package com.example.ui.components

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.local.PreferencesStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Har bir yangi versiya chiqqanda shu ro'yxatni yangilang.
 * Oyna foydalanuvchiga bir marta ko'rsatiladi.
 */
private val WHATS_NEW_NOTES: List<String> = listOf(
    "Yangilanish fayli ilova yopiq bo‘lsa ham davom etadi; yuklanish tepadagi bildirishnomada MB bo‘yicha ko‘rsatiladi.",
    "PIN-kod ekrani yangilandi: 3D belgilar va qulay tugmalar.",
    "Asosiy ekranlardagi matnlar yangi o‘zbek lotin alifbosiga o‘tkazildi.",
    "Sozlamalar tugmasi 3D belgi bilan almashtirildi.",
    "HTML testlar natijasi kabinetga avtomatik yoziladi (KPD kodi bilan).",
    "Matnlar kattalashtirildi, pastki menyu yorliqlari to‘liq ko‘rinadi.",
    "Test faylini import qilishda xavfsizlik tekshiruvi kuchaytirildi."
)

private fun currentVersionName(context: Context): String = runCatching {
    context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
}.getOrDefault("")

/**
 * Ilova yangilangandan keyin bir marta "Nimalar yangilandi" oynasini ko'rsatadi.
 * Ko'rsatilgan versiya DataStore'da saqlanadi.
 */
@Composable
fun WhatsNewGate() {
    val context = LocalContext.current
    val prefs = remember(context) { PreferencesStore(context.applicationContext) }
    val version = remember(context) { currentVersionName(context) }
    val scope = rememberCoroutineScope()
    var showDialog by remember { mutableStateOf(false) }

    LaunchedEffect(version) {
        if (version.isBlank()) return@LaunchedEffect
        val seen = prefs.whatsNewSeenVersion.first()
        if (seen != version) showDialog = true
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = {
                showDialog = false
                scope.launch { prefs.saveWhatsNewSeenVersion(version) }
            },
            title = { Text("Nimalar yangilandi (v$version)") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    WHATS_NEW_NOTES.forEachIndexed { index, note ->
                        Text("• $note")
                        if (index != WHATS_NEW_NOTES.lastIndex) Spacer(Modifier.height(8.dp))
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("Yaratuvchi: Berdiqulov Quvonchbek", style = MaterialTheme.typography.labelMedium)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showDialog = false
                    scope.launch { prefs.saveWhatsNewSeenVersion(version) }
                }) {
                    Text("Tushunarli")
                }
            }
        )
    }
}
