package com.trinityutility.plan.domain

import java.util.Calendar
import java.util.Locale

object PolishCalendar {
    private val monthNominative = listOf(
        "Styczeń", "Luty", "Marzec", "Kwiecień", "Maj", "Czerwiec",
        "Lipiec", "Sierpień", "Wrzesień", "Październik", "Listopad", "Grudzień"
    )

    private val monthGenitive = listOf(
        "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca",
        "lipca", "sierpnia", "września", "października", "listopada", "grudnia"
    )

    private val monthLocativeWithPrep = listOf(
        "w styczniu", "w lutym", "w marcu", "w kwietniu", "w maju", "w czerwcu",
        "w lipcu", "w sierpniu", "we wrześniu", "w październiku", "w listopadzie", "w grudniu"
    )

    fun monthName(month: Int): String = monthNominative[(month - 1).coerceIn(0, 11)]

    fun monthGenitiveName(month: Int): String = monthGenitive[(month - 1).coerceIn(0, 11)]

    fun monthLocativePhrase(month: Int): String = monthLocativeWithPrep[(month - 1).coerceIn(0, 11)]

    fun monthYearTitle(year: Int, month: Int): String = "${monthName(month)} $year"

    fun monthYearHeaderUpper(year: Int, month: Int): String =
        "${monthName(month).uppercase(Locale("pl", "PL"))} $year - CIĄG DALSZY"

    fun formatShortDate(day: Int, month: Int): String =
        String.format(Locale.US, "%02d.%02d", day, month)

    fun dayOfWeekPolish(year: Int, month: Int, day: Int): String {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day)
        }
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "poniedziałek"
            Calendar.TUESDAY -> "wtorek"
            Calendar.WEDNESDAY -> "środa"
            Calendar.THURSDAY -> "czwartek"
            Calendar.FRIDAY -> "piątek"
            Calendar.SATURDAY -> "sobota"
            Calendar.SUNDAY -> "niedziela"
            else -> ""
        }
    }

    fun formatEventDatePrefix(year: Int, month: Int, day: Int, time: String): String {
        val dow = dayOfWeekPolish(year, month, day)
        val dayStr = String.format(Locale.US, "%02d", day)
        val genitive = monthGenitiveName(month)
        val cleanTime = time.trim()
        return if (cleanTime.isNotEmpty()) {
            "$dow $dayStr $genitive — godz. $cleanTime"
        } else {
            "$dow $dayStr $genitive"
        }
    }

    fun daysInMonth(year: Int, month: Int): Int {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, 1)
        }
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun sundaysInMonth(year: Int, month: Int): List<Int> {
        val maxDay = daysInMonth(year, month)
        val result = mutableListOf<Int>()
        val cal = Calendar.getInstance()
        for (d in 1..maxDay) {
            cal.clear()
            cal.set(year, month - 1, d)
            if (cal.get(Calendar.DAY_OF_WEEK) == Calendar.SUNDAY) {
                result.add(d)
            }
        }
        return result
    }

    /**
     * Suggests traditional Evangelical-Augsburg liturgical names for a given date in Poland.
     */
    fun suggestLiturgicalTitle(year: Int, month: Int, day: Int): String {
        if (month == 1 && day == 1) return "Nowy Rok"
        if (month == 1 && day == 6) return "Święto Epifanii (Objawienia Pańskiego)"
        if (month == 10 && day == 31) return "Pamiątka Reformacji"
        if (month == 12 && day == 24) return "Wigilia Bożego Narodzenia"
        if (month == 12 && day == 25) return "I Święto Bożego Narodzenia"
        if (month == 12 && day == 26) return "II Święto Bożego Narodzenia"
        if (month == 12 && day == 31) return "Zakończenie Starego Roku"

        val target = toEpochDayApprox(year, month, day)
        val easter = computeEasterEpochDay(year)
        val diffFromEaster = (target - easter).toInt()

        // Fixed church-year Sundays around Advent / Christmas
        val christmas = toEpochDayApprox(year, 12, 25)
        val christmasCal = Calendar.getInstance().apply { clear(); set(year, 11, 25) }
        val christmasDow = christmasCal.get(Calendar.DAY_OF_WEEK) // Sun=1..Sat=7
        val daysBackToAdvent4 = if (christmasDow == Calendar.SUNDAY) 7 else (christmasDow - Calendar.SUNDAY)
        val advent4 = christmas - daysBackToAdvent4
        val advent1 = advent4 - 21

        return when {
            target == advent1 -> "1. Niedziela Adwentu"
            target == advent1 + 7 -> "2. Niedziela Adwentu"
            target == advent1 + 14 -> "3. Niedziela Adwentu"
            target == advent4 -> "4. Niedziela Adwentu"
            target == advent1 - 7 -> "Niedziela Wieczności (Pamiątka Umarłych)"
            month == 10 && day in 1..7 && dayOfWeekPolish(year, month, day) == "niedziela" ->
                "Dziękczynne Święto Żniw"
            diffFromEaster == -7 -> "Niedziela Palmowa"
            diffFromEaster == -3 -> "Wielki Czwartek"
            diffFromEaster == -2 -> "Wielki Piątek"
            diffFromEaster == 0 -> "Wielkanoc — Zmartwychwstanie Pańskie"
            diffFromEaster == 1 -> "Poniedziałek Wielkanocny"
            diffFromEaster == 39 -> "Wniebowstąpienie Pańskie"
            diffFromEaster == 49 -> "Zesłanie Ducha Świętego"
            diffFromEaster == 56 -> "Święto Trójcy Świętej"
            diffFromEaster > 56 && (diffFromEaster - 56) % 7 == 0 && target < advent1 - 7 -> {
                val n = (diffFromEaster - 56) / 7
                "$n. Niedziela po Trójcy Świętej"
            }
            diffFromEaster in -42..-14 && diffFromEaster % 7 == 0 -> {
                val n = 7 + (diffFromEaster / 7)
                "$n. Niedziela Pasyjna"
            }
            diffFromEaster in 7..42 && diffFromEaster % 7 == 0 -> {
                val n = diffFromEaster / 7
                "$n. Niedziela po Wielkanocy"
            }
            dayOfWeekPolish(year, month, day) == "niedziela" -> "Niedziela"
            else -> "Nabożeństwo"
        }
    }

    private fun computeEasterEpochDay(year: Int): Long {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return toEpochDayApprox(year, month, day)
    }

    private fun toEpochDayApprox(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }
        return cal.timeInMillis / 86_400_000L
    }
}
