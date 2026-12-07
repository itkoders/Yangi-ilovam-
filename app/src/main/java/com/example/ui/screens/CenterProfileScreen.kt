package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.TutoringCenter
import com.example.ui.components.CleanCard
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.viewmodel.SessionData

/**
 * Admin uchun pastdagi "Profil" tabi: markaz ma'lumotlari va tarif.
 * Tarif, narx va limitlarni faqat super admin belgilaydi (faqat ko'rsatiladi).
 * Markaz nomi va ota-ona kabineti kaliti admin tomonidan tahrirlanadi.
 */
@Composable
fun CenterProfileScreen(
    data: SessionData,
    onSaveCenter: (name: String, parentPortal: Boolean) -> Unit,
    onSyncAllPortals: () -> Unit
) {
    val center: TutoringCenter = data.center
    var centerName by remember(center.name) { mutableStateOf(center.name) }
    var parentPortal by remember(center.parentPortalEnabled) { mutableStateOf(center.parentPortalEnabled) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Markaz tarifi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                InfoRow("Tarif", center.plan.ifBlank { "—" })
                InfoRow("Holat", center.status.ifBlank { "—" })
                InfoRow("O'quvchi limiti", "${data.students.size} / ${center.maxStudents}")
                InfoRow("O'qituvchilar", "${data.teachers.size} ta")
                InfoRow("Guruhlar", "${data.groups.size} ta")
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Tarif narxi, limiti va muddatini faqat super admin belgilaydi. Tarif o'zgarishi uchun markaz bilan bog'laning.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatusPill(
                    text = center.plan.ifBlank { "PRO" },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary
                )
            }
        }
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Markaz ma'lumotlari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = centerName,
                    onValueChange = { centerName = it },
                    label = { Text("O'quv markazi nomi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ota-ona va o'quvchi kabineti faol", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    Switch(checked = parentPortal, onCheckedChange = { parentPortal = it })
                }
                Spacer(Modifier.height(10.dp))
                ModernPrimaryButton(
                    text = "Markaz ma'lumotlarini saqlash",
                    onClick = { onSaveCenter(centerName, parentPortal) },
                    modifier = Modifier.fillMaxWidth().testTag("center_profile_save_btn")
                )
                Spacer(Modifier.height(8.dp))
                ModernSecondaryButton(
                    text = "Barcha o'quvchi kabinetlarini sinxronlash",
                    icon = Icons.Default.Sync,
                    tonal = true,
                    onClick = onSyncAllPortals
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}
