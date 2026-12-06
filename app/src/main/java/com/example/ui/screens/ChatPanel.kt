package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.remote.ChatIdentity
import com.example.data.remote.ChatLast
import com.example.data.remote.ChatMessage
import com.example.data.remote.ChatRepository
import com.example.data.remote.ChatThreads
import com.example.ui.theme.PrimaryBlue
import com.example.ui.viewmodel.SessionData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val THREAD_POLL_MS = 4000L
private const val LIST_POLL_MS = 6000L
private const val DAY_MS = 86_400_000L

private val TagGreen = Color(0xFF3E9B54)
private val TagPurple = Color(0xFF7C6CF0)
private val TagBlue = Color(0xFF3A8BE0)
private val NameColors = listOf(
    Color(0xFFE17055),
    Color(0xFF00A88A),
    Color(0xFF6C5CE7),
    Color(0xFFD63031),
    Color(0xFF0984E3),
    Color(0xFFD63384)
)

/** Telegram uslubidagi ranglar: qorong'i va yorug' rejim uchun. */
private data class ChatPalette(
    val bg: Color,
    val header: Color,
    val text: Color,
    val sub: Color,
    val time: Color,
    val unreadTime: Color,
    val badge: Color,
    val mine: Color,
    val other: Color,
    val bubbleText: Color,
    val threadTop: Color,
    val threadBottom: Color,
    val inputBg: Color,
    val dayChip: Color,
    val divider: Color
)

private fun chatPalette(dark: Boolean): ChatPalette =
    if (dark) {
        ChatPalette(
            bg = Color(0xFF17212B),
            header = Color(0xFF17212B),
            text = Color(0xFFFFFFFF),
            sub = Color(0xFF8D9AA6),
            time = Color(0xFF8D9AA6),
            unreadTime = Color(0xFF4EA4F6),
            badge = Color(0xFF4EA4F6),
            mine = Color(0xFF2B5278),
            other = Color(0xFF182533),
            bubbleText = Color(0xFFFFFFFF),
            threadTop = Color(0xFF0E1621),
            threadBottom = Color(0xFF0E1621),
            inputBg = Color(0xFF242F3D),
            dayChip = Color.Black.copy(alpha = 0.35f),
            divider = Color(0xFF0E1621)
        )
    } else {
        ChatPalette(
            bg = Color(0xFFFFFFFF),
            header = Color(0xFFFFFFFF),
            text = Color(0xFF000000),
            sub = Color(0xFF707579),
            time = Color(0xFF707579),
            unreadTime = Color(0xFF2A7BD6),
            badge = Color(0xFF2A7BD6),
            mine = Color(0xFF2B6FE0),
            other = Color(0xFFFFFFFF),
            bubbleText = Color(0xFF1A1A1A),
            threadTop = Color(0xFFDCEAFB),
            threadBottom = Color(0xFFC4DBF6),
            inputBg = Color(0xFFF0F2F5),
            dayChip = Color.Black.copy(alpha = 0.18f),
            divider = Color(0xFFE7E7E7)
        )
    }

/** O'qilgan xabarlar holati (xotirada: ilova ishlaguncha saqlanadi). */
private object ChatSeenState {
    private val sessionStart: Long = System.currentTimeMillis()
    private val seen = HashMap<String, Long>()
    fun seenAt(key: String): Long = seen[key] ?: sessionStart
    fun markSeen(key: String) {
        seen[key] = System.currentTimeMillis()
    }
}

private data class OpenThread(
    val key: String,
    val channel: String,
    val studentId: String,
    val title: String,
    val subtitle: String,
    val iconRes: Int? = null,
    val blocked: Boolean = false,
    val verified: Boolean = false
)

private data class ListRow(
    val key: String,
    val title: String,
    val subtitle: String,
    val last: ChatLast?,
    val channel: String,
    val studentId: String,
    val primaryTag: String,
    val primaryTagColor: Color,
    val iconRes: Int? = null,
    val blocked: Boolean = false,
    val verified: Boolean = false
)

private sealed interface ChatRow {
    data class Header(val label: String, val key: String) : ChatRow
    data class Line(val msg: ChatMessage, val showName: Boolean, val lastInGroup: Boolean) : ChatRow
}

private fun dayKey(epoch: Long): String =
    SimpleDateFormat("yyyyMMdd", Locale.US).format(Date(epoch))

private fun dayLabel(epoch: Long): String {
    val now = System.currentTimeMillis()
    return when (dayKey(epoch)) {
        dayKey(now) -> "Bugun"
        dayKey(now - DAY_MS) -> "Kecha"
        else -> SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()).format(Date(epoch))
    }
}

