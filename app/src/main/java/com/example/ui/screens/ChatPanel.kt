package com.example.ui.screens

import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.FilterChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.remote.ChatClassmate
import com.example.data.remote.ChatProfile
import com.example.data.remote.PortalApi
import com.example.data.remote.SuperChatUser
import com.example.data.remote.ChatIdentity
import com.example.data.remote.TestBlockRepository
import com.example.data.remote.ChatLast
import com.example.data.remote.ChatMessage
import com.example.data.remote.ChatRepository
import com.example.notifications.currentFcmToken
import com.example.data.remote.ChatThreads
import com.example.ui.theme.PrimaryBlue
import com.example.ui.viewmodel.SessionData
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private const val THREAD_POLL_MS = 2000L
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
/** Har bir suhbatning oxirgi ko'rilgan vaqti. Telefonda saqlanadi (ilova qayta ochilganda ham). */
private object ChatSeenState {
    private val sessionStart: Long = System.currentTimeMillis()
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: android.content.Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences("chat_seen", android.content.Context.MODE_PRIVATE)
        }
    }

    fun seenAt(key: String): Long {
        val stored = prefs?.getLong(key, 0L) ?: 0L
        return if (stored > 0L) stored else sessionStart
    }

    fun markSeen(key: String) {
        prefs?.edit()?.putLong(key, System.currentTimeMillis())?.apply()
    }
}

/** Qo'llab-quvvatlash xizmati chatining ochilish ma'lumoti. */
private fun platformThread() = OpenThread(
    key = "platform",
    channel = ChatRepository.CHANNEL_PLATFORM,
    studentId = "",
    title = "Qo'llab-quvvatlash xizmati",
    subtitle = "Rasmiy xabarlar",
    iconRes = R.drawable.support_agent,
    verified = true
)

private data class OpenThread(
    val key: String,
    val channel: String,
    val studentId: String,
    val title: String,
    val subtitle: String,
    val iconRes: Int? = null,
    val blocked: Boolean = false,
    val verified: Boolean = false,
    val avatar: String = ""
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
    val verified: Boolean = false,
    val avatar: String = ""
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
    rows.add(
        ListRow(
            key = "platform",
            title = "Qo'llab-quvvatlash xizmati",
            subtitle = "Rasmiy xabarlar",
            last = t?.platform,
            channel = ChatRepository.CHANNEL_PLATFORM,
            studentId = "",
            primaryTag = "RASMIY",
            primaryTagColor = PrimaryBlue,
            iconRes = R.drawable.support_agent,
            verified = true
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
                blocked = st.blocked,
                avatar = st.avatar,
                verified = st.verified
            )
        )
    }
    t?.peers?.forEach { peer ->
        rows.add(
            ListRow(
                key = "peer:${peer.studentId}",
                title = peer.title,
                subtitle = "Sinfdosh",
                last = peer.last,
                channel = ChatRepository.CHANNEL_PEER,
                studentId = peer.studentId,
                primaryTag = "SHAXSIY",
                primaryTagColor = PrimaryBlue,
                iconRes = null,
                verified = peer.verified,
                avatar = peer.avatar,
                blocked = peer.blocked
            )
        )
    }
    // Super Admin chati doim ro'yxatning eng tepasida (qadalgan), qolganlari oxirgi xabar bo'yicha.
    return rows.sortedWith(
        compareByDescending<ListRow> { it.key == "platform" }.thenByDescending { it.last?.atEpoch ?: 0L }
    )
}

