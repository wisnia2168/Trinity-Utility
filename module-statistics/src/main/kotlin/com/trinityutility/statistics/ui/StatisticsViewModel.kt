package com.trinityutility.statistics.ui

import com.trinityutility.statistics.data.StatisticsEntry
import com.trinityutility.statistics.data.StatisticsMonth
import com.trinityutility.statistics.data.StatisticsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AddMonthResult {
    data class Created(val month: StatisticsMonth) : AddMonthResult
    data object Duplicate : AddMonthResult
    data class Error(val message: String) : AddMonthResult
}

/**
 * Stan ekranu „Statystyka”: lista miesięcy (chronologicznie), zaznaczony miesiąc
 * oraz operacje zapisu do lokalnej bazy SQLite. Operacje są synchroniczne –
 * baza jest lokalna i mała, więc stan aktualizuje się od razu po kliknięciu.
 */
class StatisticsViewModel(private val repository: StatisticsRepository) {

    private val _months = MutableStateFlow(repository.listMonths())
    val months: StateFlow<List<StatisticsMonth>> = _months.asStateFlow()

    private val _selectedMonthId = MutableStateFlow<Long?>(_months.value.lastOrNull()?.id)
    val selectedMonthId: StateFlow<Long?> = _selectedMonthId.asStateFlow()

    /** Dodaje nowy miesiąc (o ile jeszcze nie istnieje) i automatycznie go zaznacza. */
    fun addMonth(year: Int, month: Int): AddMonthResult {
        if (month !in 1..12) return AddMonthResult.Error("Nieprawidłowy miesiąc.")
        return try {
            if (repository.monthExists(year, month)) return AddMonthResult.Duplicate
            val id = repository.createMonth(year, month)
            val refreshed = repository.listMonths()
            _months.value = refreshed
            _selectedMonthId.value = id
            val created = refreshed.firstOrNull { it.id == id }
                ?: return AddMonthResult.Error("Nie udało się odczytać nowego miesiąca.")
            AddMonthResult.Created(created)
        } catch (e: Exception) {
            AddMonthResult.Error(e.message ?: "Nie udało się dodać miesiąca.")
        }
    }

    fun selectMonth(monthId: Long) {
        if (_months.value.any { it.id == monthId }) {
            _selectedMonthId.value = monthId
        }
    }

    /** Przesuwa zaznaczenie na poprzedni miesiąc; zwraca false, gdy to już pierwszy. */
    fun selectPrevious(): Boolean {
        val list = _months.value
        val index = list.indexOfFirst { it.id == _selectedMonthId.value }
        if (index <= 0) return false
        _selectedMonthId.value = list[index - 1].id
        return true
    }

    /** Przesuwa zaznaczenie na następny miesiąc; zwraca false, gdy to już ostatni. */
    fun selectNext(): Boolean {
        val list = _months.value
        val index = list.indexOfFirst { it.id == _selectedMonthId.value }
        if (index < 0 || index >= list.lastIndex) return false
        _selectedMonthId.value = list[index + 1].id
        return true
    }

    /** Zapisuje pojedynczy wiersz wpisu w podanym miesiącu. */
    fun updateEntry(monthId: Long, entry: StatisticsEntry): Boolean {
        return try {
            repository.saveEntry(monthId, entry)
            refreshKeepingSelection()
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Usuwa miesiąc. Jeśli był zaznaczony, zaznaczenie przechodzi na sąsiedni miesiąc
     * (następny, a gdy usunięto ostatni – poprzedni); przy braku miesięcy staje się puste.
     */
    fun deleteMonth(monthId: Long): Boolean {
        val before = _months.value
        val index = before.indexOfFirst { it.id == monthId }
        if (index < 0) return false
        return try {
            repository.deleteMonth(monthId)
            val refreshed = repository.listMonths()
            _months.value = refreshed
            if (_selectedMonthId.value == monthId) {
                val nextIndex = index.coerceAtMost(refreshed.lastIndex)
                _selectedMonthId.value = refreshed.getOrNull(nextIndex)?.id
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun refreshKeepingSelection() {
        val refreshed = repository.listMonths()
        _months.value = refreshed
        if (refreshed.none { it.id == _selectedMonthId.value }) {
            _selectedMonthId.value = refreshed.lastOrNull()?.id
        }
    }

    fun close() {
        repository.close()
    }
}
