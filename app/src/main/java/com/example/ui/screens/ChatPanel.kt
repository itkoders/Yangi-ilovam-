package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val CHAT_POLL_MS = 4000L
private const val DAY_MS = 86_400_000L

private val BubbleMine = Color(0xFF2B6FE0)
private val BubbleOther = Color.White
private val BubbleText = Color(0xFF1A1A1A)
private val ChatBgTop = Color(0xFFDCEAFB)
private val ChatBgBottom = Color(0xFFC4DBF6)
private val NameColors = listOf(
    Color(0xFFE17055),
    Color(0xFF00A88A),
    Color(0xFF6C5CE7),
    Color(0xFFD63031),
    Color(0xFF0984E3),
    Color(0xFFD63384)
)

private sealed interface ChatRow {
    data class Header(val label: String, val key: String) : ChatRow
    data class Line(val msg: ChatMessage, val showName: Boolean, val lastInGroup: Boolean) : ChatRow
}

private fun dayKey(epoch: Long): String =
    SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(epoch))

private fun dayLabel(epoch: Long): String {
    val now = System.currentTimeMillis()
    val key = dayKey(epoch)
    return when (key) {
        dayKey(now) -> "Bugun"
        dayKey(now - DAY_MS) -> "Kecha"
        else -> SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(epoch))
    }
}

/** Xabarlarni ko'rinish tartibida (yangisi pastda) sun'iy sana ajratgichlari va guruhlar bilan tayyorlaydi. */
private fun buildRows(messages: List<ChatMessage>): List<ChatRow> {
    val out = ArrayList<ChatRow>()
    var lastDay = ""
    messages.forEachIndexed { i, m ->
        val day = dayKey(m.createdAtEpoch)
        if (day != lastDay) {
            out.add(ChatRow.Header(dayLabel(m.createdAtEpoch), day))
            lastDay = day
        }
        val prev = messages.getOrNull(i - 1)
        val next = messages.getOrNull(i + 1)
        val sameAsPrev = prev != null && prev.senderKind == m.senderKind &&
            prev.senderName == m.senderName && dayKey(prev.createdAtEpoch) == day
        val sameAsNext = next != null && next.senderKind == m.senderKind &&
            next.senderName == m.senderName && dayKey(next.createdAtEpoch) == day
        out.add(ChatRow.Line(m, showName = !m.mine && !sameAsPrev, lastInGroup = !sameAsNext))
    }
    // Pastki qism birinchi bo'lishi uchun teskari tartib (reverseLayout bilan)
    return out.asReversed()
}

private fun nameColor(name: String): Color =
    NameColors[abs(name.hashCode()) % NameColors.size]

private fun initialOf(text: String): String =
    text.trim().firstOrNull()?.uppercase() ?: "?"

