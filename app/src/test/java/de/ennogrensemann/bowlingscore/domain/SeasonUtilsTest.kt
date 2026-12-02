package de.ennogrensemann.bowlingscore.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class SeasonUtilsTest {

    private fun dateMillis(year: Int, month1Based: Int, day: Int): Long {
        return Calendar.getInstance().apply {
            set(year, month1Based - 1, day, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `seasonKeyForDate maps July to June correctly`() {
        assertEquals("2025/26", SeasonUtils.seasonKeyForDate(dateMillis(2025, 7, 1)))
        assertEquals("2025/26", SeasonUtils.seasonKeyForDate(dateMillis(2025, 9, 9)))
        assertEquals("2025/26", SeasonUtils.seasonKeyForDate(dateMillis(2026, 1, 13)))
        assertEquals("2025/26", SeasonUtils.seasonKeyForDate(dateMillis(2026, 6, 30)))
        assertEquals("2026/27", SeasonUtils.seasonKeyForDate(dateMillis(2026, 7, 1)))
        assertEquals("2026/27", SeasonUtils.seasonKeyForDate(dateMillis(2026, 8, 24)))
        assertEquals("2026/27", SeasonUtils.seasonKeyForDate(dateMillis(2026, 10, 25)))
    }
}
