package com.trinityutility.statistics

import com.trinityutility.statistics.data.StatisticsEntry
import com.trinityutility.statistics.data.StatisticsRepository
import com.trinityutility.statistics.ui.AddMonthResult
import com.trinityutility.statistics.ui.StatisticsViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StatisticsRepositoryTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun repository_persistsEntriesAcrossReopenAndDeletesMonthWithEntries() {
        val dbFile = File(temp.root, "nested/statistics.db")
        var repository = StatisticsRepository(dbFile)

        assertTrue(repository.listMonths().isEmpty())
        assertFalse(repository.monthExists(2027, 1))

        val id = repository.createMonth(2027, 1)
        assertTrue(repository.monthExists(2027, 1))
        val created = repository.listMonths().single()
        assertEquals(id, created.id)
        assertEquals(2027, created.year)
        assertEquals(1, created.month)
        assertEquals(21, created.entries.size)
        assertEquals((0 until 21).toList(), created.entries.map { it.rowIndex })
        assertTrue(created.entries.all {
            it.dateText.isEmpty() && it.nameText.isEmpty() && it.timeText.isEmpty() &&
                it.trojcaDominicantes == null && it.trojcaCommunicantes == null &&
                it.trojcaInternet == null && it.tabitaDominicantes == null &&
                it.tabitaCommunicantes == null && it.wlochyDominicantes == null &&
                it.wlochyCommunicantes == null
        })

        val entry = StatisticsEntry(
            rowIndex = 3,
            dateText = "12/01",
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
        repository.saveEntry(id, entry)
        repository.close()

        repository = StatisticsRepository(dbFile)
        val reloaded = repository.listMonths().single()
        assertEquals(entry, reloaded.entry(3))
        assertEquals(120, reloaded.sum(com.trinityutility.statistics.data.StatisticsColumn.TROJCA_DOMINICANTES))
        assertEquals(21, reloaded.entries.size)
        assertEquals("", reloaded.entry(0).nameText)

        repository.saveEntry(id, entry.copy(nameText = "Zmieniona nazwa", trojcaDominicantes = null))
        val updated = repository.listMonths().single().entry(3)
        assertEquals("Zmieniona nazwa", updated.nameText)
        assertNull(updated.trojcaDominicantes)
        assertEquals(98, updated.trojcaCommunicantes)

        repository.deleteMonth(id)
        assertTrue(repository.listMonths().isEmpty())
        assertFalse(repository.monthExists(2027, 1))
        repository.close()
    }

    @Test
    fun viewModel_addsSelectsNavigatesAndDeletesNeighbor() {
        val repository = StatisticsRepository(File(temp.root, "viewmodel.db"))
        val viewModel = StatisticsViewModel(repository)

        assertTrue(viewModel.months.value.isEmpty())
        assertNull(viewModel.selectedMonthId.value)
        assertFalse(viewModel.selectPrevious())
        assertFalse(viewModel.selectNext())

        val marchResult = viewModel.addMonth(2027, 3)
        assertTrue(marchResult is AddMonthResult.Created)
        val march = (marchResult as AddMonthResult.Created).month
        assertEquals(march.id, viewModel.selectedMonthId.value)

        // Dodanie wcześniejszego miesiąca: lista jest chronologiczna, zaznaczony zostaje nowy.
        val januaryResult = viewModel.addMonth(2027, 1)
        assertTrue(januaryResult is AddMonthResult.Created)
        val january = (januaryResult as AddMonthResult.Created).month
        assertEquals(listOf(1, 3), viewModel.months.value.map { it.month })
        assertEquals(january.id, viewModel.selectedMonthId.value)

        // Duplikat miesiąca jest odrzucany.
        assertEquals(AddMonthResult.Duplicate, viewModel.addMonth(2027, 1))
        assertEquals(2, viewModel.months.value.size)
        assertEquals(january.id, viewModel.selectedMonthId.value)

        // Nawigacja strzałkami lewo/prawo.
        assertTrue(viewModel.selectNext())
        assertEquals(march.id, viewModel.selectedMonthId.value)
        assertFalse(viewModel.selectNext())
        assertTrue(viewModel.selectPrevious())
        assertEquals(january.id, viewModel.selectedMonthId.value)
        assertFalse(viewModel.selectPrevious())

        // Edycja wpisu zmienia sumy i nie zmienia zaznaczenia.
        val edited = january.entry(0).copy(
            dateText = "03/01",
            nameText = "Jutrznia",
            timeText = "10:00",
            trojcaDominicantes = 42
        )
        assertTrue(viewModel.updateEntry(january.id, edited))
        val januaryAfter = viewModel.months.value.first { it.id == january.id }
        assertEquals("Jutrznia", januaryAfter.entry(0).nameText)
        assertEquals(42, januaryAfter.sum(com.trinityutility.statistics.data.StatisticsColumn.TROJCA_DOMINICANTES))
        assertEquals(january.id, viewModel.selectedMonthId.value)

        // Usunięcie zaznaczonego pierwszego miesiąca zaznacza następny.
        assertTrue(viewModel.deleteMonth(january.id))
        assertEquals(listOf(march.id), viewModel.months.value.map { it.id })
        assertEquals(march.id, viewModel.selectedMonthId.value)

        // Usunięcie ostatniego miesiąca zostawia pusty wybór.
        assertTrue(viewModel.deleteMonth(march.id))
        assertTrue(viewModel.months.value.isEmpty())
        assertNull(viewModel.selectedMonthId.value)
        assertFalse(viewModel.deleteMonth(march.id))

        // Po ponownym dodaniu (np. luty) można wybrać miesiąc.
        val februaryResult = viewModel.addMonth(2028, 2)
        assertTrue(februaryResult is AddMonthResult.Created)
        val february = (februaryResult as AddMonthResult.Created).month
        assertEquals(29, com.trinityutility.statistics.domain.StatisticsCalendar.daysInMonth(february.year, february.month))
        assertNotNull(viewModel.selectedMonthId.value)
        val april = (viewModel.addMonth(2028, 4) as AddMonthResult.Created).month
        viewModel.selectMonth(february.id)
        assertEquals(february.id, viewModel.selectedMonthId.value)
        assertNotNull(april)

        viewModel.close()
    }
}
