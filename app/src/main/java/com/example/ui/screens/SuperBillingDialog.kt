package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.remote.BillingRepository
import com.example.ui.components.CleanCard
import com.example.ui.components.ModernPrimaryButton
import com.example.ui.components.formatSoum
import kotlinx.coroutines.launch

/** Super admin: tariflar, Uzum karta va to'lov so'rovlari (chek bilan) boshqaruvi. */
@Composable
fun SuperBillingDialog(
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var billing by remember { mutableStateOf<BillingRepository.SuperBilling?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var cardNumber by remember { mutableStateOf("") }
    var cardHolder by remember { mutableStateOf("") }
    var cardLoaded by remember { mutableStateOf(false) }
    var tariffDraft by remember { mutableStateOf<BillingRepository.Tariff?>(null) }
    var creatingTariff by remember { mutableStateOf(false) }
    var receiptRequestId by remember { mutableStateOf<String?>(null) }
    var receiptData by remember { mutableStateOf("") }

    LaunchedEffect(refreshTick) {
        BillingRepository.fetchSuper()
            .onSuccess {
                billing = it
                if (!cardLoaded) {
                    cardNumber = it.cardNumber
                    cardHolder = it.cardHolder
                    cardLoaded = true
                }
            }
            .onFailure { onShowMessage(it.localizedMessage ?: "Ma'lumotni yuklab bo'lmadi.") }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Yopish")
                    }
                    Text(
                        "Tariflar va to'lovlar",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { refreshTick++ }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Yangilash")
                    }
                }

                val b = billing
                if (b == null) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp, 4.dp, 12.dp, 32.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Uzum karta", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = cardNumber,
                                    onValueChange = { cardNumber = it.filter { ch -> ch.isDigit() || ch == ' ' }.take(19) },
                                    label = { Text("Karta raqami (16 ta)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = cardHolder,
                                    onValueChange = { cardHolder = it.take(80) },
                                    label = { Text("Karta egasi") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(Modifier.height(8.dp))
                                ModernPrimaryButton(
                                    text = "Kartani saqlash",
                                    onClick = {
                                        scope.launch {
                                            BillingRepository.saveCard(cardNumber, cardHolder)
                                                .onSuccess { onShowMessage("Karta saqlandi."); refreshTick++ }
                                                .onFailure { onShowMessage(it.localizedMessage ?: "Saqlashda xatolik.") }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Tariflar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { creatingTariff = true }) { Text("+ Yangi tarif") }
                            }
                        }
                        items(b.tariffs, key = { it.id }) { t ->
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = t.name + if (t.isFree) " (bepul)" else "",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    "${formatSoum(t.priceUzs.toDouble())} • ${t.maxStudents} o'quvchi • ${t.durationDays} kun" +
                                        if (!t.active) " • yashirilgan" else "",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (t.features.isNotBlank()) {
                                    Text(t.features, style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { tariffDraft = t }) { Text("Tahrirlash") }
                                    if (!t.isFree && t.active) {
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                BillingRepository.deactivateTariff(t.id)
                                                    .onSuccess { onShowMessage("Tarif yashirildi."); refreshTick++ }
                                                    .onFailure { onShowMessage(it.localizedMessage ?: "Xatolik.") }
                                            }
                                        }) { Text("Yashirish") }
                                    }
                                }
                            }
                        }

                        item {
                            Text("To'lov so'rovlari", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (b.requests.isEmpty()) {
                            item { Text("So'rovlar yo'q.", style = MaterialTheme.typography.bodySmall) }
                        }
                        items(b.requests, key = { it.id }) { r ->
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Text(r.centerName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${r.planName} • ${formatSoum(r.amountUzs.toDouble())} • ${statusLabel(r.status)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (r.reference.isNotBlank()) {
                                    Text("Tranzaksiya: ${r.reference}", style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (r.hasReceipt) {
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                BillingRepository.fetchReceipt(r.id)
                                                    .onSuccess { receiptData = it; receiptRequestId = r.id }
                                                    .onFailure { onShowMessage(it.localizedMessage ?: "Chekni yuklab bo'lmadi.") }
                                            }
                                        }) { Text("Chekni ko'rish") }
                                    }
                                    if (r.status == "PENDING") {
                                        ModernPrimaryButton(
                                            text = "Tasdiqlash",
                                            onClick = {
                                                scope.launch {
                                                    BillingRepository.decide(r.id, true)
                                                        .onSuccess { onShowMessage("Tasdiqlandi, tarif faollashdi."); refreshTick++ }
                                                        .onFailure { onShowMessage(it.localizedMessage ?: "Xatolik.") }
                                                }
                                            }
                                        )
                                        OutlinedButton(onClick = {
                                            scope.launch {
                                                BillingRepository.decide(r.id, false)
                                                    .onSuccess { onShowMessage("So'rov rad etildi."); refreshTick++ }
                                                    .onFailure { onShowMessage(it.localizedMessage ?: "Xatolik.") }
                                            }
                                        }) { Text("Rad etish") }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Tarif tahriri (yangi yoki mavjud)
    if (creatingTariff || tariffDraft != null) {
        TariffEditorDialog(
            initial = tariffDraft,
            onDismiss = { creatingTariff = false; tariffDraft = null },
            onSave = { t ->
                scope.launch {
                    BillingRepository.saveTariff(
                        id = t.id.ifBlank { null },
                        name = t.name,
                        priceUzs = t.priceUzs,
                        maxStudents = t.maxStudents,
                        durationDays = t.durationDays,
                        features = t.features,
                        isFree = t.isFree,
                        active = t.active
                    ).onSuccess {
                        creatingTariff = false
                        tariffDraft = null
                        onShowMessage("Tarif saqlandi.")
                        refreshTick++
                    }.onFailure { onShowMessage(it.localizedMessage ?: "Tarifni saqlab bo'lmadi.") }
                }
            }
        )
    }

    // Chekni ko'rish
    if (receiptRequestId != null && receiptData.isNotBlank()) {
        val bitmap = remember(receiptData) {
            runCatching {
                val bytes = Base64.decode(receiptData.substringAfter(","), Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        }
        AlertDialog(
            onDismissRequest = { receiptRequestId = null; receiptData = "" },
            title = { Text("To'lov cheki") },
            text = {
                if (bitmap != null) {
                    Image(bitmap = bitmap, contentDescription = "Chek", modifier = Modifier.fillMaxWidth())
                } else {
                    Text("Chekni ko'rsatib bo'lmadi.")
                }
            },
            confirmButton = {
                TextButton(onClick = { receiptRequestId = null; receiptData = "" }) { Text("Yopish") }
            }
        )
    }
}

@Composable
private fun TariffEditorDialog(
    initial: BillingRepository.Tariff?,
    onDismiss: () -> Unit,
    onSave: (BillingRepository.Tariff) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var price by remember { mutableStateOf(initial?.priceUzs?.toString().orEmpty()) }
    var students by remember { mutableStateOf(initial?.maxStudents?.toString() ?: "30") }
    var days by remember { mutableStateOf(initial?.durationDays?.toString() ?: "30") }
    var features by remember { mutableStateOf(initial?.features.orEmpty()) }
    var isFree by remember { mutableStateOf(initial?.isFree == true) }
    var active by remember { mutableStateOf(initial?.active != false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Yangi tarif" else "Tarifni tahrirlash") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Nomi") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = price, onValueChange = { price = it.filter(Char::isDigit).take(12) }, label = { Text("Narxi (so'm)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = students, onValueChange = { students = it.filter(Char::isDigit).take(6) }, label = { Text("O'quvchi limiti") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = days, onValueChange = { days = it.filter(Char::isDigit).take(4) }, label = { Text("Muddat (kun)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = features, onValueChange = { features = it.take(2000) }, label = { Text("Xususiyatlar") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Bepul tarif (FREE)", modifier = Modifier.weight(1f))
                    Switch(checked = isFree, onCheckedChange = { isFree = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Faol", modifier = Modifier.weight(1f))
                    Switch(checked = active, onCheckedChange = { active = it })
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val limit = students.toLongOrNull() ?: 0L
                val duration = if (isFree) 0L else days.toLongOrNull() ?: 0L
                when {
                    name.isBlank() -> error = "Nomini kiriting."
                    limit < 1 -> error = "O'quvchi limitini kiriting."
                    !isFree && duration < 1 -> error = "Muddatni kun bilan kiriting."
                    else -> onSave(
                        BillingRepository.Tariff(
                            id = initial?.id.orEmpty(),
                            name = name,
                            priceUzs = if (isFree) 0L else price.toLongOrNull() ?: 0L,
                            maxStudents = limit,
                            durationDays = duration,
                            features = features,
                            isFree = isFree,
                            active = active
                        )
                    )
                }
            }) { Text("Saqlash") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Bekor qilish") } }
    )
}