/** Xabarlarni id bo'yicha birlashtiradi va vaqt bo'yicha tartiblaydi. */
private fun mergeChatMessages(old: List<ChatMessage>, incoming: List<ChatMessage>): List<ChatMessage> {
    val byId = LinkedHashMap<String, ChatMessage>()
    (old + incoming).forEach { byId[it.id] = it }
    return byId.values.sortedBy { it.createdAtEpoch }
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
    ChatSeenState.init(LocalContext.current)
    var open by remember { mutableStateOf<OpenThread?>(null) }

    // Yuqoridagi "Qo'llab-quvvatlash" kartochkasidan kelgan so'rov: xizmat chatini ochamiz.
    LaunchedEffect(SupportChatBus.pending) {
        if (SupportChatBus.pending) {
            SupportChatBus.pending = false
            open = platformThread()
        }
    }

    BackHandler(enabled = open != null) { open = null }
    var showBlocks by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxWidth().background(p.bg)) {
        val thread = open
        if (thread == null) {
            ChatListView(identity = identity, isStaff = isStaff, p = p, onOpen = { open = it })
        } else {
            ChatThreadView(identity = identity, thread = thread, p = p, onBack = { open = null })
        }
        // O'qituvchi/admin: test vaqtida blok bo'lgan o'quvchilar ro'yxati
        if (isStaff && thread == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 16.dp, bottom = 16.dp)
                    .clickable { showBlocks = true },
                shape = RoundedCornerShape(50),
                color = Color(0xFFE53935).copy(alpha = 0.12f),
                contentColor = Color(0xFFE53935)
            ) {
                Text(
                    text = "Bloklar",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
    if (showBlocks) {
        TestBlocksDialog(
            identity = identity,
            canUnblock = identity.teacherUid.isNotBlank(),
            onDismiss = { showBlocks = false }
        )
    }
}

/** Test vaqtida ilovadan chiqqan o'quvchilar: sababi bilan. Blokdan faqat o'qituvchi chiqaradi. */
@Composable
private fun TestBlocksDialog(identity: ChatIdentity, canUnblock: Boolean, onDismiss: () -> Unit) {
    var items by remember { mutableStateOf<List<TestBlockRepository.TeacherBlockItem>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun reload() {
        scope.launch {
            TestBlockRepository.fetchBlocks(identity)
                .onSuccess { items = it; error = null }
                .onFailure { error = it.localizedMessage ?: "Ro'yxatni yuklab bo'lmadi." }
        }
    }

    LaunchedEffect(identity) { reload() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bloklangan o'quvchilar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val current = items
                when {
                    error != null -> Text(error.orEmpty(), color = Color(0xFFE53935))
                    current == null -> Text("Yuklanmoqda...")
                    current.isEmpty() -> Text("Hozircha bloklangan o'quvchi yo'q.")
                    else -> current.forEach { b ->
                        Column {
                            Text(b.studentName, fontWeight = FontWeight.SemiBold)
                            Text("Test: ${b.testTitle}", style = MaterialTheme.typography.bodySmall)
                            Text("Sabab: ${b.reason}", style = MaterialTheme.typography.bodySmall)
                            if (canUnblock) {
                                TextButton(
                                    enabled = busyId == null,
                                    onClick = {
                                        busyId = b.id
                                        scope.launch {
                                            TestBlockRepository.unblock(identity, b.id)
                                                .onSuccess { reload() }
                                                .onFailure { error = it.localizedMessage ?: "Blokdan ochib bo'lmadi." }
                                            busyId = null
                                        }
                                    }
                                ) { Text("Blokdan ochish") }
                            }
                        }
                    }
                }
                if (!canUnblock) {
                    Text(
                        "Blokdan faqat o'qituvchi chiqaradi.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Yopish") } }
    )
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
    var showProfile by remember { mutableStateOf(false) }
    var openClassmate by remember { mutableStateOf<ChatClassmate?>(null) }
    var classmates by remember { mutableStateOf<List<ChatClassmate>>(emptyList()) }

    // O'quvchi qidirganda sinfdoshlarni serverdan izlaydi (qisqa kechikish bilan).
    LaunchedEffect(query, identity) {
        if (!identity.isParent) return@LaunchedEffect
        if (query.trim().isEmpty()) {
            classmates = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        ChatRepository.fetchDirectory(identity, query)
            .onSuccess { classmates = it }
    }

    // Bildirishnoma uchun qurilma tokenini serverga yuboramiz (ro'yxat ochilganda).
    LaunchedEffect(identity) {
        val token = currentFcmToken() ?: return@LaunchedEffect
        ChatRepository.registerPushToken(identity, token)
    }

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
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Chatlar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = p.text,
                        modifier = Modifier.weight(1f)
                    )
                    if (identity.isParent) {
                        IconButton(onClick = { showProfile = true }) {
                            Icon(Icons.Default.Person, contentDescription = "Mening profilim", tint = p.text)
                        }
                    }
                }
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
                if (identity.isParent && query.trim().isNotEmpty() && classmates.isNotEmpty()) {
                    item(key = "cm_header") {
                        Text(
                            text = "Sinfdoshlar",
                            style = MaterialTheme.typography.labelLarge,
                            color = p.sub,
                            modifier = Modifier.fillMaxWidth().background(p.header).padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }
                    items(classmates, key = { "cm_${it.id}" }) { c ->
                        ClassmateRow(c, p) { openClassmate = c }
                    }
                }
                items(shownRows, key = { it.key }) { row ->
                    if (row.key == "platform") {
                        SupportChatCard(unread = isUnread(row), onClick = { onOpen(platformThread()) })
                        return@items
                    }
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

    if (showProfile) {
        ParentProfileDialog(identity = identity) { showProfile = false }
    }

    openClassmate?.let { c ->
        AlertDialog(
            onDismissRequest = { openClassmate = null },
            title = { Text(c.fullName) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    AvatarPhoto(b64 = c.avatar, name = c.fullName, size = 96.dp)
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = c.bio.ifBlank { "Bio yozilmagan" },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = p.text
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = "Shaxsiy xabar yozish yoki markaz guruhiga o'tish mumkin.",
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        color = p.sub
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    openClassmate = null
                    onOpen(
                        OpenThread(
                            key = "peer:${c.id}",
                            channel = ChatRepository.CHANNEL_PEER,
                            studentId = c.id,
                            title = c.fullName,
                            subtitle = "Sinfdosh",
                            verified = false
                        )
                    )
                }) { Text("Yozish") }
            },
            dismissButton = {
                TextButton(onClick = {
                    openClassmate = null
                    onOpen(
                        OpenThread(
                            key = "center",
                            channel = ChatRepository.CHANNEL_CENTER,
                            studentId = "",
                            title = "Markaz guruhi",
                            subtitle = "Markazdagi hamma",
                            iconRes = R.drawable.chat_avatar_house,
                            verified = false
                        )
                    )
                }) { Text("Markaz guruhi") }
            }
        )
    }
}

