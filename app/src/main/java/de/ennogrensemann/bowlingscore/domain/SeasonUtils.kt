package de.ennogrensemann.bowlingscore.domain

import java.util.Calendar

object SeasonUtils {

    /**
     * Berechnet den Saison-Schlüssel (z.B. "2026/27") für ein Datum.
     * Eine Saison läuft von Juli (Monat 7) bis Juni (Monat 6).
     */
    fun seasonKeyForDate(dateMillis: Long): String {
        val cal = Calendar.getInstance().apply { timeInMillis = dateMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1 // 1..12
        val startYear = if (month >= 7) year else year - 1
        val endYearShort = (startYear + 1) % 100
        return String.format("%d/%02d", startYear, endYearShort)
    }

    fun currentSeasonKey(): String = seasonKeyForDate(System.currentTimeMillis())

    fun availableSeasons(matchDates: List<Long>): List<String> {
        val set = linkedSetOf(currentSeasonKey())
        matchDates.forEach { set.add(seasonKeyForDate(it)) }
        return set.sortedDescending()
    }
}
