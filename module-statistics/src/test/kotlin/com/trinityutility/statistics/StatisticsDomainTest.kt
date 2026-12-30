package com.trinityutility.statistics

import com.trinityutility.statistics.domain.StatisticsCalendar
import com.trinityutility.statistics.data.StatisticsColumn
import com.trinityutility.statistics.data.StatisticsEntry
import com.trinityutility.statistics.data.StatisticsMonth
import com.trinityutility.statistics.pdf.StatisticsDocumentLayout
import com.trinityutility.statistics.ui.QUICK_WORSHIP_TIMES
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StatisticsDomainTest {

    @Test
    fun quickWorshipTimesContainMorningOptionAndExistingHours() {
        assertEquals(listOf("Poranne", "10:00", "10:30", "11:00", "19:00"), QUICK_WORSHIP_TIMES)
    }

    @Test
    fun calendar_monthNamesMondayFirstGridAndDateParsing() {
        assertEquals("Styczeń", StatisticsCalendar.monthName(1))
        assertEquals("Grudzień", StatisticsCalendar.monthName(12))
        assertEquals("Luty 2027", StatisticsCalendar.monthYearTitle(2027, 2))
        assertEquals(31, StatisticsCalendar.daysInMonth(2027, 1))
        assertEquals(28, StatisticsCalendar.daysInMonth(2027, 2))
        assertEquals(29, StatisticsCalendar.daysInMonth(2028, 2))

        // 1 stycznia 2027 to piątek: Pn..Cz puste, więc 4 pola przesunięcia.
        assertEquals(4, StatisticsCalendar.mondayFirstOffset(2027, 1))
        // 1 lutego 2027 to poniedziałek.
        assertEquals(0, StatisticsCalendar.mondayFirstOffset(2027, 2))
        // 1 marca 2027 to poniedziałek.
        assertEquals(0, StatisticsCalendar.mondayFirstOffset(2027, 3))
        // 1 listopada 2026 to niedziela (ostatnia kolumna siatki).
        assertEquals(6, StatisticsCalendar.mondayFirstOffset(2026, 11))

        assertEquals("05/01", StatisticsCalendar.formatDayMonth(5, 1))
        assertEquals(5, StatisticsCalendar.parseDayOfMonth("05/01", 2027, 1))
        assertEquals(31, StatisticsCalendar.parseDayOfMonth("31/01", 2027, 1))
        assertNull(StatisticsCalendar.parseDayOfMonth("32/01", 2027, 1))
        assertNull(StatisticsCalendar.parseDayOfMonth("05/02", 2027, 1))
        assertNull(StatisticsCalendar.parseDayOfMonth("", 2027, 1))
    }

    @Test
    fun layout_matchesStatystykaPdfGeometry() {
        assertEquals(10, StatisticsColumn.entries.size)
        assertEquals(21, StatisticsMonth.DATA_ROW_COUNT)
        assertEquals(791.95f, StatisticsDocumentLayout.PAGE_WIDTH, 0.01f)
        assertEquals(611.95f, StatisticsDocumentLayout.PAGE_HEIGHT, 0.01f)
        assertEquals(721.22f, StatisticsDocumentLayout.TABLE_WIDTH, 0.01f)
        val boundaries = StatisticsDocumentLayout.COLUMN_BOUNDARIES
        assertEquals(11, boundaries.size)
        assertEquals(36f, boundaries.first(), 0.01f)
        assertEquals(757.22f, boundaries.last(), 0.01f)
        assertEquals(boundaries.last() - boundaries.first(), StatisticsColumn.entries.sumOf { it.widthPt.toDouble() }.toFloat(), 0.01f)
        assertEquals(3, StatisticsColumn.entries.count { it.group?.label == "Trójca" })
        assertEquals(2, StatisticsColumn.entries.count { it.group?.label == "Tabita" })
        assertEquals(2, StatisticsColumn.entries.count { it.group?.label == "Włochy" })
        assertEquals(7, StatisticsColumn.numericColumns.size)
        assertTrue(StatisticsColumn.DATA.fullTitle == "Data")
        assertEquals("Trójca (dominicantes)", StatisticsColumn.TROJCA_DOMINICANTES.fullTitle)
        assertFalse(StatisticsColumn.DATA.numeric)
        assertTrue(StatisticsColumn.TROJCA_DOMINICANTES.numeric)
    }

    @Test
    fun monthlySums_includeOnlyColoredColumnsAndIgnoreBlankCells() {
        val month = StatisticsMonth(1L, 2027, 1, StatisticsMonth.emptyEntries())
        val updated = month
            .withEntry(
                month.entry(0).copy(
                    dateText = "07/01",
                    nameText = "Nabożeństwo niedzielne",
                    timeText = "10:30",
                    trojcaDominicantes = 120,
                    trojcaCommunicantes = 98,
                    trojcaInternet = 15,
                    tabitaDominicantes = 30,
                    tabitaCommunicantes = 28,
                    wlochyDominicantes = 55,
                    wlochyCommunicantes = 50
                )
            )
            .withEntry(
                month.entry(20).copy(
                    trojcaDominicantes = 80,
                    tabitaDominicantes = 12,
                    wlochyDominicantes = 5
                )
            )
            .withEntry(month.entry(10).copy(tabitaCommunicantes = 11))

        assertEquals(200, updated.sum(StatisticsColumn.TROJCA_DOMINICANTES))
        assertEquals(98, updated.sum(StatisticsColumn.TROJCA_COMMUNICANTES))
        assertEquals(15, updated.sum(StatisticsColumn.TROJCA_INTERNET))
        assertEquals(42, updated.sum(StatisticsColumn.TABITA_DOMINICANTES))
        assertEquals(39, updated.sum(StatisticsColumn.TABITA_COMMUNICANTES))
        assertEquals(60, updated.sum(StatisticsColumn.WLOCHY_DOMINICANTES))
        assertEquals(50, updated.sum(StatisticsColumn.WLOCHY_COMMUNICANTES))
        assertEquals(0, updated.sum(StatisticsColumn.DATA))
        assertEquals(21, updated.entries.size)
        assertEquals("10:30", updated.entry(0).timeText)
        assertEquals("120", StatisticsColumn.TROJCA_DOMINICANTES.displayText(updated.entry(0)))
        assertEquals("15", StatisticsColumn.TROJCA_INTERNET.displayText(updated.entry(0)))
        assertEquals("", StatisticsColumn.WLOCHY_COMMUNICANTES.displayText(updated.entry(20)))
        assertEquals("11", StatisticsColumn.TABITA_COMMUNICANTES.displayText(updated.entry(10)))

        val cleared = StatisticsColumn.TROJCA_DOMINICANTES.withNumericValue(updated.entry(0), null)
        assertNull(cleared.trojcaDominicantes)
        assertEquals(80, StatisticsMonth(1L, 2027, 1, updated.withEntry(cleared).entries)
            .sum(StatisticsColumn.TROJCA_DOMINICANTES))
    }

    @Test
    fun sparseEntries_areNormalizedAndBlankEntryReturnedForMissingRow() {
        val sparse = StatisticsMonth(1L, 2027, 1, emptyList())
            .withEntry(StatisticsEntry(5, nameText = "Nabożeństwo"))
            .withEntry(StatisticsEntry(2, timeText = "19:00"))
        assertEquals(listOf(2, 5), sparse.entries.map { it.rowIndex })
        assertEquals("Nabożeństwo", sparse.entry(5).nameText)
        assertEquals("19:00", sparse.entry(2).timeText)
        val blank = sparse.entry(0)
        assertEquals(0, blank.rowIndex)
        assertEquals("", blank.nameText)
        assertNull(blank.trojcaDominicantes)
    }
}