/**
 * Telegram uslubidagi chat paneli.
 * - Ota-ona: "Markaz guruhi" va "Ustoz bilan".
 * - O'qituvchi/admin: "Markaz guruhi" va "O'quvchilar" (alohida yoki hammasiga birdaniga).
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
    val rows = remember(messages) { buildRows(messages) }

    val title = when {
        showStudentList -> "O'quvchilar"
        mode == 0 -> "Markaz guruhi"
        isStaff -> selectedStudent?.fullName?.ifBlank { "O'quvchi" } ?: ""
        else -> "Ustoz bilan"
    }
    val subtitle = when {
        showStudentList -> "${students.size} ta o'quvchi"
        mode == 0 -> "Markazdagi hamma"
        isStaff -> "Shaxsiy suhbat"
        else -> "Ustoz va markaz"
    }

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
        if (messages.isNotEmpty()) listState.animateScrollToItem(0)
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

    val canBack = isStaff && mode == 1 && selectedStudent != null
    val canSend = !sending && draft.isNotBlank()

    Column(modifier = modifier.fillMaxWidth()) {
        // Sarlavha
        Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canBack) {
                    IconButton(onClick = { selectedStudent = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                } else {
                    Spacer(Modifier.width(12.dp))
                }
                Avatar(text = title, size = 42.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }

        // Rejim tugmalari
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PillTab(text = "Markaz guruhi", selected = mode == 0) {
                mode = 0
                selectedStudent = null
            }
            PillTab(text = if (isStaff) "O'quvchilar" else "Ustoz bilan", selected = mode == 1) {
                mode = 1
                selectedStudent = null
            }
        }

        // Asosiy qism: fon bilan
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(ChatBgTop, ChatBgBottom)))
        ) {
            if (showStudentList) {
                if (students.isEmpty()) {
                    EmptyHint("O'quvchilar topilmadi.")
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(students, key = { it.id }) { student ->
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedStudent = student }
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Avatar(text = student.fullName.ifBlank { "?" }, size = 44.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = student.fullName.ifBlank { "Noma'lum o'quvchi" },
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Shaxsiy suhbatni ochish",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (rows.isEmpty()) {
                EmptyHint("Hali xabar yo'q. Birinchi xabarni yozing 👋")
            } else {
                LazyColumn(
                    state = listState,
                    reverseLayout = true,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                ) {
                    items(
                        rows,
                        key = { row ->
                            when (row) {
                                is ChatRow.Header -> "day_${row.key}"
                                is ChatRow.Line -> row.msg.id
                            }
                        }
                    ) { row ->
                        when (row) {
                            is ChatRow.Header -> DayChip(row.label)
                            is ChatRow.Line -> Bubble(row.msg, row.showName, row.lastInGroup)
                        }
                    }
                }
            }
        }

        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
        info?.let {
            Text(
                text = it,
                color = PrimaryBlue,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        // Yozish paneli
        Surface(color = MaterialTheme.colorScheme.surface) {
            if (showStudentList) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComposerField(
                        value = draft,
                        placeholder = "Hammaga xabar",
                        modifier = Modifier.weight(1f),
                        onChange = { draft = it }
                    )
                    PillButton(
                        text = "Hammaga",
                        enabled = canSend,
                        onClick = { broadcast() }
                    )
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComposerField(
                        value = draft,
                        placeholder = "Xabar",
                        modifier = Modifier.weight(1f),
                        onChange = { draft = it }
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (canSend) PrimaryBlue else Color.Gray.copy(alpha = 0.5f),
                        modifier = Modifier
                            .size(46.dp)
                            .clickable(enabled = canSend) { send() }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Yuborish",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PillTab(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) PrimaryBlue else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun PillButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (enabled) PrimaryBlue else Color.Gray.copy(alpha = 0.5f),
        modifier = Modifier.clickable(enabled = enabled) { onClick() }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
        )
    }
}

@Composable
private fun ComposerField(
    value: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    onChange: (String) -> Unit
) {
    TextField(
        value = value,
        onValueChange = { if (it.length <= ChatRepository.MAX_LEN) onChange(it) },
        placeholder = { Text(placeholder) },
        shape = RoundedCornerShape(24.dp),
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent
        ),
        maxLines = 5,
        modifier = modifier
    )
}

@Composable
private fun Avatar(text: String, size: androidx.compose.ui.unit.Dp) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(nameColor(text))
    ) {
        Text(
            text = initialOf(text),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

@Composable
private fun DayChip(label: String) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.18f)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun EmptyHint(text: String) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.75f)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = BubbleText,
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Composable
private fun Bubble(msg: ChatMessage, showName: Boolean, lastInGroup: Boolean) {
    val mine = msg.mine
    val timeText = remember(msg.createdAtEpoch) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(msg.createdAtEpoch))
    }
    val tail = 4.dp
    val round = 18.dp
    val shape = if (mine) {
        RoundedCornerShape(topStart = round, topEnd = round, bottomStart = round, bottomEnd = if (lastInGroup) tail else round)
    } else {
        RoundedCornerShape(topStart = round, topEnd = round, bottomStart = if (lastInGroup) tail else round, bottomEnd = round)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = if (lastInGroup) 8.dp else 2.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = shape,
            color = if (mine) BubbleMine else BubbleOther,
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)) {
                if (showName && !mine) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = nameColor(msg.senderName),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = msg.body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (mine) Color.White else BubbleText,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (mine) "$timeText ✓" else timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mine) Color.White.copy(alpha = 0.8f) else Color.Gray
                    )
                }
            }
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
