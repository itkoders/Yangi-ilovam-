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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.remote.GradeColumn
import com.example.data.remote.GradeTable
import com.example.data.remote.GradeTableRepository
import com.example.domain.model.StudentRecord
import kotlinx.coroutines.launch
import java.util.Locale

/** Admin ball jadvali: katakchalarni qo'shish, nomlash, o'chirish va har bir o'quvchiga baho qo'yish. */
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
    val drafts = remember { mutableStateMapOf<String, String>() }

    LaunchedEffect(reloadTick) {
        runCatching { GradeTableRepository.fetch(centerId) }
            .onSuccess { loaded ->
                table = loaded
                if (selectedColumnId == null || loaded.columns.none { it.id == selectedColumnId }) {
                    selectedColumnId = loaded.columns.firstOrNull()?.id
                }
            }
            .onFailure { onMessage(it.message ?: "Ball jadvalini yuklashda xatolik") }
    }

    val selected = table.columns.firstOrNull { it.id == selectedColumnId }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Ball jadvali", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("Yopish") }
                }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(table.columns, key = { it.id }) { column ->
                        FilterChip(
                            selected = column.id == selectedColumnId,
                            onClick = {
                                if (column.id == selectedColumnId) editingColumn = column
                                else {
                                    selectedColumnId = column.id
                                    drafts.clear()
                                }
                            },
                            label = { Text(column.name) }
                        )
                    }
                    item {
                        AssistChip(onClick = { creatingColumn = true }, label = { Text("+ Katakcha") })
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (selected == null) {
                    Text(
                        "Hali katakcha yo'q. \"+ Katakcha\" tugmasi bilan qo'shing.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "Katakcha: ${selected.name}. Baho 0–100 oralig'ida. Bo'sh qoldirilsa, katakcha hisobga olinmaydi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(students, key = { it.id }) { student ->
                            val saved = table.scoreOf(selected.id, student.id)
                            val text = drafts[student.id]
                                ?: saved?.let { String.format(Locale.US, "%.0f", it) }
                                ?: ""
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(student.fullName, modifier = Modifier.weight(1f), maxLines = 1)
                                OutlinedTextField(
                                    value = text,
                                    onValueChange = { v ->
                                        if (v.length <= 5 && v.all { it.isDigit() || it == '.' }) drafts[student.id] = v
                                    },
                                    singleLine = true,
                                    placeholder = { Text("—") },
                                    modifier = Modifier.width(110.dp),
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                        onDone = {
                                            val raw = drafts[student.id].orEmpty().trim()
                                            val value = raw.toDoubleOrNull()
                                            if (raw.isBlank()) {
                                                scope.launch {
                                                    runCatching { GradeTableRepository.saveScore(centerId, selected.id, student.id, null) }
                                                        .onSuccess { drafts.remove(student.id); reloadTick++ }
                                                        .onFailure { onMessage(it.message ?: "Saqlashda xatolik") }
                                                }
                                            } else if (value == null || value < 0.0 || value > 100.0) {
                                                onMessage("Baho 0 dan 100 gacha bo'lishi kerak.")
                                            } else {
                                                scope.launch {
                                                    runCatching { GradeTableRepository.saveScore(centerId, selected.id, student.id, value) }
                                                        .onSuccess { drafts.remove(student.id); reloadTick++ }
                                                        .onFailure { onMessage(it.message ?: "Saqlashda xatolik") }
                                                }
                                            }
                                        }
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
            title = { Text(if (target == null) "Yangi katakcha" else "Katakchani tahrirlash") },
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
                        onMessage("Katakcha nomi bo'sh bo'lmasin.")
                        return@Button
                    }
                    scope.launch {
                        runCatching { GradeTableRepository.saveColumn(centerId, target?.id, clean) }
                            .onSuccess { newId ->
                                // Yangi katakcha qo'shilsa, u darhol ochiladi
                                if (target == null && newId.isNotBlank()) {
                                    selectedColumnId = newId
                                    drafts.clear()
                                }
                                creatingColumn = false
                                editingColumn = null
                                reloadTick++
                            }
                            .onFailure { onMessage(it.message ?: "Saqlashda xatolik") }
                    }
                }) { Text("Saqlash") }
            },
            dismissButton = {
                Row {
                    if (target != null) {
                        OutlinedButton(onClick = {
                            scope.launch {
                                runCatching { GradeTableRepository.deleteColumn(centerId, target.id) }
                                    .onSuccess { editingColumn = null; reloadTick++ }
                                    .onFailure { onMessage(it.message ?: "O'chirishda xatolik") }
                            }
                        }) { Text("O'chirish") }
                        Spacer(Modifier.width(8.dp))
                    }
                    TextButton(onClick = { creatingColumn = false; editingColumn = null }) { Text("Bekor") }
                }
            }
        )
    }
}
