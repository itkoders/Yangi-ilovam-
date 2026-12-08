package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import com.example.data.remote.BillingRepository
import com.example.data.remote.ChatIdentity
import com.example.ui.components.CleanCard
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.ModernSecondaryButton
import com.example.ui.components.StatusPill
import com.example.ui.components.formatSoum
import com.example.ui.viewmodel.SessionData
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Admin uchun pastdagi "Profil" tabi: markaz, tarif va to'lov.
 * Tarif narxi, limiti va muddatini faqat super admin belgilaydi.
 * Admin tarifni tanlab, Uzum kartaga to'laydi va chek yuboradi.
 */
@Composable
fun CenterProfileScreen(
    data: SessionData,
    identity: ChatIdentity,
    onSaveCenter: (name: String, parentPortal: Boolean) -> Unit,
    onSyncAllPortals: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val center = data.center
    val scope = rememberCoroutineScope()
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    var centerName by remember(center.name) { mutableStateOf(center.name) }
    var parentPortal by remember(center.parentPortalEnabled) { mutableStateOf(center.parentPortalEnabled) }

    var billing by remember { mutableStateOf<BillingRepository.CenterBilling?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var showPayDialog by remember { mutableStateOf(false) }

    var approvedPlanNotice by remember { mutableStateOf<String?>(null) }
    var knownPendingIds by remember { mutableStateOf(setOf<String>()) }

    LaunchedEffect(refreshTick) {
        BillingRepository.fetchCenter(identity)
            .onSuccess { nb ->
                // Ko'rib chiqilayotgan so'rov tasdiqlangan bo'lsa, tabriklash
                val approved = nb.requests.firstOrNull { it.status == "APPROVED" && it.id in knownPendingIds }
                if (approved != null) approvedPlanNotice = approved.planName
                knownPendingIds = nb.requests.filter { it.status == "PENDING" }.map { it.id }.toSet()
                billing = nb
            }
            .onFailure { onShowMessage(it.localizedMessage ?: "Tarif ma'lumotini yuklab bo'lmadi.") }
    }

    // So'rov kutilayotgan bo'lsa, har 60 soniyada yangilanadi
    LaunchedEffect(billing?.hasPending) {
        if (billing?.hasPending == true) {
            while (true) {
                kotlinx.coroutines.delay(60_000L)
                refreshTick++
            }
        }
    }

    approvedPlanNotice?.let { plan ->
        AlertDialog(
            onDismissRequest = { approvedPlanNotice = null },
            title = { Text("Tabriklaymiz!") },
            text = { Text("$plan tarifi faollashtirildi. Endi markaz yangi limitlar bilan ishlaydi.") },
            confirmButton = { TextButton(onClick = { approvedPlanNotice = null }) { Text("Ajoyib") } }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("Markaz tarifi", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val b = billing
                InfoRow("Tarif", b?.plan?.ifBlank { "—" } ?: center.plan.ifBlank { "—" })
                InfoRow(
                    "Muddati",
                    when {
                        b == null -> "—"
                        b.planExpiresAt <= 0L -> "Muddatsiz"
                        else -> formatDate(b.planExpiresAt)
                    }
                )
                if (b != null && b.planExpiresAt > 0L) {
                    val nowSec = remember(b.planExpiresAt) { System.currentTimeMillis() / 1000L }
                    val daysLeft = ((b.planExpiresAt - nowSec) / 86400L).coerceAtLeast(0L)
                    val warn = daysLeft <= 7L
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (daysLeft == 0L) "Muddat tugadi, bepul tarifga qaytadi" else "$daysLeft kun qoldi",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (warn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
                InfoRow("O'quvchi limiti", "${data.students.size} / ${b?.maxStudents ?: center.maxStudents}")
                InfoRow("O'qituvchilar", "${data.teachers.size} ta")
                InfoRow("Guruhlar", "${data.groups.size} ta")
            }
        }

        item {
            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Tarif rejalari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Narx, limit va muddatni super admin belgilaydi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val paid = billing?.tariffs.orEmpty()
                if (paid.isEmpty()) {
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Text("Hozircha pulli tariflar yo'q.", style = MaterialTheme.typography.bodySmall)
                    }
                } else {
                    paid.forEach { t -> TariffCard(t = t, currentPlanName = billing?.plan.orEmpty()) }
                }
                if (billing?.hasPending == true) {
                    Text(
                        "Oldingi to'lov so'rovi tekshirilmoqda. Tasdiqlangach yangi so'rov yuborishingiz mumkin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ModernPrimaryButton(
                    text = "Tarif uchun to'lov yuborish",
                    onClick = { showPayDialog = true },
                    enabled = paid.isNotEmpty() && billing?.hasPending == false,
                    modifier = Modifier.fillMaxWidth().testTag("center_billing_pay_btn")
                )
            }
        }

        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("To'lov uchun Uzum karta", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                val card = billing?.cardNumber.orEmpty()
                Text(
                    text = if (card.isBlank()) "Karta ma'lumoti hali kiritilmagan." else formatCard(card),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (!billing?.cardHolder.isNullOrBlank()) {
                    Text(billing?.cardHolder.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                }
                Spacer(Modifier.height(6.dp))
                if (card.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(card))
                            onShowMessage("Karta raqami nusxalandi.")
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Karta raqamini nusxalash") }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Tarifni shu kartaga o'tkazing, so'ng chekni (yoki tranzaksiya raqamini) yuboring.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("To'lov so'rovlari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                val reqs = billing?.requests.orEmpty()
                if (reqs.isEmpty()) {
                    Text("Hali so'rov yuborilmagan.", style = MaterialTheme.typography.bodySmall)
                } else {
                    reqs.forEach { r ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(r.planName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${formatSoum(r.amountUzs.toDouble())} • ${formatDate(r.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            StatusPill(
                                text = statusLabel(r.status),
                                containerColor = statusColor(r.status),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        HorizontalDivider()
                    }
                }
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

    if (showPayDialog) {
        val paidTariffs = billing?.tariffs.orEmpty()
        PaymentRequestDialog(
            tariffs = paidTariffs,
            onDismiss = { showPayDialog = false },
            onSubmit = { planId, reference, receiptDataUrl ->
                scope.launch {
                    BillingRepository.submitRequest(identity, planId, reference, receiptDataUrl)
                        .onSuccess {
                            showPayDialog = false
                            onShowMessage("To'lov so'rovi yuborildi. Super admin tekshirgach tarif faollashadi.")
                            refreshTick++
                        }
                        .onFailure { onShowMessage(it.localizedMessage ?: "So'rovni yuborib bo'lmadi.") }
                }
            }
        )
    }
}

@Composable
private fun PaymentRequestDialog(
    tariffs: List<BillingRepository.Tariff>,
    onDismiss: () -> Unit,
    onSubmit: (planId: String, reference: String, receiptDataUrl: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedId by remember { mutableStateOf((tariffs.firstOrNull { it.recommended } ?: tariffs.firstOrNull())?.id.orEmpty()) }
    var reference by remember { mutableStateOf("") }
    var receipt by remember { mutableStateOf("") }
    var processing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            processing = true
            val result = compressReceipt(context, uri)
            processing = false
            if (result == null) error = "Chek rasmini o'qib bo'lmadi."
            else { receipt = result; error = null }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!processing) onDismiss() },
        title = { Text("To'lov so'rovi") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tarifni tanlang:", style = MaterialTheme.typography.labelLarge)
                tariffs.forEach { t ->
                    val picked = selectedId == t.id
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable { selectedId = t.id },
                        shape = RoundedCornerShape(12.dp),
                        color = if (picked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (picked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = picked, onClick = { selectedId = t.id })
                            Text(
                                "${t.name}${if (t.recommended) " ★" else ""} — ${formatSoum(t.priceUzs.toDouble())}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (picked) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = reference,
                    onValueChange = { reference = it.take(120) },
                    label = { Text("Tranzaksiya raqami (ixtiyoriy)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { picker.launch("image/*") },
                    enabled = !processing,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (receipt.isBlank()) "Chek rasmini tanlash" else "Chek tanlandi ✓ (almashtirish)")
                }
                if (processing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !processing && selectedId.isNotBlank() && (reference.isNotBlank() || receipt.isNotBlank()),
                onClick = { onSubmit(selectedId, reference, receipt) }
            ) { Text("Yuborish") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !processing) { Text("Bekor qilish") }
        }
    )
}

/** Rasmni kichraytirib, JPEG data URL ko'rinishiga keltiradi (Neon hajmini tejash uchun). */
private suspend fun compressReceipt(context: Context, uri: Uri): String? = withContext(Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (bounds.outWidth / sample > 1400 || bounds.outHeight / sample > 1400) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val bitmap: Bitmap = context.contentResolver.openInputStream(uri)
            ?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return@runCatching null
        var quality = 82
        var bytes: ByteArray
        var encoded: String
        do {
            val bos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, bos)
            bytes = bos.toByteArray()
            encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            quality -= 12
        } while (encoded.length > 1_300_000 && quality > 20)
        bitmap.recycle()
        if (encoded.length > 1_300_000) null else "data:image/jpeg;base64,$encoded"
    }.getOrNull()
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

internal fun formatDate(epochSec: Long): String =
    SimpleDateFormat("dd.MM.yyyy", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("Asia/Tashkent") }
        .format(Date(epochSec * 1000L))

internal fun formatCard(number: String): String =
    number.chunked(4).joinToString(" ")

internal fun statusLabel(status: String): String = when (status) {
    "PENDING" -> "Kutilmoqda"
    "APPROVED" -> "Tasdiqlangan"
    "REJECTED" -> "Rad etilgan"
    else -> status
}

@Composable
internal fun statusColor(status: String): androidx.compose.ui.graphics.Color = when (status) {
    "APPROVED" -> MaterialTheme.colorScheme.primaryContainer
    "REJECTED" -> MaterialTheme.colorScheme.errorContainer
    else -> MaterialTheme.colorScheme.secondaryContainer
}

/** Tarif kartochkasi: narx, limit, muddat, xususiyatlar va joriy tarif belgisi. */
@Composable
internal fun TariffCard(
    t: BillingRepository.Tariff,
    currentPlanName: String,
    modifier: Modifier = Modifier
) {
    val isCurrent = currentPlanName.equals(t.name, ignoreCase = true)
    val perStudent = if (t.maxStudents > 0) t.priceUzs / t.maxStudents else 0L
    val features = t.features.split('\n', ';').map { it.trim() }.filter { it.isNotEmpty() }
    val accent = if (isCurrent) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(accent, accent.copy(alpha = 0.55f))
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            t.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        if (t.recommended) {
                            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.22f)) {
                                Text(
                                    "Tavsiya etiladi",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.width(6.dp))
                        }
                        if (isCurrent) {
                            Surface(shape = RoundedCornerShape(50), color = Color.White.copy(alpha = 0.22f)) {
                                Text(
                                    "Joriy tarif",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        formatSoum(t.priceUzs.toDouble()),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    StatChip(label = "O'quvchi", value = "${t.maxStudents}", modifier = Modifier.weight(1f))
                    StatChip(label = "Muddat", value = "${t.durationDays} kun", modifier = Modifier.weight(1f))
                    StatChip(label = "1 o'quvchi", value = formatSoum(perStudent.toDouble()), modifier = Modifier.weight(1f))
                }
                if (features.isNotEmpty()) {
                    features.forEach { f ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("✓", color = accent, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text(f, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                if (!t.active) {
                    Text("Yashirilgan tarif", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
