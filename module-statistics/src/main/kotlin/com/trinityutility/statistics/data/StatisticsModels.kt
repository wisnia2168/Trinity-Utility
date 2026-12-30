package com.trinityutility.statistics.data

/** Grupa kolorowych kolumn liczbowych odpowiadająca jednej świątyni / kaplicy. */
enum class StatisticsGroup(
    val label: String,
    val headerColorHex: Long,
    val cellColorHex: Long
) {
    TROJCA("Trójca", 0xFFFFD965, 0xFFFEF2CC),
    TABITA("Tabita", 0xFF8EAADB, 0xFFD9E2F3),
    WLOCHY("Włochy", 0xFFA8D08D, 0xFFE2EFD9)
}

/** Kolumny tabeli statystycznej w kolejności z wzoru `Statystyka.pdf`. */
enum class StatisticsColumn(
    val index: Int,
    val key: String,
    val title: String,
    val subtitle: String?,
    val group: StatisticsGroup?,
    val widthPt: Float
) {
    DATA(0, "data", "Data", null, null, 47.95f),
    NAME(1, "nazwa", "Nazwa", null, null, 100.31f),
    TIME(2, "godzina", "Godzina", null, null, 65.73f),
    TROJCA_DOMINICANTES(3, "trojca_dom", "Trójca", "(dominicantes)", StatisticsGroup.TROJCA, 69.47f),
    TROJCA_COMMUNICANTES(4, "trojca_com", "Trójca", "(communicantes)", StatisticsGroup.TROJCA, 69.48f),
    TROJCA_INTERNET(5, "trojca_net", "Trójca", "(internet)", StatisticsGroup.TROJCA, 69.47f),
    TABITA_DOMINICANTES(6, "tabita_dom", "Tabita", "(dominicantes)", StatisticsGroup.TABITA, 70.10f),
    TABITA_COMMUNICANTES(7, "tabita_com", "Tabita", "(communicantes)", StatisticsGroup.TABITA, 70.09f),
    WLOCHY_DOMINICANTES(8, "wlochy_dom", "Włochy", "(dominicantes)", StatisticsGroup.WLOCHY, 79.31f),
    WLOCHY_COMMUNICANTES(9, "wlochy_com", "Włochy", "(communicantes)", StatisticsGroup.WLOCHY, 79.31f);

    val numeric: Boolean get() = group != null

    val fullTitle: String get() = if (subtitle != null) "$title $subtitle" else title

    fun numericValue(entry: StatisticsEntry): Int? = when (this) {
        DATA, NAME, TIME -> null
        TROJCA_DOMINICANTES -> entry.trojcaDominicantes
        TROJCA_COMMUNICANTES -> entry.trojcaCommunicantes
        TROJCA_INTERNET -> entry.trojcaInternet
        TABITA_DOMINICANTES -> entry.tabitaDominicantes
        TABITA_COMMUNICANTES -> entry.tabitaCommunicantes
        WLOCHY_DOMINICANTES -> entry.wlochyDominicantes
        WLOCHY_COMMUNICANTES -> entry.wlochyCommunicantes
    }

    fun withNumericValue(entry: StatisticsEntry, value: Int?): StatisticsEntry = when (this) {
        DATA, NAME, TIME -> entry
        TROJCA_DOMINICANTES -> entry.copy(trojcaDominicantes = value)
        TROJCA_COMMUNICANTES -> entry.copy(trojcaCommunicantes = value)
        TROJCA_INTERNET -> entry.copy(trojcaInternet = value)
        TABITA_DOMINICANTES -> entry.copy(tabitaDominicantes = value)
        TABITA_COMMUNICANTES -> entry.copy(tabitaCommunicantes = value)
        WLOCHY_DOMINICANTES -> entry.copy(wlochyDominicantes = value)
        WLOCHY_COMMUNICANTES -> entry.copy(wlochyCommunicantes = value)
    }

    fun displayText(entry: StatisticsEntry): String = when (this) {
        DATA -> entry.dateText
        NAME -> entry.nameText
        TIME -> entry.timeText
        else -> numericValue(entry)?.toString().orEmpty()
    }

    companion object {
        val numericColumns: List<StatisticsColumn> = entries.filter { it.numeric }
    }
}

/** Jeden wiersz danych tabeli statystycznej. Wartości liczbowe null oznaczają brak wpisu. */
data class StatisticsEntry(
    val rowIndex: Int,
    val dateText: String = "",
    val nameText: String = "",
    val timeText: String = "",
    val trojcaDominicantes: Int? = null,
    val trojcaCommunicantes: Int? = null,
    val trojcaInternet: Int? = null,
    val tabitaDominicantes: Int? = null,
    val tabitaCommunicantes: Int? = null,
    val wlochyDominicantes: Int? = null,
    val wlochyCommunicantes: Int? = null
)

/** Miesięczna tabela statystyczna wraz z kompletną listą wierszy (zawsze 21 wierszy danych). */
data class StatisticsMonth(
    val id: Long,
    val year: Int,
    val month: Int,
    val entries: List<StatisticsEntry>
) {
    fun entry(rowIndex: Int): StatisticsEntry =
        entries.firstOrNull { it.rowIndex == rowIndex } ?: StatisticsEntry(rowIndex)

    /** Suma liczb z podanej kolumny (dla kolumn tekstowych zwraca 0). */
    fun sum(column: StatisticsColumn): Int =
        entries.sumOf { column.numericValue(it) ?: 0 }

    fun withEntry(updated: StatisticsEntry): StatisticsMonth {
        val normalized = updated.copy(rowIndex = updated.rowIndex.coerceIn(0, DATA_ROW_COUNT - 1))
        val existing = entries.any { it.rowIndex == normalized.rowIndex }
        val next = if (existing) {
            entries.map { if (it.rowIndex == normalized.rowIndex) normalized else it }
        } else {
            entries + normalized
        }
        return copy(entries = next.sortedBy { it.rowIndex })
    }

    companion object {
        const val DATA_ROW_COUNT = 21

        fun emptyEntries(): List<StatisticsEntry> =
            (0 until DATA_ROW_COUNT).map { StatisticsEntry(it) }
    }
}
