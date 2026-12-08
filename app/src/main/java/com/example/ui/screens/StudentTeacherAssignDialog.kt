package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.StudentRecord
import com.example.domain.model.StudyGroup
import com.example.domain.model.TeacherRecord

/**
 * Admin: o'quvchilarni ustozga biriktirish. Eski (biriktirilmagan) o'quvchilar uchun ham ishlaydi.
 * Filtr: hammasi / biriktirilmagan / ustoz. Guruh bo'yicha tez tanlash bor.
 */
@Composable
fun StudentTeacherAssignDialog(
    students: List<StudentRecord>,
    teachers: List<TeacherRecord>,
    groups: List<StudyGroup>,
    adminUid: String,
    onDismiss: () -> Unit,
    onAssign: (List<String>, String) -> Unit
) {
    val activeTeachers = teachers.filter { it.active }
    var filter by remember { mutableStateOf("ALL") }
    var query by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var targetUid by remember { mutableStateOf(activeTeachers.firstOrNull()?.teacherUid ?: adminUid) }

    fun isAdminUid(uid: String) = uid.isBlank() || uid == adminUid || uid.startsWith("admin_")
    fun isUnassigned(s: StudentRecord) = isAdminUid(s.teacherUid)
    fun teacherLabel(uid: String): String =
        if (isAdminUid(uid)) "Admin (o'zim)" else activeTeachers.firstOrNull { it.teacherUid == uid }?.fullName ?: "Noma'lum ustoz"

    val unassignedCount = students.count(::isUnassigned)
    val visible = students.filter { s ->
        val byFilter = when (filter) {
            "ALL" -> true
            "UNASSIGNED" -> isUnassigned(s)
            else -> s.teacherUid == filter
        }
        byFilter && (query.isBlank() || s.fullName.contains(query.trim(), ignoreCase = true))
    }
    val selectedGroupIds = students.filter { it.id in selected }.map { it.groupId }.toSet()
    val groupTeacherDiffers = selectedGroupIds.any { gid ->
        val g = groups.firstOrNull { it.id == gid }
        g != null && g.teacherUid.isNotBlank() && g.teacherUid != targetUid
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("O'quvchilarni ustozga biriktirish") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Biriktirilmagan: $unassignedCount ta • Jami: ${students.size} ta",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it.take(60) },
                    label = { Text("Qidirish") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = filter == "ALL",
                            onClick = { filter = "ALL" },
                            label = { Text("Hammasi") }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filter == "UNASSIGNED",
                            onClick = { filter = "UNASSIGNED" },
                            label = { Text("Biriktirilmagan ($unassignedCount)") }
                        )
                    }
                    items(activeTeachers, key = { it.teacherUid }) { t ->
                        val count = students.count { it.teacherUid == t.teacherUid }
                        FilterChip(
                            selected = filter == t.teacherUid,
                            onClick = { filter = t.teacherUid },
                            label = { Text("${t.fullName} ($count)") }
                        )
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(groups, key = { it.id }) { g ->
                        val members = students.filter { it.groupId == g.id }
                        AssistChip(
                            onClick = { selected = selected + members.map { it.id } },
                            label = { Text("Guruh: ${g.name} (${members.size})") }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { selected = selected + visible.map { it.id } }, enabled = visible.isNotEmpty()) {
                        Text("Ko'ringanlarni tanlash")
                    }
                    TextButton(onClick = { selected = emptySet() }, enabled = selected.isNotEmpty()) {
                        Text("Tozalash")
                    }
                }
                Box(modifier = Modifier.fillMaxWidth().height(230.dp)) {
                    LazyColumn {
                        items(visible, key = { it.id }) { s ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = s.id in selected,
                                    onCheckedChange = { on ->
                                        selected = if (on) selected + s.id else selected - s.id
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(s.fullName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "${s.groupName.ifBlank { "Guruhsiz" }} • hozir: ${teacherLabel(s.teacherUid)}",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Text("Ustozni tanlang:", style = MaterialTheme.typography.labelLarge)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = targetUid == adminUid, onClick = { targetUid = adminUid })
                    Text("Admin (o'zim)")
                }
                activeTeachers.forEach { t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = targetUid == t.teacherUid, onClick = { targetUid = t.teacherUid })
                        Text(t.fullName)
                    }
                }
                Text("Tanlandi: ${selected.size} ta", style = MaterialTheme.typography.bodySmall)
                if (groupTeacherDiffers) {
                    Text(
                        "Eslatma: tanlangan o'quvchilarning guruhi boshqa ustozga tegishli. Guruh o'zgarganda ustoz yana guruh ustoziga o'tishi mumkin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = selected.isNotEmpty(),
                onClick = { onAssign(selected.toList(), targetUid) }
            ) { Text("Biriktirish (${selected.size})") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Yopish") } }
    )
}
