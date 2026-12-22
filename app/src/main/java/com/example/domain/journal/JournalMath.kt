package com.example.domain.journal

/** Jurnal hisoblari: ekran va eksport bir xil qoidadan foydalanadi. */
object JournalMath {
    /** O'zgarish shu balldan kichik bo'lsa, natija "bir xil" hisoblanadi. */
    private const val TREND_STEP = 3.0

    /** (kun, natija) juftliklari: avval har kunning o'rtachasi, keyin kunlar o'rtachasi. */
    fun dailyAverage(entries: List<Pair<String, Double>>): Double? {
        if (entries.isEmpty()) return null
        return entries.groupBy({ it.first }, { it.second }).values.map { it.average() }.average()
    }

    /** O'tgan oyga nisbatan: ↑ yaxshilangan, ↓ pasaygan, → bir xil. Taqqoslash imkoni bo'lmasa bo'sh. */
    fun trendArrow(current: Double?, previous: Double?): String {
        if (current == null || previous == null) return ""
        val diff = current - previous
        return when {
            diff >= TREND_STEP -> "↑"
            diff <= -TREND_STEP -> "↓"
            else -> "→"
        }
    }
}