@Composable
private fun ClassmateRow(c: ChatClassmate, p: ChatPalette, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarPhoto(b64 = c.avatar, name = c.fullName, size = 46.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = c.fullName,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = p.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (c.bio.isNotBlank()) {
                Text(
                    text = c.bio,
                    style = MaterialTheme.typography.bodySmall,
                    color = p.sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Barcha o'qituvchilar uchun bir xil bayqush avatari. */
@Composable
private fun TeacherAvatar(size: Dp) {
    // Bayqush: oltin-ko'k halqa, yumshoq soya va to'q fon bilan ajralib turadi
    Box(
        modifier = Modifier
            .size(size)
            .shadow(5.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFFF5C451))))
            .padding(2.dp)
            .clip(CircleShape)
            .background(Color(0xFF0F172A)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(R.drawable.teacher_owl),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(CircleShape)
        )
    }
}

/** Rasm bo'lsa rasmni, bo'lmasa ism bosh harfli avatarni ko'rsatadi. O'qituvchi bo'lsa bayqush. */
@Composable
private fun AvatarPhoto(b64: String, name: String, size: Dp, isTeacher: Boolean = false) {
    if (isTeacher) {
        TeacherAvatar(size)
        return
    }
    val bmp = remember(b64) { base64ToImage(b64) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape)
        )
    } else {
        Avatar(text = name, size = size)
    }
}

