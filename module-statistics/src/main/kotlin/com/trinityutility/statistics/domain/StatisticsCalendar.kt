package com.trinityutility.statistics.domain

import java.util.Calendar
import java.util.Locale

/**
 * Pomocnicze funkcje kalendarzowe modułu „Statystyka” (niezależne od modułu „Plan miesiąca”).
 * Pierwszy dzień tygodnia w kalendarzu to poniedziałek.
 */
object StatisticsCalendar {
    private val monthNames = listOf(
        "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
        "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
    )

    fun monthName(month: Int): String = monthNames[(month - 1).coerceIn(0, 11)]

    fun monthYearTitle(year: Int, month: Int): String = "${monthName(month)} $year"

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    /**
     * Liczba pustych pól przed dniem 1 w siatce kalendarza,
     * gdzie kolumna 0 to poniedziałek, a 6 to niedziela.
     */
    fun mondayFirstOffset(year: Int, month: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        // Calendar.DAY_OF_WEEK: niedziela = 1, poniedziałek = 2, ... sobota = 7.
        return (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    }

    fun formatDayMonth(day: Int, month: Int): String =
        String.format(Locale.US, "%02d/%02d", day, month)

    /** Zwraca numer dnia z tekstu w formacie DD/MM należącego do podanego miesiąca lub null. */
    fun parseDayOfMonth(text: String, year: Int, month: Int): Int? {
        val match = Regex("""^\s*(\d{1,2})/(\d{1,2})\s*$""").matchEntire(text) ?: return null
        val day = match.groupValues[1].toIntOrNull() ?: return null
        val parsedMonth = match.groupValues[2].toIntOrNull() ?: return null
        if (parsedMonth != month) return null
        return day.takeIf { it in 1..daysInMonth(year, month) }
    }
}
