package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.model.GroupComparisonStat
import com.example.domain.model.StudentAnalytics
import com.example.domain.model.StudentRecord
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.ErrorContainer
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryContainerBlue
import com.example.ui.theme.SecondarySky
import com.example.ui.theme.SuccessContainer
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.TabularNumberStyle
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningContainer
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.SessionData
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaschAnalysisScreen(
    data: SessionData,
    onSelectTest: (String) -> Unit
) {
    val analysis = data.selectedRaschAnalysis
    var testMenuOpen by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Text("1PL IRT Rasch Statistik Tahlili (JMLE)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                if (data.tests.isEmpty()) {
                    Text("Tahlil qilish uchun test yarating.", style = MaterialTheme.typography.bodySmall)
                } else {
                    val activeTest = data.tests.firstOrNull { it.id == analysis?.testId } ?: data.tests.first()
                    ExposedDropdownMenuBox(expanded = testMenuOpen, onExpandedChange = { testMenuOpen = !testMenuOpen }) {
                        OutlinedTextField(
                            value = activeTest.title,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Tahlil qilinadigan test") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = testMenuOpen) },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled = true)
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = testMenuOpen, onDismissRequest = { testMenuOpen = false }) {
                            data.tests.forEach { t ->
                                DropdownMenuItem(
                                    text = { Text("${t.title} (${t.questionCount} savol)") },
                                    onClick = { onSelectTest(t.id); testMenuOpen = false }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (analysis == null) {
            item {
                EmptyStateCard(
                    title = "Rasch tahlili mavjud emas",
                    subtitle = "Test va topshiriqlar kiritilgandan so'ng Theta, Difficulty va MNSQ hisoblanadi."
                )
            }
        } else {
            // Reliability & Calibration Warnings
            item {
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = if (analysis.isReliable) "Statistik ishonchli" else "Ma'lumot yetarli emas",
                            containerColor = if (analysis.isReliable) SuccessContainer else WarningContainer,
                            contentColor = if (analysis.isReliable) SuccessGreen else WarningAmber
                        )
                        StatusPill(
                            text = if (analysis.isCalibratedOnCommonScale) "Umumiy shkala (Anchor)" else "Kalibrlanmagan",
                            containerColor = if (analysis.isCalibratedOnCommonScale) PrimaryContainerBlue else ErrorContainer,
                            contentColor = if (analysis.isCalibratedOnCommonScale) PrimaryBlue else ErrorRed
                        )
                    }
                    if (analysis.warnings.isNotEmpty()) {
                        Spacer(Modifier.height(10.dp))
                        analysis.warnings.forEach { warn ->
                            Surface(
                                color = WarningContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = WarningAmber)
                                    Spacer(Modifier.width(8.dp))
                                    Text(warn, style = MaterialTheme.typography.bodySmall, color = WarningAmber)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "JMLE iteratsiyalar: ${analysis.iterationsUsed}",
                        style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Person Abilities (Theta)
            item {
                SectionHeader(
                    title = "O'quvchilarning qobiliyati (Theta)",
                    countText = "${analysis.persons.size} nafar"
                )
            }
            if (analysis.persons.isEmpty()) {
                item {
                    Text("Ushbu test bo'yicha hali topshiriqlar yo'q.", style = MaterialTheme.typography.bodySmall)
                }
            } else {
                items(analysis.persons, key = { it.studentId }) { p ->
                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Natija: ${p.rawScore}/${p.totalItems} • ${p.abilityLevelUz}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusPill(
                                text = String.format(Locale.US, "θ = %.2f", p.theta),
                                containerColor = PrimaryContainerBlue,
                                contentColor = PrimaryBlue
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = String.format(
                                Locale.US,
                                "SE: %.2f  |  Infit MNSQ: %.2f  |  Outfit MNSQ: %.2f%s",
                                p.standardError,
                                p.infitMnsq,
                                p.outfitMnsq,
                                if (p.extremeScore) "  |  Ekstremal ball" else ""
                            ),
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle)
                        )
                    }
                }
            }

            // Item Difficulty & Fit
            item {
                Spacer(Modifier.height(4.dp))
                SectionHeader(
                    title = "Savollarning qiyinlik va moslik tahlili",
                    countText = "${analysis.items.size} ta"
                )
            }
            items(analysis.items, key = { it.questionIndex }) { itemMetric ->
                val fitOk = itemMetric.fitStatusUz.startsWith("Mos (")
                CleanCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${itemMetric.questionIndex}-savol: ${itemMetric.questionText.take(60)}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "To'g'ri yechganlar: %.0f%%  •  SE: %.2f%s",
                                    itemMetric.correctRatio * 100.0,
                                    itemMetric.standardError,
                                    if (itemMetric.isAnchored) "  •  Anchor: ${itemMetric.anchorId}" else ""
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = String.format(Locale.US, "b = %.2f", itemMetric.difficulty),
                            containerColor = PrimaryContainerBlue,
                            contentColor = PrimaryBlue
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = String.format(Locale.US, "Infit: %.2f  |  Outfit: %.2f", itemMetric.infitMnsq, itemMetric.outfitMnsq),
                            style = MaterialTheme.typography.bodySmall.merge(TabularNumberStyle)
                        )
                        StatusPill(
                            text = itemMetric.fitStatusUz,
                            containerColor = if (fitOk) SuccessContainer else WarningContainer,
                            contentColor = if (fitOk) SuccessGreen else WarningAmber
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RankingScreen(
    data: SessionData,
    onOpenStudent: (String) -> Unit
) {
    var selectedGroupFilter by remember { mutableStateOf<String?>(null) }

    val ranked = remember(data.studentAnalytics, selectedGroupFilter) {
        data.studentAnalytics
            .filter { selectedGroupFilter == null || it.student.groupId == selectedGroupFilter }
            .sortedByDescending { it.overallRatingScore }
    }
    val groupStats = remember(data.groups, data.studentAnalytics) {
        MainViewModel.computeGroupComparisonStats(data.groups, data.studentAnalytics)
    }
    val topScore = ranked.firstOrNull()?.overallRatingScore ?: 0.0

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            RankingHero(
                weightsText = "Test ${data.center.testWeight}% • Davomat ${data.center.attendanceWeight}% • Uy vazifasi ${data.center.homeworkWeight}%",
                studentCount = ranked.size,
                topScore = topScore
            )
        }

        if (data.groups.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FlowRow(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = selectedGroupFilter == null,
                            onClick = { selectedGroupFilter = null },
                            label = { Text("Barcha guruhlar") }
                        )
                        data.groups.forEach { g ->
                            FilterChip(
                                selected = selectedGroupFilter == g.id,
                                onClick = { selectedGroupFilter = g.id },
                                label = { Text(g.name) }
                            )
                        }
                    }
                }
            }
        }

        if (groupStats.isNotEmpty()) {
            item { GroupStatsStrip(groupStats) }
        }

        if (ranked.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "Reyting jadvali bo'sh",
                    subtitle = "O'quvchilar va natijalar qo'shilganda reyting avtomatik hisoblanadi."
                )
            }
        } else {
            if (ranked.size >= 3) {
                item {
                    RankingPodium(
                        first = ranked[0],
                        second = ranked[1],
                        third = ranked[2],
                        onOpenStudent = onOpenStudent
                    )
                }
            }
            itemsIndexed(ranked, key = { _, it -> it.student.id }) { idx, item ->
                RankRow(
                    place = idx + 1,
                    item = item,
                    topScore = topScore,
                    onClick = { onOpenStudent(item.student.id) }
                )
            }
        }
    }
}