/** O'quvchi o'z profilini tahrirlaydi: rasm va bio (160 belgigacha). */
@Composable
private fun ParentProfileDialog(identity: ChatIdentity, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var bio by remember { mutableStateOf("") }
    var avatar by remember { mutableStateOf("") }
    var avatarChanged by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val encoded = encodeAvatar(context, uri)
            if (encoded != null) {
                avatar = encoded
                avatarChanged = true
                message = null
            } else {
                message = "Rasmni o'qib bo'lmadi"
            }
        }
    }

    LaunchedEffect(identity) {
        ChatRepository.fetchOwnProfile(identity)
            .onSuccess {
                name = it.fullName
                bio = it.bio
                avatar = it.avatar
            }
            .onFailure { message = it.localizedMessage ?: "Profilni yuklab bo'lmadi" }
        loading = false
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("Mening profilim") },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                AvatarPhoto(b64 = avatar, name = name.ifBlank { "?" }, size = 96.dp)
                TextButton(onClick = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }) { Text("Rasm tanlash") }
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.size(8.dp))
                TextField(
                    value = bio,
                    onValueChange = { if (it.length <= 160) bio = it },
                    placeholder = { Text("Bio: o'zingiz haqingizda qisqacha") },
                    maxLines = 3,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "${bio.length}/160",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End
                )
                message?.let {
                    Text(text = it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && !loading,
                onClick = {
                    scope.launch {
                        saving = true
                        ChatRepository.saveOwnProfile(identity, bio, if (avatarChanged) avatar else null)
                            .onSuccess { onDismiss() }
                            .onFailure { message = it.localizedMessage ?: "Saqlanmadi" }
                        saving = false
                    }
                }
            ) { Text(if (saving) "Saqlanmoqda..." else "Saqlash") }
        },
        dismissButton = {
            TextButton(onClick = { if (!saving) onDismiss() }) { Text("Bekor qilish") }
        }
    )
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
    val isSupport = row.key == "platform"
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
            .background(
                if (isSupport) Brush.horizontalGradient(listOf(Color(0xFFBFD4FF), Color(0xFFEAF2FF)))
                else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSupport) {
            Image(
                painter = painterResource(R.drawable.support_agent),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFF1D4ED8), CircleShape)
            )
        } else if (row.iconRes == R.drawable.teacher_owl) {
            TeacherAvatar(size = 54.dp)
        } else if (row.avatar.isNotBlank()) {
            AvatarPhoto(b64 = row.avatar, name = row.title, size = 54.dp)
        } else {
            Avatar(text = row.title, size = 54.dp, iconRes = row.iconRes)
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = p.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (row.verified) {
                        Spacer(Modifier.width(4.dp))
                        VerifiedBadge()
                    }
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
    var profiles by remember { mutableStateOf<Map<String, ChatProfile>>(emptyMap()) }
    val listState = rememberLazyListState()
    val rows = remember(messages) { buildRows(messages) }
    val canSend = !sending && draft.isNotBlank()
    var blocked by remember(thread.key) { mutableStateOf(thread.blocked) }
    val isDirect = thread.channel == ChatRepository.CHANNEL_DIRECT
    val context = LocalContext.current
    var showStickers by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<VoiceRecorder?>(null) }

    LaunchedEffect(thread.key) {
        messages = emptyList()
        profiles = emptyMap()
        while (true) {
            // Yangi yuboruvchi chiqsa, uning profilini (rasm, belgi) bir marta so'raymiz.
            val missing = messages.any { "${it.senderKind}:${it.senderId}" !in profiles }
            // Faqat oxirgi ko'rilgan xabardan keyingilarini so'raymiz (tezroq, kam trafik).
            val since = messages.filter { !it.id.startsWith("tmp_") }.maxOfOrNull { it.createdAtEpoch } ?: 0L
            ChatRepository.fetchThreadMessages(
                identity, thread.channel, thread.studentId,
                withProfiles = profiles.isEmpty() || missing,
                sinceEpoch = since
            )
                .onSuccess { (list, map) ->
                    if (list.isNotEmpty()) messages = mergeChatMessages(messages, list)
                    if (map.isNotEmpty()) profiles = profiles + map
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
        val text = draft.trim()
        if (text.isEmpty()) return
        // Tezkor yuborish: xabar darhol ko'rinadi, server javobi kelganda almashtiriladi.
        val tempId = "tmp_${System.nanoTime()}"
        val temp = ChatMessage(
            id = tempId, channel = thread.channel, studentId = thread.studentId,
            senderKind = "", senderName = "", body = text,
            createdAtEpoch = System.currentTimeMillis(), mine = true
        )
        messages = messages + temp
        draft = ""
        error = null
        scope.launch {
            ChatRepository.send(identity, thread.channel, thread.studentId, text)
                .onSuccess { msg ->
                    messages = mergeChatMessages(messages.filter { it.id != tempId }, listOf(msg))
                    ChatSeenState.markSeen(thread.key)
                }
                .onFailure {
                    messages = messages.filter { m -> m.id != tempId }
                    if (draft.isBlank()) draft = text
                    error = it.localizedMessage ?: "Xabar yuborilmadi"
                }
        }
    }

    fun sendMedia(kind: String, body: String, media: String) {
        scope.launch {
            sending = true
            ChatRepository.sendMedia(identity, thread.channel, thread.studentId, kind, body, media)
                .onSuccess { msg ->
                    messages = messages + msg
                    error = null
                    ChatSeenState.markSeen(thread.key)
                }
                .onFailure { error = it.localizedMessage ?: "Yuborilmadi" }
            sending = false
        }
    }

    fun stopRecording(sendIt: Boolean) {
        val r = recorder ?: return
        recorder = null
        if (!sendIt) {
            r.cancel()
            return
        }
        val clip = r.finish()
        if (clip == null) error = "Ovozli xabar juda qisqa"
        else sendMedia("VOICE", "🎤 Ovozli xabar ${clip.label}", clip.base64)
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                sending = true
                val b64 = withContext(Dispatchers.IO) { encodeChatImage(context, uri) }
                sending = false
                if (b64 == null) error = "Rasmni yuborib bo'lmadi"
                else sendMedia("IMAGE", "Rasm", b64)
            }
        }
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            recorder = VoiceRecorder.start(context)
            if (recorder == null) error = "Ovoz yozib bo'lmadi"
        } else {
            error = "Mikrofon ruxsati kerak"
        }
    }

    // Ovozli xabar 60 soniyadan oshmasin.
    LaunchedEffect(recorder) {
        if (recorder != null) {
            delay(60_000)
            if (recorder != null) stopRecording(true)
        }
    }

    DisposableEffect(Unit) {
        onDispose { recorder?.cancel() }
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
                if (thread.iconRes == R.drawable.teacher_owl) {
                    TeacherAvatar(size = 40.dp)
                } else if (thread.avatar.isNotBlank()) {
                    AvatarPhoto(b64 = thread.avatar, name = thread.title, size = 40.dp)
                } else {
                    Avatar(text = thread.title, size = 40.dp, iconRes = thread.iconRes)
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = thread.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = p.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (thread.verified) {
                            Spacer(Modifier.width(4.dp))
                            VerifiedBadge()
                        }
                        if (thread.key == "platform") {
                            Spacer(Modifier.width(6.dp))
                            Tag("RASMIY", PrimaryBlue)
                        }
                    }
                    Text(
                        text = thread.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = p.sub,
                        maxLines = 1
                    )
                }
                if (isDirect || thread.channel == ChatRepository.CHANNEL_PEER) {
                    PillTextButton(
                        text = if (blocked) "Blokdan chiqarish" else "Bloklash",
                        color = if (blocked) Color(0xFF16A34A) else Color(0xFFE53935)
                    ) {
                        scope.launch {
                            ChatRepository.setBlocked(identity, thread.studentId, !blocked, thread.channel)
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
                            is ChatRow.Line -> Bubble(
                                msg = row.msg,
                                showName = row.showName,
                                lastInGroup = row.lastInGroup,
                                p = p,
                                profile = profiles["${row.msg.senderKind}:${row.msg.senderId}"]
                            )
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
        } else Column(modifier = Modifier.fillMaxWidth().background(p.header)) {
            if (identity.superToken?.isNotBlank() == true && recorder == null) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(QUICK_REPLIES) { text ->
                        AssistChip(
                            onClick = { draft = text },
                            label = { Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        Surface(color = p.header) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (recorder != null) {
                    Text(
                        text = "● Ovoz yozilmoqda",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE53935),
                        modifier = Modifier.weight(1f).padding(start = 12.dp, bottom = 12.dp)
                    )
                    IconButton(onClick = { stopRecording(false) }) {
                        Icon(Icons.Default.Close, contentDescription = "Bekor qilish", tint = p.sub)
                    }
                    CircleAction(color = Color(0xFFE53935), enabled = !sending, description = "Ovozni yuborish") {
                        stopRecording(true)
                    }
                } else {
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
                    if (canSend) {
                        CircleAction(color = PrimaryBlue, enabled = true, description = "Yuborish") { send() }
                    } else {
                        IconButton(onClick = { showStickers = true }) {
                            Icon(Icons.Default.Favorite, contentDescription = "Sovg'a va stikerlar", tint = p.sub)
                        }
                        IconButton(onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text("🖼️", fontSize = 20.sp)
                        }
                        IconButton(onClick = { micPermission.launch(Manifest.permission.RECORD_AUDIO) }) {
                            Icon(Icons.Default.Mic, contentDescription = "Ovozli xabar", tint = p.sub)
                        }
                    }
                }
            }
            }
        }
    }

    if (showStickers) {
        StickerDialog(
            onDismiss = { showStickers = false },
            onPick = { st ->
                showStickers = false
                sendMedia(if (st.isGift) "GIFT" else "STICKER", "${st.emoji} ${st.label}", st.code)
            }
        )
    }
}

