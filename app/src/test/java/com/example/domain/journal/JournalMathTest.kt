package com.example.domain.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JournalMathTest {
    @Test
    fun dailyAverage_averagesDaysNotAttempts() {
        val entries = listOf("01" to 100.0, "01" to 100.0, "01" to 100.0, "02" to 0.0)
        assertEquals(50.0, JournalMath.dailyAverage(entries)!!, 1e-9)
    }

    @Test
    fun dailyAverage_emptyIsNull() {
        assertNull(JournalMath.dailyAverage(emptyList()))
    }

    @Test
    fun trendArrow_usesThreshold() {
        assertEquals("↑", JournalMath.trendArrow(83.0, 80.0))
        assertEquals("↓", JournalMath.trendArrow(77.0, 80.0))
        assertEquals("→", JournalMath.trendArrow(82.0, 80.0))
        assertEquals("", JournalMath.trendArrow(82.0, null))
        assertEquals("", JournalMath.trendArrow(null, 80.0))
    }
}