/** Ro'yxat uchun vaqt: bugun soat, kecha yoki sana. */
private fun listTime(epoch: Long): String {
    if (epoch <= 0L) return ""
    val now = System.currentTimeMillis()
    return when (dayKey(epoch)) {
        dayKey(now) -> SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epoch))
        dayKey(now - DAY_MS) -> "Kecha"
        else -> SimpleDateFormat("dd.MM", Locale.getDefault()).format(Date(epoch))
    }
}

/** Xabarlarni ko'rinish tartibida sana ajratgichlari va guruhlar bilan tayyorlaydi. */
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
    return out.asReversed()
}

private fun buildListRows(t: ChatThreads?, isStaff: Boolean): List<ListRow> {
    val rows = ArrayList<ListRow>()
    rows.add(
        ListRow(
            key = "center",
            title = "Markaz guruhi",
            subtitle = "Markazdagi hamma",
            last = t?.center,
            channel = ChatRepository.CHANNEL_CENTER,
            studentId = "",
            primaryTag = "MARKAZ",
            primaryTagColor = TagGreen,
            iconRes = R.drawable.chat_avatar_house,
            verified = t?.centerVerified == true
        )
    )
    if (!isStaff) {
        rows.add(
            ListRow(
                key = "direct",
                title = "Ustoz bilan",
                subtitle = "Ustoz va markaz",
                last = t?.direct,
                channel = ChatRepository.CHANNEL_DIRECT,
                studentId = "",
                primaryTag = "SHAXSIY",
                primaryTagColor = TagPurple,
                iconRes = R.drawable.chat_header_owl,
                blocked = t?.directBlocked == true
            )
        )
    }
    t?.students?.forEach { st ->
        rows.add(
            ListRow(
                key = "direct:${st.id}",
                title = st.fullName.ifBlank { "Noma'lum o'quvchi" },
                subtitle = "Shaxsiy suhbat",
                last = st.last,
                channel = ChatRepository.CHANNEL_DIRECT,
                studentId = st.id,
                primaryTag = "SHAXSIY",
                primaryTagColor = TagPurple,
                blocked = st.blocked
            )
        )
    }
    return rows.sortedByDescending { it.last?.atEpoch ?: 0L }
}

private fun isUnread(row: ListRow): Boolean {
    val last = row.last ?: return false
    return !last.mine && last.atEpoch > ChatSeenState.seenAt(row.key)
}

private fun nameColor(name: String): Color =
    NameColors[abs(name.hashCode()) % NameColors.size]

private fun initialOf(text: String): String =
    text.trim().firstOrNull()?.uppercase() ?: "?"

/**
 * Chat bo'limi: avval suhbatlar ro'yxati (Telegram kabi), so'ng tanlangan suhbat.
 * Ota-ona: markaz guruhi va ustoz bilan. O'qituvchi/admin: markaz, har bir o'quvchi
 * va "Hammaga" xabar yuborish.
 */
@Composable
fun ChatHomeScreen(
    identity: ChatIdentity,
    isStaff: Boolean,
    modifier: Modifier = Modifier
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val p = remember(dark) { chatPalette(dark) }
    var open by remember { mutableStateOf<OpenThread?>(null) }

    BackHandler(enabled = open != null) { open = null }

    Box(modifier = modifier.fillMaxWidth().background(p.bg)) {
        val thread = open
        if (thread == null) {
            ChatListView(identity = identity, isStaff = isStaff, p = p, onOpen = { open = it })
        } else {
            ChatThreadView(identity = identity, thread = thread, p = p, onBack = { open = null })
        }
    }
}