/** Super admin uchun tayyor javoblar. Bosilganda matn yozish maydoniga tushadi. */
private val QUICK_REPLIES = listOf(
    "To'lov tasdiqlandi ✅",
    "Rahmat, murojaatingiz ko'rib chiqildi.",
    "Savolingiz bo'lsa yozing.",
    "Iltimos, markaz ma'lumotlarini tekshirib ko'ring.",
    "Tizim yangilandi, qayta kirib ko'ring."
)

@Composable
private fun CircleAction(color: Color, enabled: Boolean, description: String, onClick: () -> Unit) {
    Surface(
        shape = CircleShape,
        color = if (enabled) color else Color.Gray.copy(alpha = 0.5f),
        modifier = Modifier
            .size(46.dp)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = description, tint = Color.White)
        }
    }
}

@Composable
private fun StickerDialog(onDismiss: () -> Unit, onPick: (ChatSticker) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sovg'a va stikerlar") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                CHAT_STICKERS.chunked(4).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth()) {
                        rowItems.forEach { st ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPick(st) }
                                    .padding(vertical = 8.dp, horizontal = 2.dp)
                            ) {
                                Text(text = st.emoji, fontSize = 30.sp)
                                Text(
                                    text = st.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Yopish") }
        }
    )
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
private fun Bubble(
    msg: ChatMessage,
    showName: Boolean,
    lastInGroup: Boolean,
    p: ChatPalette,
    profile: ChatProfile? = null
) {
    val verified = msg.verified || profile?.verified == true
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
        horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!mine) {
            if (showName) {
                if (msg.senderKind == "SUPER") {
                    Image(
                        painter = painterResource(R.drawable.support_agent),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(30.dp).clip(CircleShape).background(Color(0xFFE6EEFF))
                    )
                } else {
                    AvatarPhoto(b64 = profile?.avatar.orEmpty(), name = msg.senderName, size = 30.dp, isTeacher = msg.senderKind == "TEACHER")
                }
            } else {
                Spacer(Modifier.width(30.dp))
            }
            Spacer(Modifier.width(6.dp))
        }
        Surface(
            shape = shape,
            color = if (mine) p.mine else if (msg.senderKind == "SUPER") MaterialTheme.colorScheme.primaryContainer else p.other,
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 290.dp)
        ) {
            Column(modifier = Modifier.padding(start = 10.dp, end = 10.dp, top = 6.dp, bottom = 4.dp)) {
                if (showName && !mine) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = msg.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = nameColor(msg.senderName),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (verified) {
                            Spacer(Modifier.width(4.dp))
                            VerifiedBadge()
                        }
                    }
                }
                if (msg.kind == "GIFT" || msg.kind == "STICKER" || msg.kind == "VOICE" || msg.kind == "IMAGE") {
                    if (msg.kind == "IMAGE") {
                        ChatImageBody(msg)
                    } else if (msg.kind == "VOICE") {
                        VoiceBody(msg, mine, p)
                    } else {
                        val st = stickerFor(msg.media)
                        Text(
                            text = st.emoji,
                            fontSize = if (msg.kind == "GIFT") 44.sp else 56.sp,
                            modifier = Modifier.padding(vertical = 4.dp)
                        )
                        Text(
                            text = st.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (mine) Color.White else p.bubbleText
                        )
                    }
                    Text(
                        text = if (mine) "$timeText ✓" else timeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (mine) Color.White.copy(alpha = 0.8f) else p.time,
                        modifier = Modifier.align(Alignment.End)
                    )
                } else {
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
}

