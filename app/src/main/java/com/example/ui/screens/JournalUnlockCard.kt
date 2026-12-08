package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.components.*
import com.example.ui.theme.PrimaryBlue
import com.example.ui.viewmodel.JournalLockUi
import androidx.compose.ui.Alignment

/** Admin: jurnalni muzdan yechish, o'qituvchi so'rovlari va ochiq kunlar. Sozlamalarda joylashgan. */
@Composable
fun JournalUnlockCard(
    journalLock: JournalLockUi,
    onRefreshJournalLocks: () -> Unit,
    onSetJournalDateUnlocked: (String, Boolean, String) -> Unit,
    onDecideJournalRequest: (String, Boolean) -> Unit,
    onShowMessage: (String) -> Unit
) {
                        LaunchedEffect(Unit) { onRefreshJournalLocks() }
                        var unlockDateText by remember { mutableStateOf("") }
                        CleanCard(modifier = Modifier.fillMaxWidth(), accentGlow = PrimaryBlue) {
                            Text("Jurnalni muzdan yechish", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "Bugun: ${journalLock.today.ifBlank { "—" }} • Keyingi muzlatish: ${
                                    if (journalLock.nextFreezeAt > 0L) java.text.SimpleDateFormat("dd.MM.yyyy HH:mm", java.util.Locale.US)
                                        .apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Tashkent") }
                                        .format(java.util.Date(journalLock.nextFreezeAt * 1000L)) else "—"
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.height(8.dp))
                            if (journalLock.requests.isEmpty()) {
                                Text("Kutilayotgan o'qituvchi so'rovlari yo'q.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                journalLock.requests.forEach { req ->
                                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                                        Text("${req.teacherName} • ${req.date}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(req.reason, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            ModernToolbarButton(
                                                text = "Tasdiqlash",
                                                icon = Icons.Default.Check,
                                                tone = ToolbarButtonTone.PRIMARY,
                                                onClick = { onDecideJournalRequest(req.id, true) }
                                            )
                                            ModernToolbarButton(
                                                text = "Rad etish",
                                                icon = Icons.Default.Close,
                                                tone = ToolbarButtonTone.OUTLINED,
                                                onClick = { onDecideJournalRequest(req.id, false) }
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = unlockDateText,
                                onValueChange = { unlockDateText = it.take(10) },
                                label = { Text("Sana (YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            ModernPrimaryButton(
                                text = "Kunni 24 soatga ochish",
                                onClick = {
                                    val d = unlockDateText.trim()
                                    if (Regex("\\d{4}-\\d{2}-\\d{2}").matches(d)) {
                                        onSetJournalDateUnlocked(d, true, "Admin paneldan ochildi")
                                        unlockDateText = ""
                                    } else {
                                        onShowMessage("Sanani YYYY-MM-DD ko'rinishida kiriting.")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (journalLock.unlocked.isNotEmpty()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Ochiq kunlar:", style = MaterialTheme.typography.labelMedium)
                                journalLock.unlocked.sorted().forEach { d ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(d, style = MaterialTheme.typography.bodyMedium)
                                        ModernToolbarButton(
                                            text = "Qayta muzlatish",
                                            icon = Icons.Default.Lock,
                                            tone = ToolbarButtonTone.OUTLINED,
                                            onClick = { onSetJournalDateUnlocked(d, false, "") }
                                        )
                                    }
                                }
                            }
                        }
}