@Composable
private fun ChatListView(
    identity: ChatIdentity,
    isStaff: Boolean,
    p: ChatPalette,
    onOpen: (OpenThread) -> Unit
) {
    val scope = rememberCoroutineScope()
    var threads by remember { mutableStateOf<ChatThreads?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var filter by remember { mutableIntStateOf(0) } // 0 barchasi, 1 shaxsiy, 2 markaz
    var query by remember { mutableStateOf("") }
    var showCompose by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }

    LaunchedEffect(identity) {
        while (true) {
            ChatRepository.fetchThreads(identity)
                .onSuccess {
                    threads = it
                    error = null
                }
                .onFailure { error = it.localizedMessage ?: "Chatlarni yuklab bo'lmadi" }
            delay(LIST_POLL_MS)
        }
    }

    val allRows = remember(threads, isStaff) { buildListRows(threads, isStaff) }
    val shownRows = remember(allRows, filter, query) {
        val byTab = when (filter) {
            1 -> allRows.filter { it.primaryTag == "SHAXSIY" }
            2 -> allRows.filter { it.primaryTag == "MARKAZ" }
            else -> allRows
        }
        val q = query.trim()
        if (q.isEmpty()) byTab else byTab.filter { it.title.contains(q, ignoreCase = true) }
    }
    val unreadTotal = allRows.count { isUnread(it) }
    val unreadDirect = allRows.count { it.primaryTag == "SHAXSIY" && isUnread(it) }
    val unreadCenter = allRows.count { it.primaryTag == "MARKAZ" && isUnread(it) }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = p.header) {
            Column(modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp)) {
                Text(
                    text = "Chatlar",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = p.text
                )
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FolderTab("Barchasi", unreadTotal, filter == 0, p) { filter = 0 }
                    FolderTab("Shaxsiy", unreadDirect, filter == 1, p) { filter = 1 }
                    FolderTab("Markaz", unreadCenter, filter == 2, p) { filter = 2 }
                }
                Spacer(Modifier.size(8.dp))
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(if (isStaff) "O'quvchi qidirish" else "Qidirish") },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = p.inputBg,
                        unfocusedContainerColor = p.inputBg,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        info?.let {
            Text(
                text = it,
                color = PrimaryBlue,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().background(p.header).padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }
        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.fillMaxWidth().background(p.header).padding(horizontal = 16.dp, vertical = 4.dp)
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(shownRows, key = { it.key }) { row ->
                    ChatListItem(row = row, unread = isUnread(row), p = p, onClick = {
                        onOpen(
                            OpenThread(
                                key = row.key,
                                channel = row.channel,
                                studentId = row.studentId,
                                title = row.title,
                                subtitle = row.subtitle,
                                iconRes = row.iconRes,
                                blocked = row.blocked,
                                verified = row.verified
                            )
                        )
                    })
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 84.dp)
                            .height(1.dp)
                            .background(p.divider)
                    )
                }
                if (shownRows.isEmpty()) {
                    item {
                        Text(
                            text = "Hozircha suhbatlar yo'q.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = p.sub,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(24.dp)
                        )
                    }
                }
            }

            if (isStaff) {
                FloatingActionButton(
                    onClick = { showCompose = true },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Hammaga xabar")
                }
            }
        }
    }

    if (showCompose) {
        AlertDialog(
            onDismissRequest = { if (!sending) showCompose = false },
            title = { Text("Hammaga xabar") },
            text = {
                TextField(
                    value = draft,
                    onValueChange = { if (it.length <= ChatRepository.MAX_LEN) draft = it },
                    placeholder = { Text("Barcha o'quvchilarga yuboriladigan xabar") },
                    maxLines = 5,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !sending && draft.isNotBlank(),
                    onClick = {
                        val text = draft
                        scope.launch {
                            sending = true
                            ChatRepository.broadcast(identity, text)
                                .onSuccess { count ->
                                    draft = ""
                                    showCompose = false
                                    info = "$count ta o'quvchiga yuborildi"
                                }
                                .onFailure { error = it.localizedMessage ?: "Yuborilmadi" }
                            sending = false
                        }
                    }
                ) { Text("Yuborish") }
            },
            dismissButton = {
                TextButton(onClick = { showCompose = false }) { Text("Bekor qilish") }
            }
        )
    }
}