/** Ovozli xabar: ijro tugmasi va davomiylik. */
@Composable
private fun ChatImageBody(msg: ChatMessage) {
    val bmp = remember(msg.id) { base64ToImage(msg.media) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = "Rasm",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.widthIn(max = 220.dp).clip(RoundedCornerShape(12.dp))
        )
    } else {
        Text("Rasm yuklanmadi", style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun VoiceBody(msg: ChatMessage, mine: Boolean, p: ChatPalette) {
    val context = LocalContext.current
    val player = remember(msg.id) { VoicePlayer() }
    var playing by remember(msg.id) { mutableStateOf(false) }
    DisposableEffect(msg.id) {
        onDispose { player.stop() }
    }
    val tint = if (mine) Color.White else PrimaryBlue
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = CircleShape, color = if (mine) Color.White.copy(alpha = 0.22f) else PrimaryBlue.copy(alpha = 0.12f)) {
            IconButton(
                onClick = {
                    if (playing) {
                        player.stop()
                        playing = false
                    } else {
                        playing = true
                        player.play(context, msg.media) { playing = false }
                    }
                },
                modifier = Modifier.size(40.dp)
            ) {
                Icon(
                    imageVector = if (playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (playing) "To'xtatish" else "Ijro etish",
                    tint = tint
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = msg.body.removePrefix("🎤 ").ifBlank { "Ovozli xabar" },
            style = MaterialTheme.typography.bodyMedium,
            color = if (mine) Color.White else p.bubbleText
        )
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
    val spin = rememberInfiniteTransition(label = "verified_spin")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 30000, easing = LinearEasing)),
        label = "verified_angle"
    )
    Image(
        painter = painterResource(R.drawable.verified_badge),
        contentDescription = "Tasdiqlangan",
        contentScale = ContentScale.Crop,
        modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .graphicsLayer { rotationY = angle }
    )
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

/** Super Admin: foydalanuvchilar ro'yxati, ularga alohida yozish va hammaga yuborish. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuperAdminChatScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val p = remember(dark) { chatPalette(dark) }
    val scope = rememberCoroutineScope()
    val token = PortalApi.superToken.orEmpty()
    var users by remember { mutableStateOf<List<SuperChatUser>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var open by remember { mutableStateOf<SuperChatUser?>(null) }
    var showBroadcast by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var centerFilter by remember { mutableStateOf<String?>(null) }
    var kindFilter by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = open != null) { open = null }

    LaunchedEffect(token) {
        while (true) {
            ChatRepository.fetchSuperUsers(token)
                .onSuccess {
                    users = it
                    error = null
                }
                .onFailure { error = it.localizedMessage ?: "Foydalanuvchilarni yuklab bo'lmadi" }
            delay(LIST_POLL_MS)
        }
    }

    val centerOptions = remember(users) {
        users.filter { it.centerId.isNotBlank() }.distinctBy { it.centerId }.map { it.centerId to it.centerName }
            .sortedBy { it.second }
    }
    val shown = remember(users, query, centerFilter, kindFilter) {
        val q = query.trim()
        users.filter { u ->
            (centerFilter == null || u.centerId == centerFilter) &&
                (kindFilter == null || u.kind == kindFilter) &&
                (q.isEmpty() || u.name.contains(q, ignoreCase = true) || u.centerName.contains(q, ignoreCase = true))
        }
    }
    val unreadTotal = users.count { u -> u.last?.let { !it.mine && it.atEpoch > ChatSeenState.seenAt(u.key) } == true }
    val listMode = open == null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = p.bg,
        topBar = {
            if (listMode) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Super Admin xabarlari",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${users.size} ta suhbat • $unreadTotal ta yangi",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga", tint = Color.White)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White
                    ),
                    modifier = Modifier.background(Brush.horizontalGradient(listOf(Color(0xFF0B2A6F), PrimaryBlue)))
                )
            }
        },
        bottomBar = {
            if (listMode) {
                NavigationBar(containerColor = p.header) {
                    val tabs = listOf(
                        Triple("Hammasi", null as String?, Icons.Default.Groups),
                        Triple("Adminlar", "ADMIN", Icons.Default.AdminPanelSettings),
                        Triple("O'qituvchilar", "TEACHER", Icons.Default.School),
                        Triple("O'quvchilar", "PARENT", Icons.Default.Person)
                    )
                    tabs.forEach { (label, kind, icon) ->
                        NavigationBarItem(
                            selected = kindFilter == kind,
                            onClick = { kindFilter = kind },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PrimaryBlue,
                                selectedTextColor = PrimaryBlue,
                                indicatorColor = PrimaryBlue.copy(alpha = 0.14f),
                                unselectedIconColor = p.sub,
                                unselectedTextColor = p.sub
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (listMode) {
                FloatingActionButton(
                    onClick = { showBroadcast = true },
                    containerColor = PrimaryBlue,
                    contentColor = Color.White
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Hammaga yozish")
                }
            }
        }
    ) { inner ->
        Box(modifier = Modifier.fillMaxSize().padding(inner).background(p.bg)) {
            val u = open
            if (u == null) {
                Column(modifier = Modifier.fillMaxSize()) {
                    TextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Foydalanuvchi yoki markaz qidirish") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = p.sub) },
                        singleLine = true,
                        shape = RoundedCornerShape(22.dp),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = p.inputBg,
                            unfocusedContainerColor = p.inputBg,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = centerFilter == null,
                                onClick = { centerFilter = null },
                                label = { Text("Barcha markazlar") }
                            )
                        }
                        items(centerOptions, key = { it.first }) { (id, name) ->
                            FilterChip(
                                selected = centerFilter == id,
                                onClick = { centerFilter = if (centerFilter == id) null else id },
                                label = { Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                    info?.let {
                        Text(
                            text = it,
                            color = PrimaryBlue,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    error?.let {
                        Text(
                            text = it,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    LazyColumn(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        items(shown, key = { it.key }) { user ->
                            SuperUserRow(user, p, onOpen = { open = user }, onToggleVerified = {
                                scope.launch {
                                    ChatRepository.setUserVerified(token, user.key, !user.verified)
                                        .onSuccess {
                                            users = users.map { if (it.key == user.key) it.copy(verified = !user.verified) else it }
                                            info = "${user.name}: ${if (!user.verified) "galichka qo'yildi" else "galichka olib tashlandi"}"
                                        }
                                        .onFailure { error = it.localizedMessage ?: "Belgilanmadi" }
                                }
                            })
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 84.dp)
                                    .height(1.dp)
                                    .background(p.divider)
                            )
                        }
                        if (shown.isEmpty()) {
                            item {
                                Text(
                                    text = "Foydalanuvchilar topilmadi.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = p.sub,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.fillMaxWidth().padding(24.dp)
                                )
                            }
                        }
                    }
                }
            } else {
                ChatThreadView(
                    identity = ChatIdentity(centerId = u.centerId, superToken = token),
                    thread = OpenThread(
                        key = u.key,
                        channel = ChatRepository.CHANNEL_PLATFORM,
                        studentId = u.key,
                        title = u.name,
                        subtitle = u.centerName,
                        verified = u.verified,
                        avatar = u.avatar,
                        iconRes = if (u.kind == "TEACHER") R.drawable.teacher_owl else null
                    ),
                    p = p,
                    onBack = { open = null }
                )
            }
        }
    }

    if (showBroadcast) {
        AlertDialog(
            onDismissRequest = { if (!sending) showBroadcast = false },
            title = { Text("Hammaga xabar") },
            text = {
                TextField(
                    value = draft,
                    onValueChange = { if (it.length <= ChatRepository.MAX_LEN) draft = it },
                    placeholder = { Text("Barcha foydalanuvchilarga yuboriladigan xabar") },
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
                            ChatRepository.broadcastSuper(token, text)
                                .onSuccess { count ->
                                    draft = ""
                                    showBroadcast = false
                                    info = "$count ta foydalanuvchiga yuborildi"
                                }
                                .onFailure { error = it.localizedMessage ?: "Yuborilmadi" }
                            sending = false
                        }
                    }
                ) { Text("Yuborish") }
            },
            dismissButton = {
                TextButton(onClick = { showBroadcast = false }) { Text("Bekor qilish") }
            }
        )
    }
}

@Composable
private fun SuperUserRow(user: SuperChatUser, p: ChatPalette, onOpen: () -> Unit, onToggleVerified: () -> Unit) {
    val kindLabel = when (user.kind) {
        "ADMIN" -> "Administrator"
        "TEACHER" -> "O'qituvchi"
        else -> "O'quvchi"
    }
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AvatarPhoto(b64 = user.avatar, name = user.name, size = 46.dp, isTeacher = user.kind == "TEACHER")
        Spacer(Modifier.width(12.dp))
        val unread = user.last?.let { !it.mine && it.atEpoch > ChatSeenState.seenAt(user.key) } == true
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = user.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (unread) FontWeight.Bold else FontWeight.SemiBold,
                    color = p.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (user.verified) {
                    Spacer(Modifier.width(4.dp))
                    VerifiedBadge()
                }
            }
            Text(
                text = "${user.centerName} · $kindLabel",
                style = MaterialTheme.typography.bodySmall,
                color = p.sub,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            user.last?.let {
                Text(
                    text = (if (it.mine) "Siz: " else "") + it.body,
                    style = MaterialTheme.typography.bodySmall,
                    color = p.sub,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = listTime(user.last?.atEpoch ?: 0L),
                style = MaterialTheme.typography.labelSmall,
                color = if (unread) PrimaryBlue else p.sub
            )
            if (unread) {
                Spacer(Modifier.height(4.dp))
                Box(Modifier.size(10.dp).clip(CircleShape).background(PrimaryBlue))
            }
        }
        if (user.kind != "ADMIN") {
            TextButton(onClick = onToggleVerified) {
                Text(if (user.verified) "Olib tashlash" else "Galichka", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}
