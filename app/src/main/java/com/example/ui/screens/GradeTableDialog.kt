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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.remote.GradeColumn
import com.example.data.remote.GradeTable
import com.example.data.remote.GradeTableRepository
import com.example.domain.model.StudentRecord
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Admin/ustoz ball jadvali: katakchalarni qo'shish, nomlash, o'chirish va har bir o'quvchiga baho qo'yish. */
@Composable
fun GradeTableDialog(
    centerId: String,
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var table by remember { mutableStateOf(GradeTable(emptyList(), emptyMap())) }
    var selectedColumnId by remember { mutableStateOf<String?>(null) }
    var reloadTick by remember { mutableStateOf(0) }
    var editingColumn by remember { mutableStateOf<GradeColumn?>(null) }
    var creatingColumn by remember { mutableStateOf(false) }
    // Kalit: "katakcha|o'quvchi". Har bir katakcha uchun saqlanmagan qiymatlar alohida turadi.
    val drafts = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(reloadTick) {
        runCatching { GradeTableRepository.fetch(centerId) }
            .onSuccess { loaded ->
                table = loaded
                if (selectedColumnId == null || loaded.columns.none { it.id == selectedColumnId }) {
                    selectedColumnId = loaded.columns.firstOrNull()?.id
                }
            }
            .onFailure { onMessage(it.message ?: "Ball jadvalini yuklaşda xatolik") }
    }

    val selected = table.columns.firstOrNull { it.id == selectedColumnId }

    // Kiritilgan, lekin saqlanmagan bahoni serverga yuboradi. Qiymat o'zgarmagan bo'lsa so'rov yuborilmaydi.
    suspend fun saveDraft(columnId: String, studentId: String) {
        val key = "$columnId|$studentId"
        val draft = drafts[key] ?: return
        val raw = draft.trim()
        val value = if (raw.isBlank()) null else raw.toDoubleOrNull()
        if (raw.isNotBlank() && (value == null || value < 0.0 || value > 100.0)) {
            onMessage("Baho 0 dan 100 gaça bölişi kerak.")
            return
        }
        val saved = table.scoreOf(columnId, studentId)
        val unchanged = (value == null && saved == null) ||
            (value != null && saved != null && abs(saved - value) < 1e-9)
        if (unchanged) {
            drafts.remove(key)
            return
        }
        runCatching { GradeTableRepository.saveScore(centerId, columnId, studentId, value) }
            .onSuccess {
                drafts.remove(key)
                reloadTick++
            }
            .onFailure { onMessage(it.message ?: "Saqlaşda xatolik") }
    }

    suspend fun flushColumn(columnId: String) {
        drafts.keys.filter { it.startsWith("$columnId|") }.forEach { key ->
            saveDraft(columnId, key.substringAfter('|'))
        }
    }

    suspend fun flushAll() {
        drafts.keys.toList().forEach { key ->
            saveDraft(key.substringBefore('|'), key.substringAfter('|'))
        }
    }

    // Oyna yopilishidan oldin barcha kiritilgan baholar saqlanadi
    fun closeDialog() {
        scope.launch {
            flushAll()
            onDismiss()
        }
    }

    Dialog(onDismissRequest = { closeDialog() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ball jadvali", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = { closeDialog() }) { Text("Yopiş") }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(table.columns, key = { it.id }) { column ->
                        FilterChip(
                            selected = column.id == selectedColumnId,
                            onClick = {
                                if (column.id == selectedColumnId) {
                                    editingColumn = column
                                } else {
                                    val previous = selectedColumnId
                                    selectedColumnId = column.id
                                    // Oldingi katakchadagi saqlanmagan baholar yo'qolmasligi uchun saqlanadi
                                    if (previous != null) scope.launch { flushColumn(previous) }
                                }
                            },
                            label = { Text(column.name) }
                        )
                    }
                    item {
                        AssistChip(onClick = { creatingColumn = true }, label = { Text("+ Katakça") })
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (selected == null) {
                    Text(
                        "Hali katakça yöq. \"+ Katakça\" tugmasi bilan qöşing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "Katakça: ${selected.name}. Baho 0–100 oraliğida. Böş qoldirilsa, katakça hisobga olinmaydi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(students, key = { it.id }) { student ->
                            val key = "${selected.id}|${student.id}"
                            val saved = table.scoreOf(selected.id, student.id)
                            val text = drafts[key] ?: saved?.let { formatScore(it) } ?: ""
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(student.fullName, modifier = Modifier.weight(1f), maxLines = 1)
                                OutlinedTextField(
                                    value = text,
                                    onValueChange = { v ->
                                        if (v.length <= 5 && v.all { it.isDigit() || it == '.' }) drafts[key] = v
                                    },
                                    singleLine = true,
                                    placeholder = { Text("—") },
                                    modifier = Modifier
                                        .width(110.dp)
                                        .onFocusChanged { state ->
                                            // Maydondan chiqilganda baho darhol saqlanadi
                                            if (!state.isFocused) scope.launch { saveDraft(selected.id, student.id) }
                                        },
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                        onDone = { scope.launch { saveDraft(selected.id, student.id) } }
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (creatingColumn || editingColumn != null) {
        val target = editingColumn
        var name by remember(target?.id, creatingColumn) { mutableStateOf(target?.name.orEmpty()) }
        AlertDialog(
            onDismissRequest = { creatingColumn = false; editingColumn = null },
            title = { Text(if (target == null) "Yangi katakça" else "Katakçani tahrirlaş") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 60) name = it },
                    singleLine = true,
                    label = { Text("Nomi") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = name.trim()
                    if (clean.isBlank()) {
                        onMessage("Katakça nomi böş bölmasin.")
                        return@Button
                    }
                    scope.launch {
                        runCatching { GradeTableRepository.saveColumn(centerId, target?.id, clean) }
                            .onSuccess { newId ->
                                // Yangi katakcha qo'shilsa, u darhol ochiladi
                                if (target == null && newId.isNotBlank()) {
                                    selectedColumnId = newId
                                }
                                creatingColumn = false
                                editingColumn = null
                                reloadTick++
                            }
                            .onFailure { onMessage(it.message ?: "Saqlaşda xatolik") }
                    }
                }) { Text("Saqlaş") }
            },
            dismissButton = {
                Row {
                    if (target != null) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                runCatching { GradeTableRepository.deleteColumn(centerId, target.id) }
                                    .onSuccess {
                                        drafts.keys.filter { it.startsWith("${target.id}|") }.forEach { drafts.remove(it) }
                                        editingColumn = null
                                        reloadTick++
                                    }
                                    .onFailure { onMessage(it.message ?: "Öçirişda xatolik") }
                            }
                        }) { Text("Öçiriş") }
                        Spacer(Modifier.width(8.dp))
                    }
                    TextButton(onClick = { creatingColumn = false; editingColumn = null }) { Text("Bekor") }
                }
            }
        )
    }
}

/** Butun son bo'lsa nuqtasiz, aks holda kasr qismi bilan (masalan 84.5 "85" emas). */
private fun formatScore(value: Double): String =
    if (value % 1.0 == 0.0) value.toLong().toString() else value.toString()