private val GoldBrush = Brush.linearGradient(listOf(Color(0xFFFFE08A), Color(0xFFF5A623)))
private val SilverBrush = Brush.linearGradient(listOf(Color(0xFFF3F4F6), Color(0xFF9CA3AF)))
private val BronzeBrush = Brush.linearGradient(listOf(Color(0xFFF0B27A), Color(0xFFB45309)))

private fun medalBrush(place: Int): Brush = when (place) {
    1 -> GoldBrush
    2 -> SilverBrush
    else -> BronzeBrush
}

/** O'quvchi rasmi; rasm bo'lmasa ism bosh harflari ko'rsatiladi. */
@Composable
private fun StudentAvatarImage(student: StudentRecord, size: Dp, fallback: @Composable () -> Unit) {
    val bmp = remember(student.avatar) { base64ToImage(student.avatar) }
    if (bmp != null) {
        Image(
            bitmap = bmp,
            contentDescription = student.fullName,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size).clip(CircleShape)
        )
    } else {
        fallback()
    }
}

private fun initialsOf(name: String): String =
    name.trim().split(" ").filter { it.isNotBlank() }.take(2).mapNotNull { it.firstOrNull() }
        .joinToString("").uppercase().ifBlank { "?" }

@Composable
private fun RankingHero(weightsText: String, studentCount: Int, topScore: Double) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0B2A6F), PrimaryBlue, Color(0xFF22D3EE))))
            .padding(18.dp)
    ) {
        RankingSnow(modifier = Modifier.matchParentSize())
        Column {
            Text(
                text = "Umumiy rivojlanish reytingi",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Vaznlar: $weightsText",
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f)
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                HeroStat("O'quvchilar", "$studentCount")
                HeroStat("Eng yuqori", String.format(Locale.US, "%.1f", topScore))
            }
        }
    }
}

@Composable
private fun HeroStat(label: String, value: String) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.16f))
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        Text(
            value,
            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

/** Qor zarralari: hero kartasi ustidagi yumshoq bezak. */
@Composable
private fun RankingSnow(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val rnd = java.util.Random(7L)
        repeat(28) {
            drawCircle(
                color = Color.White.copy(alpha = 0.10f + rnd.nextFloat() * 0.18f),
                radius = 1.5f + rnd.nextFloat() * 3.5f,
                center = Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)
            )
        }
    }
}