@Composable
private fun FolderTab(label: String, unread: Int, selected: Boolean, p: ChatPalette, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) p.unreadTime.copy(alpha = 0.22f) else Color.Transparent,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) p.unreadTime else p.sub,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
            )
            if (unread > 0) {
                Spacer(Modifier.width(6.dp))
                Surface(shape = RoundedCornerShape(50), color = p.badge) {
                    Text(
                        text = unread.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatListItem(row: ListRow, unread: Boolean, p: ChatPalette, onClick: () -> Unit) {
    val last = row.last
    val preview = when {
        last == null -> "Hali xabar yo'q"
        last.mine -> "Siz: ${last.body}"
        row.primaryTag == "MARKAZ" && last.senderName.isNotBlank() -> "${last.senderName}: ${last.body}"
        else -> last.body
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(text = row.title, size = 54.dp, iconRes = row.iconRes)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = row.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = p.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (row.verified) {
                    VerifiedBadge()
                    Spacer(Modifier.width(4.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = listTime(last?.atEpoch ?: 0L),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (unread) p.unreadTime else p.time
                )
            }
            Spacer(Modifier.size(3.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = p.sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (unread) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(p.badge)
                    )
                }
            }
            Spacer(Modifier.size(5.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Tag(row.primaryTag, row.primaryTagColor)
                if (unread) Tag("O'QILMAGAN", TagBlue)
                if (row.blocked) Tag("BLOK", Color(0xFFE53935))
            }
        }
    }
}

@Composable
private fun Tag(text: String, color: Color) {
    Surface(shape = RoundedCornerShape(4.dp), color = color.copy(alpha = 0.2f)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ChatThreadView(
    identity: ChatIdentity,
    thread: OpenThread,
    p: ChatPalette,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var messages by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val rows = remember(messages) { buildRows(messages) }
    val canSend = !sending && draft.isNotBlank()
    var blocked by remember(thread.key) { mutableStateOf(thread.blocked) }
    val isDirect = thread.channel == ChatRepository.CHANNEL_DIRECT

    LaunchedEffect(thread.key) {
        messages = emptyList()
        while (true) {
            ChatRepository.fetchMessages(identity, thread.channel, thread.studentId)
                .onSuccess {
                    messages = it
                    error = null
                    ChatSeenState.markSeen(thread.key)
                }
                .onFailure { error = it.localizedMessage ?: "Xabarlarni yuklab bo'lmadi" }
            delay(THREAD_POLL_MS)
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(0)
    }

    fun send() {
        val text = draft
        scope.launch {
            sending = true
            ChatRepository.send(identity, thread.channel, thread.studentId, text)
                .onSuccess { msg ->
                    messages = messages + msg
                    draft = ""
                    error = null
                    ChatSeenState.markSeen(thread.key)
                }
                .onFailure { error = it.localizedMessage ?: "Xabar yuborilmadi" }
            sending = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(color = p.header, shadowElevation = 1.dp) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Orqaga",
                        tint = p.text
                    )
                }
                Avatar(text = thread.title, size = 40.dp, iconRes = thread.iconRes)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = thread.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = p.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = thread.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.sub,
                        maxLines = 1
                    )
                }
                if (thread.verified) {
                    VerifiedBadge()
                    Spacer(Modifier.width(6.dp))
                }
                if (isDirect) {
                    PillTextButton(
                        text = if (blocked) "Blokdan chiqarish" else "Bloklash",
                        color = if (blocked) Color(0xFF16A34A) else Color(0xFFE53935)
                    ) {
                        scope.launch {
                            ChatRepository.setBlocked(identity, thread.studentId, !blocked)
                                .onSuccess {
                                    blocked = it
                                    error = null
                                }
                                .onFailure { error = it.localizedMessage ?: "Bloklashda xatolik" }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(p.threadTop, p.threadBottom)))
        ) {
            Image(
                painter = painterResource(R.drawable.chat_bg_snow),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.22f,
                modifier = Modifier.fillMaxSize()
            )
            if (rows.isEmpty()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(24.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Image(
                            painter = painterResource(R.drawable.chat_empty_santa),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.height(170.dp)
                        )
                        Spacer(Modifier.height(12.dp))
                        Surface(shape = RoundedCornerShape(16.dp), color = p.header.copy(alpha = 0.85f)) {
                            Text(
                                text = "Hali xabar yo'q. Birinchi xabarni yozing 👋",
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = p.text,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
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
                            is ChatRow.Header -> DayChip(row.label, p)
                            is ChatRow.Line -> Bubble(row.msg, row.showName, row.lastInGroup, p)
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
                modifier = Modifier.fillMaxWidth().background(p.header).padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        if (blocked) {
            Text(
                text = "Bu chat bloklangan. Blokdan chiqarib yozishingiz mumkin.",
                style = MaterialTheme.typography.bodySmall,
                color = p.sub,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().background(p.header).padding(12.dp)
            )
        } else Surface(color = p.header) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextField(
                    value = draft,
                    onValueChange = { if (it.length <= ChatRepository.MAX_LEN) draft = it },
                    placeholder = { Text("Xabar") },
                    shape = RoundedCornerShape(22.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = p.inputBg,
                        unfocusedContainerColor = p.inputBg,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent
                    ),
                    maxLines = 5,
                    modifier = Modifier.weight(1f)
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

@Composable
private fun Avatar(text: String, size: Dp, iconRes: Int? = null) {
    if (iconRes != null) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(0xFF1F2B38))
        ) {
            Image(
                painter = painterResource(iconRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
        }
        return
    }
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
private fun DayChip(label: String, p: ChatPalette) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Surface(shape = RoundedCornerShape(50), color = p.dayChip) {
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
private fun Bubble(msg: ChatMessage, showName: Boolean, lastInGroup: Boolean, p: ChatPalette) {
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
        modifier = Modifier.fillMaxWidth().padding(bottom = if (lastInGroup) 8.dp else 2.dp),
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = shape,
            color = if (mine) p.mine else p.other,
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
                        color = if (mine) Color.White else p.bubbleText,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (mine) "$timeText ✓" else timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mine) Color.White.copy(alpha = 0.8f) else p.time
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

@Composable
private fun VerifiedBadge() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(16.dp)
            .clip(CircleShape)
            .background(PrimaryBlue)
    ) {
        Text(
            text = "✓",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PillTextButton(text: String, color: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.18f),
        modifier = Modifier.clickable { onClick() }
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}
