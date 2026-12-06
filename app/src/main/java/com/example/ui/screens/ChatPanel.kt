package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.remote.ChatIdentity
import com.example.data.remote.ChatMessage
import com.example.data.remote.ChatRepository
import com.example.data.remote.ChatStudent
import com.example.ui.theme.PrimaryBlue
import com.example.ui.viewmodel.SessionData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

private const val CHAT_POLL_MS = 4000L

/**
 * Chat paneli.
 * - Ota-ona: "Markaz guruhi" (hamma) va "Ustoz bilan" (o'z ustozi/admin bilan).
 * - O'qituvchi/admin: "Markaz guruhi" va "O'quvchilar" (har biri bilan alohida, yoki hammasiga birdaniga).
 * Xabarlar har 4 soniyada yangilanadi.
 */
@Composable
fun ChatPanel(
    identity: ChatIdentity,
    isStaff: Boolean,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableIntStateOf(0) } // 0 = markaz, 1 = shaxsiy
    var students by remember { mutableStateOf<List<ChatStudent>>(emptyList()) }
    var selectedStudent by remember { mutableStateOf<ChatStudent?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    val channel = if (mode == 0) ChatRepository.CHANNEL_CENTER else ChatRepository.CHANNEL_DIRECT
    val studentId = if (isStaff) selectedStudent?.id.orEmpty() else ""
    val showStudentList = isStaff && mode == 1 && selectedStudent == null
    val showThread = !showStudentList

    LaunchedEffect(identity, isStaff) {
        if (isStaff) {
            ChatRepository.fetchStudents(identity)
                .onSuccess { students = it }
                .onFailure { error = it.localizedMessage ?: "O'quvchilarni yuklab bo'lmadi" }
        }
    }

    LaunchedEffect(identity, channel, studentId, showThread) {
        messages = emptyList()
        if (!showThread) return@LaunchedEffect
        while (true) {
            ChatRepository.fetchMessages(identity, channel, studentId)
                .onSuccess {
                    messages = it
                    error = null
                }
                .onFailure { error = it.localizedMessage ?: "Xabarlarni yuklab bo'lmadi" }
            delay(CHAT_POLL_MS)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    fun send() {
        val text = draft
        scope.launch {
            sending = true
            ChatRepository.send(identity, channel, studentId, text)
                .onSuccess { msg ->
                    messages = messages + msg
                    draft = ""
                    error = null
                }
                .onFailure { error = it.localizedMessage ?: "Xabar yuborilmadi" }
            sending = false
        }
    }

    fun broadcast() {
        val text = draft
        scope.launch {
            sending = true
            ChatRepository.broadcast(identity, text)
                .onSuccess { count ->
                    draft = ""
                    error = null
                    info = "$count ta o'quvchiga yuborildi"
                }
                .onFailure { error = it.localizedMessage ?: "Yuborilmadi" }
            sending = false
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = mode == 0,
                onClick = {
                    mode = 0
                    selectedStudent = null
                },
                label = { Text("Markaz guruhi") }
            )
            FilterChip(
                selected = mode == 1,
                onClick = {
                    mode = 1
                    selectedStudent = null
                },
                label = { Text(if (isStaff) "O'quvchilar" else "Ustoz bilan") }
            )
        }
        Spacer(Modifier.height(10.dp))

        if (showStudentList) {
            if (students.isEmpty()) {
                Text(
                    text = "O'quvchilar topilmadi.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(12.dp)
                )
            }
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(students, key = { it.id }) { student ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedStudent = student }
                    ) {
                        Text(
                            text = student.fullName.ifBlank { "Noma'lum o'quvchi" },
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
        } else {
            if (isStaff && mode == 1 && selectedStudent != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selectedStudent = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                    Text(
                        text = selectedStudent?.fullName.orEmpty(),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
            }
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        Text(
                            text = "Hali xabar yo'q.",
                            style = MaterialTheme.typography.bodySmall,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(12.dp)
                        )
                    }
                }
                items(messages, key = { it.id }) { msg -> ChatBubble(msg) }
            }
        }

        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        info?.let {
            Text(
                text = it,
                color = PrimaryBlue,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        if (showStudentList) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= ChatRepository.MAX_LEN) draft = it },
                placeholder = { Text("Hammaga yuboriladigan xabar") },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 4
            )
            Spacer(Modifier.height(6.dp))
            OutlinedButton(
                onClick = { broadcast() },
                enabled = !sending && draft.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Barcha o'quvchilarga yuborish")
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= ChatRepository.MAX_LEN) draft = it },
                    placeholder = { Text("Xabar yozing") },
                    modifier = Modifier.weight(1f),
                    maxLines = 4
                )
                IconButton(
                    onClick = { send() },
                    enabled = !sending && draft.isNotBlank()
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Yuborish",
                        tint = if (!sending && draft.isNotBlank()) PrimaryBlue else Color.Gray
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(msg: ChatMessage) {
    val timeText = remember(msg.createdAtEpoch) {
        SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(msg.createdAtEpoch)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (msg.mine) Arrangement.End else Arrangement.Start
    ) {
        Column(
            horizontalAlignment = if (msg.mine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 280.dp)
        ) {
            if (!msg.mine) {
                Text(
                    text = msg.senderName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (msg.mine) PrimaryBlue else MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(
                    text = msg.body,
                    color = if (msg.mine) Color.White else MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
            Text(
                text = timeText,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Ustoz/admin uchun chat kimligi: admin admin-kalit bilan, ustoz esa o'z UID'i bilan. */
fun staffChatIdentity(data: SessionData): ChatIdentity {
    val isAdmin = data.profile.role == "ADMIN"
    return ChatIdentity(
        centerId = data.center.id,
        accessKey = if (isAdmin) com.example.data.remote.PortalApi.adminKey.orEmpty() else "",
        teacherUid = if (isAdmin) "" else data.profile.userId
    )
}

/** "Xabarlar" bo'limi: bildirishnomalar va chat o'rtasida almashish (ustoz/admin). */
@Composable
fun StaffMessagesHub(
    identity: ChatIdentity,
    notifications: @Composable () -> Unit
) {
    var tab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = tab == 0,
                onClick = { tab = 0 },
                label = { Text("Bildirishnomalar") }
            )
            FilterChip(
                selected = tab == 1,
                onClick = { tab = 1 },
                label = { Text("Chat") }
            )
        }
        if (tab == 0) {
            Box(modifier = Modifier.weight(1f)) { notifications() }
        } else {
            ChatPanel(
                identity = identity,
                isStaff = true,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 8.dp)
            )
        }
    }
}