@Composable
private fun GroupStatsStrip(groupStats: List<GroupComparisonStat>) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Guruhlar bo'yicha",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(groupStats, key = { _, s -> s.group.id }) { idx, stat ->
                Column(
                    modifier = Modifier
                        .width(150.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (idx == 0) SuccessContainer else PrimaryContainerBlue)
                        .padding(12.dp)
                ) {
                    Text(
                        text = "${idx + 1}. ${stat.group.name}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${stat.studentCount} nafar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = String.format(Locale.US, "%.1f ball", stat.averageRatingScore),
                        style = MaterialTheme.typography.titleSmall.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold,
                        color = if (idx == 0) SuccessGreen else PrimaryBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun RankingPodium(
    first: StudentAnalytics,
    second: StudentAnalytics,
    third: StudentAnalytics,
    onOpenStudent: (String) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        PodiumPlace(2, second, Modifier.weight(1f), 150.dp) { onOpenStudent(second.student.id) }
        PodiumPlace(1, first, Modifier.weight(1f), 180.dp) { onOpenStudent(first.student.id) }
        PodiumPlace(3, third, Modifier.weight(1f), 132.dp) { onOpenStudent(third.student.id) }
    }
}

@Composable
private fun PodiumPlace(
    place: Int,
    item: StudentAnalytics,
    modifier: Modifier = Modifier,
    height: Dp,
    onClick: () -> Unit
) {
    val tint = when (place) {
        1 -> Color(0xFFF5A623)
        2 -> Color(0xFF9CA3AF)
        else -> Color(0xFFB45309)
    }
    Column(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
            .background(Brush.verticalGradient(listOf(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.08f))))
            .clickable(onClick = onClick)
            .testTag("podium_rank_$place")
            .padding(horizontal = 6.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (place == 1) {
            Canvas(modifier = Modifier.size(width = 30.dp, height = 20.dp)) {
                val w = size.width
                val h = size.height
                val crown = Path().apply {
                    moveTo(0f, h)
                    lineTo(0f, h * 0.35f)
                    lineTo(w * 0.25f, h * 0.65f)
                    lineTo(w * 0.5f, h * 0.1f)
                    lineTo(w * 0.75f, h * 0.65f)
                    lineTo(w, h * 0.35f)
                    lineTo(w, h)
                    close()
                }
                drawPath(crown, brush = GoldBrush)
            }
            Spacer(Modifier.height(4.dp))
        } else {
            Spacer(Modifier.height(24.dp))
        }
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                modifier = Modifier
                    .size(if (place == 1) 60.dp else 52.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(PrimaryBlue, SecondarySky)))
                    .border(3.dp, medalBrush(place), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                StudentAvatarImage(item.student, if (place == 1) 60.dp else 52.dp) {
                    Text(
                        text = initialsOf(item.student.fullName),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(medalBrush(place))
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "$place",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF3B2A00)
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.student.fullName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
        Text(
            text = String.format(Locale.US, "%.1f", item.overallRatingScore),
            style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
            fontWeight = FontWeight.Bold,
            color = tint
        )
        Text(
            text = "ball",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RankRow(
    place: Int,
    item: StudentAnalytics,
    topScore: Double,
    onClick: () -> Unit
) {
    val score = item.overallRatingScore
    val unrated = score <= 0.0
    val fraction = if (topScore > 0.0) (score / topScore).toFloat().coerceIn(0f, 1f) else 0f
    CleanCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(if (place <= 3) medalBrush(place) else Brush.linearGradient(listOf(PrimaryContainerBlue, PrimaryContainerBlue))),
                contentAlignment = Alignment.Center
            ) {
                StudentAvatarImage(item.student, 40.dp) {
                    Text(
                        text = "$place",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (place <= 3) Color(0xFF3B2A00) else PrimaryBlue
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.student.fullName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.student.groupName.isBlank()) "Guruhsiz" else item.student.groupName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                // Progress chizig'i: eng yuqori ballga nisbatan
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(PrimaryBlue, Color(0xFF22D3EE))))
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Test: ${String.format(Locale.US, "%.1f%%", item.averageTestPercent)} • Davomat: ${String.format(Locale.US, "%.0f%%", item.attendancePercent)} • Vazifa: ${String.format(Locale.US, "%.0f%%", item.homeworkCompletionPercent)}",
                    style = MaterialTheme.typography.labelSmall.merge(TabularNumberStyle),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                if (unrated) {
                    Text(
                        text = "Baholanmagan",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = String.format(Locale.US, "%.1f", score),
                        style = MaterialTheme.typography.titleMedium.merge(TabularNumberStyle),
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                    Text(
                        text = "ball",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
