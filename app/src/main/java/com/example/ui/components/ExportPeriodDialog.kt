package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** Eksport davri. from/to = null bo'lsa — markaz ochilganidan bugungacha (hammasi). */
data class ExportPeriod(val from: String?, val to: String?)

private const val DAY_PATTERN = "yyyy-MM-dd"

fun isValidExportDay(value: String): Boolean {
    if (value.length != 10) return false
    return runCatching {
        SimpleDateFormat(DAY_PATTERN, Locale.US).apply { isLenient = false }.parse(value)
    }.isSuccess
}

private fun lastDayOfMonth(monthKey: String): String = runCatching {
    val cal = Calendar.getInstance()
    cal.time = SimpleDateFormat("yyyy-MM", Locale.US).parse(monthKey) ?: return@runCatching "$monthKey-28"
    cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
    SimpleDateFormat(DAY_PATTERN, Locale.US).format(cal.time)
}.getOrDefault("$monthKey-28")

/** Tanlangan davr matni: "Hammasi", "2026-12-01 — 2026-12-13" va h.k. */
fun exportPeriodLabel(period: ExportPeriod?): String =
    if (period?.from == null || period.to == null) "Hammasi (markaz ochilganidan)" else "${period.from} — ${period.to}"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExportPeriodDialog(
    title: String,
    onDismiss: () -> Unit,
    onConfirm: (ExportPeriod) -> Unit
) {
    val today = MainViewModel.todayDate()
    val thisMonth = MainViewModel.currentMonthKey()
    val prevMonth = MainViewModel.shiftMonthString(thisMonth, -1)

    var preset by remember { mutableStateOf("ALL") }
    var fromText by remember { mutableStateOf("$thisMonth-01") }
    var toText by remember { mutableStateOf(today) }

    fun applyPreset(key: String) {
        preset = key
        when (key) {
            "THIS_MONTH" -> { fromText = "$thisMonth-01"; toText = today }
            "PREV_MONTH" -> { fromText = "$prevMonth-01"; toText = lastDayOfMonth(prevMonth) }
            "LAST_30" -> { fromText = MainViewModel.shiftDateString(today, -29); toText = today }
            else -> Unit
        }
    }

    val fromOk = isValidExportDay(fromText)
    val toOk = isValidExportDay(toText)
    val rangeOk = fromOk && toOk && fromText <= toText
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
                    ).forEach { (key, text) ->
                        FilterChip(
                            selected = preset == key,
                            onClick = { applyPreset(key) },
                            label = { Text(text) }
                        )
                    }
                }
                if (preset != "ALL") {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = fromText,
                        onValueChange = { fromText = it.trim(); preset = "CUSTOM" },
                        label = { Text("Boshlanish (yyyy-MM-dd)") },
                        singleLine = true,
                        isError = !fromOk,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = toText,
                        onValueChange = { toText = it.trim(); preset = "CUSTOM" },
                        label = { Text("Tugash (yyyy-MM-dd)") },
                        singleLine = true,
                        isError = !toOk,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            !fromOk || !toOk -> "Sanani yyyy-MM-dd ko'rinishida kiriting, masalan 2026-12-01."
                            fromText > toText -> "Boshlanish sanasi tugashdan keyin bo'lishi mumkin emas."
                            else -> "Tanlangan davr: ${fromText} — ${toText}"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Markaz ochilgan kundan boshlab bugungacha bo'lgan barcha ma'lumotlar.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canConfirm,
                onClick = {
                    if (preset == "ALL") onConfirm(ExportPeriod(null, null))
                    else onConfirm(ExportPeriod(fromText, toText))
                }
            ) { Text("Yuklab olish") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Bekor qilish") }
        }
    )
}
