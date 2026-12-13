package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** Eksport davri. from/to = null bo'lsa — markaz ochilganidan bugungacha (hammasi). */
data class ExportPeriod(val from: String?, val to: String?)

private const val DAY_PATTERN = "yyyy-MM-dd"

private fun lastDayOfMonth(monthKey: String): String = runCatching {
    val cal = Calendar.getInstance()
    cal.time = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return@runCatching "$monthKey-28"
    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    SimpleDateFormat(DAY_PATTERN, Locale.US).format(cal.time)
}.getOrDefault("$monthKey-28")

/** DatePicker UTC polunoch millisekundini beradi: sanani UTC bo'yicha o'giramiz. */
private fun dayToMillis(day: String): Long = runCatching {
    SimpleDateFormat(DAY_PATTERN, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        .parse(day)?.time
}.getOrNull() ?: System.currentTimeMillis()

private fun millisToDay(millis: Long): String =
    SimpleDateFormat(DAY_PATTERN, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(Date(millis))

/** Tanlangan davr matni: "Hammasi" yoki "2026-12-01 — 2026-12-13". */
fun exportPeriodLabel(period: ExportPeriod?): String =
    if (period?.from == null || period.to == null) "Hammasi (markaz ochilganidan)" else "${period.from} — ${period.to}"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExportPeriodDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (ExportPeriod) -> Unit,
    confirmLabel: String = "Yuklab olish",
    showSaveNote: Boolean = true
) {
    val today = MainViewModel.todayDate()
    val thisMonth = MainViewModel.currentMonthKey()
    val prevMonth = MainViewModel.shiftMonthString(thisMonth, -1)

    var preset by remember { mutableStateOf("ALL") }
    var fromText by remember { mutableStateOf("$thisMonth-01") }
    var toText by remember { mutableStateOf(today) }
    // null = kalendar yopiq; true = boshlanish sanasi; false = tugash sanasi
    var pickingFrom by remember { mutableStateOf<Boolean?>(null) }

    fun applyPreset(key: String) {
        preset = key
        when (key) {
            "THIS_MONTH" -> { fromText = "$thisMonth-01"; toText = today }
            "PREV_MONTH" -> { fromText = "$prevMonth-01"; toText = lastDayOfMonth(prevMonth) }
            "LAST_30" -> { fromText = MainViewModel.shiftDateString(today, -29); toText = today }
            else -> Unit
        }
    }

    pickingFrom?.let { isFrom ->
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = dayToMillis(if (isFrom) fromText else toText)
        )
        DatePickerDialog(
            onDismissRequest = { pickingFrom = null },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        val day = millisToDay(ms)
                        if (isFrom) fromText = day else toText = day
                        preset = "CUSTOM"
                    }
                    pickingFrom = null
                }) { Text("Tanlash") }
            },
            dismissButton = {
                TextButton(onClick = { pickingFrom = null }) { Text("Bekor qilish") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    val rangeOk = fromText <= toText
    val canConfirm = preset == "ALL" || rangeOk

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "Hammasi",
                        "THIS_MONTH" to "Shu oy",
                        "PREV_MONTH" to "O'tgan oy",
                        "LAST_30" to "Oxirgi 30 kun",
                        "CUSTOM" to "Maxsus"
                    ).forEach { (key, chipText) ->
                        FilterChip(
                            selected = preset == key,
                            onClick = { applyPreset(key) },
                            label = { Text(chipText) }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (preset == "ALL") {
                    Text(
                        text = "Markaz ochilgan kundan boshlab bugungacha bo'lgan barcha ma'lumotlar.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Boshlanish: $fromText", modifier = Modifier.weight(1f))
                        TextButton(onClick = { pickingFrom = true }) { Text("Kalendar") }
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Tugash: $toText", modifier = Modifier.weight(1f))
                        TextButton(onClick = { pickingFrom = false }) { Text("Kalendar") }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (rangeOk) "Tanlangan davr: $fromText — $toText"
                        else "Boshlanish sanasi tugashdan keyin bo'lishi mumkin emas.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (showSaveNote) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Fayl Downloads/Talim Nazorati papkasiga saqlanadi.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                modifier = Modifier.testTag("export_period_confirm"),
                onClick = {
                    if (preset == "ALL") onConfirm(ExportPeriod(null, null))
                    else onConfirm(ExportPeriod(fromText, toText))
                }
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Bekor qilish") }
        }
    )
}
