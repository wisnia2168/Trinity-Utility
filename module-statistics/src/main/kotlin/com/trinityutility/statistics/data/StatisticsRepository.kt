package com.trinityutility.statistics.data

import java.io.Closeable
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.sql.Types

/**
 * Lokalny magazyn danych modułu „Statystyka” (SQLite).
 *
 * Tabele:
 * - `statistics_months` – miesiące (rok + miesiąc, unikalne),
 * - `statistics_entries` – 21 wierszy danych dla każdego miesiąca.
 *
 * Klucz obcy z `ON DELETE CASCADE` usuwa wpisy razem z miesiącem.
 */
class StatisticsRepository(dbFile: File) : Closeable {

    private val connection: Connection

    init {
        dbFile.absoluteFile.parentFile?.mkdirs()
        connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
        synchronized(connection) {
            connection.createStatement().use { st ->
                st.execute("PRAGMA foreign_keys = ON")
                st.execute("PRAGMA journal_mode = WAL")
                st.execute("PRAGMA busy_timeout = 5000")
                st.execute(
                    """
                    CREATE TABLE IF NOT EXISTS statistics_months (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        year INTEGER NOT NULL,
                        month INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        UNIQUE(year, month)
                    )
                    """.trimIndent()
                )
                st.execute(
                    """
                    CREATE TABLE IF NOT EXISTS statistics_entries (
                        month_id INTEGER NOT NULL,
                        row_index INTEGER NOT NULL,
                        date_text TEXT NOT NULL DEFAULT '',
                        name_text TEXT NOT NULL DEFAULT '',
                        time_text TEXT NOT NULL DEFAULT '',
                        trojca_dom INTEGER,
                        trojca_com INTEGER,
                        trojca_net INTEGER,
                        tabita_dom INTEGER,
                        tabita_com INTEGER,
                        wlochy_dom INTEGER,
                        wlochy_com INTEGER,
                        PRIMARY KEY (month_id, row_index),
                        FOREIGN KEY (month_id) REFERENCES statistics_months(id) ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
            }
        }
    }

    /** Zwraca wszystkie miesiące w porządku chronologicznym (rosnąco). */
    @Synchronized
    fun listMonths(): List<StatisticsMonth> {
        data class MutableMonth(
            val id: Long,
            val year: Int,
            val month: Int,
            val entries: Array<StatisticsEntry>
        )

        val months = mutableListOf<MutableMonth>()
        connection.prepareStatement(
            "SELECT id, year, month FROM statistics_months ORDER BY year ASC, month ASC"
        ).use { ps ->
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    months.add(
                        MutableMonth(
                            id = rs.getLong(1),
                            year = rs.getInt(2),
                            month = rs.getInt(3),
                            entries = Array(StatisticsMonth.DATA_ROW_COUNT) { StatisticsEntry(it) }
                        )
                    )
                }
            }
        }
        val byId = months.associateBy { it.id }
        connection.prepareStatement(
            """
            SELECT month_id, row_index, date_text, name_text, time_text,
                   trojca_dom, trojca_com, trojca_net,
                   tabita_dom, tabita_com, wlochy_dom, wlochy_com
            FROM statistics_entries
            """.trimIndent()
        ).use { ps ->
            ps.executeQuery().use { rs ->
                while (rs.next()) {
                    val month = byId[rs.getLong(1)] ?: continue
                    val rowIndex = rs.getInt(2)
                    if (rowIndex !in 0 until StatisticsMonth.DATA_ROW_COUNT) continue
                    month.entries[rowIndex] = StatisticsEntry(
                        rowIndex = rowIndex,
                        dateText = rs.getString(3).orEmpty(),
                        nameText = rs.getString(4).orEmpty(),
                        timeText = rs.getString(5).orEmpty(),
                        trojcaDominicantes = rs.nullableInt(6),
                        trojcaCommunicantes = rs.nullableInt(7),
                        trojcaInternet = rs.nullableInt(8),
                        tabitaDominicantes = rs.nullableInt(9),
                        tabitaCommunicantes = rs.nullableInt(10),
                        wlochyDominicantes = rs.nullableInt(11),
                        wlochyCommunicantes = rs.nullableInt(12)
                    )
                }
            }
        }
        return months.map { m ->
            StatisticsMonth(
                id = m.id,
                year = m.year,
                month = m.month,
                entries = m.entries.toList()
            )
        }
    }

    @Synchronized
    fun monthExists(year: Int, month: Int): Boolean {
        connection.prepareStatement(
            "SELECT 1 FROM statistics_months WHERE year = ? AND month = ? LIMIT 1"
        ).use { ps ->
            ps.setInt(1, year)
            ps.setInt(2, month)
            ps.executeQuery().use { rs -> return rs.next() }
        }
    }

    /** Tworzy nowy miesiąc i zwraca jego identyfikator. */
    @Synchronized
    fun createMonth(year: Int, month: Int): Long {
        connection.prepareStatement(
            "INSERT INTO statistics_months(year, month, created_at) VALUES (?, ?, ?)"
        ).use { ps ->
            ps.setInt(1, year)
            ps.setInt(2, month)
            ps.setLong(3, System.currentTimeMillis())
            ps.executeUpdate()
        }
        connection.createStatement().use { st ->
            st.executeQuery("SELECT last_insert_rowid()").use { rs ->
                if (rs.next()) return rs.getLong(1)
            }
        }
        error("Nie udało się utworzyć miesiąca w bazie.")
    }

    /** Zapisuje (wstawia lub zastępuje) wiersz danych w podanym miesiącu. */
    @Synchronized
    fun saveEntry(monthId: Long, entry: StatisticsEntry) {
        connection.prepareStatement(
            """
            INSERT OR REPLACE INTO statistics_entries(
                month_id, row_index, date_text, name_text, time_text,
                trojca_dom, trojca_com, trojca_net,
                tabita_dom, tabita_com, wlochy_dom, wlochy_com
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent()
        ).use { ps ->
            ps.setLong(1, monthId)
            ps.setInt(2, entry.rowIndex)
            ps.setString(3, entry.dateText)
            ps.setString(4, entry.nameText)
            ps.setString(5, entry.timeText)
            ps.setNullableInt(6, entry.trojcaDominicantes)
            ps.setNullableInt(7, entry.trojcaCommunicantes)
            ps.setNullableInt(8, entry.trojcaInternet)
            ps.setNullableInt(9, entry.tabitaDominicantes)
            ps.setNullableInt(10, entry.tabitaCommunicantes)
            ps.setNullableInt(11, entry.wlochyDominicantes)
            ps.setNullableInt(12, entry.wlochyCommunicantes)
            ps.executeUpdate()
        }
    }

    /** Usuwa miesiąc wraz z wszystkimi wpisami (kaskadowo). */
    @Synchronized
    fun deleteMonth(monthId: Long) {
        val previousAutoCommit = connection.autoCommit
        connection.autoCommit = false
        try {
            connection.prepareStatement("DELETE FROM statistics_entries WHERE month_id = ?").use { ps ->
                ps.setLong(1, monthId)
                ps.executeUpdate()
            }
            connection.prepareStatement("DELETE FROM statistics_months WHERE id = ?").use { ps ->
                ps.setLong(1, monthId)
                ps.executeUpdate()
            }
            connection.commit()
        } catch (e: Exception) {
            runCatching { connection.rollback() }
            throw e
        } finally {
            connection.autoCommit = previousAutoCommit
        }
    }

    @Synchronized
    override fun close() {
        runCatching { connection.close() }
    }

    private fun ResultSet.nullableInt(index: Int): Int? {
        val value = getInt(index)
        return if (wasNull()) null else value
    }

    private fun java.sql.PreparedStatement.setNullableInt(index: Int, value: Int?) {
        if (value == null) setNull(index, Types.INTEGER) else setInt(index, value)
    }
}
