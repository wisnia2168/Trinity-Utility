package com.trinityutility.plan.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.sql.Types

/**
 * Desktopowy odpowiednik bazy Room z oryginalnej aplikacji Android.
 *
 * Zamiast generowanego przez Room kodu używa tego samego schematu SQLite
 * (te same nazwy tabel i kolumn), dzięki czemu baza jest w pełni zgodna
 * z plikiem `plan_miesiaca.db` z Androida. Zmiany w tabelach są publikowane
 * przez [version], a wszystkie zapytania obserwujące korzystają z [Flow].
 */
class AppDatabase private constructor(dbFile: File) {

    private val connection: Connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.absolutePath}")
    private val version = kotlinx.coroutines.flow.MutableStateFlow(0L)

    init {
        synchronized(connection) {
            connection.createStatement().use { st ->
                st.execute("PRAGMA foreign_keys = ON")
                st.execute("PRAGMA journal_mode = WAL")
                st.execute("PRAGMA busy_timeout = 5000")
            }
            createSchema()
        }
    }

    val planDao: PlanDao = SqlitePlanDao(this)

    internal fun <T> read(block: (Connection) -> T): T = synchronized(connection) { block(connection) }

    internal suspend fun <T> readAsync(block: (Connection) -> T): T =
        withContext(Dispatchers.IO) { read(block) }

    internal suspend fun <T> writeAsync(block: (Connection) -> T): T =
        withContext(Dispatchers.IO) {
            val result = synchronized(connection) {
                val previousAutoCommit = connection.autoCommit
                connection.autoCommit = false
                try {
                    val value = block(connection)
                    connection.commit()
                    value
                } catch (t: Throwable) {
                    runCatching { connection.rollback() }
                    throw t
                } finally {
                    connection.autoCommit = previousAutoCommit
                }
            }
            notifyChanged()
            result
        }

    internal fun notifyChanged() {
        version.update { it + 1 }
    }

    /** Emituje wynik zapytania początkowo oraz po każdej zmianie w bazie. */
    internal fun <T> observe(query: (Connection) -> T): Flow<T> =
        version.map { withContext(Dispatchers.IO) { read(query) } }

    private fun createSchema() {
        connection.createStatement().use { st ->
            st.execute(
                """
                CREATE TABLE IF NOT EXISTS parish_settings (
                    id INTEGER NOT NULL PRIMARY KEY,
                    parishNameLine1 TEXT NOT NULL,
                    parishNameLine2 TEXT NOT NULL,
                    parishNameLine3 TEXT NOT NULL,
                    headerBadgeText TEXT NOT NULL,
                    addressPhone TEXT NOT NULL,
                    websiteEmail TEXT NOT NULL,
                    youtubeNote TEXT NOT NULL,
                    socialLinks TEXT NOT NULL,
                    defaultConcertsVenueNote TEXT NOT NULL,
                    defaultMeetingsVenueNote TEXT NOT NULL,
                    savedPastorsCsv TEXT NOT NULL,
                    planFontStyle TEXT NOT NULL DEFAULT 'LEAGUE_SPARTAN'
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE IF NOT EXISTS church_locations (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    name TEXT NOT NULL,
                    address TEXT NOT NULL,
                    defaultTimesCsv TEXT NOT NULL,
                    sortOrder INTEGER NOT NULL
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE IF NOT EXISTS monthly_plans (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    year INTEGER NOT NULL,
                    month INTEGER NOT NULL,
                    quoteText TEXT NOT NULL,
                    quoteReference TEXT NOT NULL,
                    quoteSourceUrl TEXT NOT NULL,
                    concertsSubtitle TEXT NOT NULL,
                    meetingsSubtitle TEXT NOT NULL,
                    compactMode INTEGER NOT NULL,
                    updatedAtMillis INTEGER NOT NULL
                )
                """.trimIndent()
            )
            st.execute(
                """
                CREATE TABLE IF NOT EXISTS document_blocks (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    planId INTEGER NOT NULL,
                    pageIndex INTEGER NOT NULL,
                    slotIndex INTEGER NOT NULL,
                    blockKind TEXT NOT NULL,
                    title TEXT NOT NULL,
                    subtitle TEXT NOT NULL,
                    dayOfMonth INTEGER NOT NULL,
                    timeText TEXT NOT NULL,
                    slotsJson TEXT NOT NULL,
                    subSlotIndex INTEGER NOT NULL DEFAULT 0,
                    FOREIGN KEY(planId) REFERENCES monthly_plans(id) ON DELETE CASCADE
                )
                """.trimIndent()
            )
            st.execute("CREATE INDEX IF NOT EXISTS index_document_blocks_planId ON document_blocks(planId)")
        }

        migrateIfNeeded()
    }

    private fun migrateIfNeeded() {
        val existingParishColumns = tableColumns("parish_settings")
        if ("planFontStyle" !in existingParishColumns) {
            connection.createStatement().use {
                it.execute("ALTER TABLE parish_settings ADD COLUMN planFontStyle TEXT NOT NULL DEFAULT 'LEAGUE_SPARTAN'")
            }
        }
        val existingBlockColumns = tableColumns("document_blocks")
        if ("subSlotIndex" !in existingBlockColumns) {
            connection.createStatement().use {
                it.execute("ALTER TABLE document_blocks ADD COLUMN subSlotIndex INTEGER NOT NULL DEFAULT 0")
            }
        }
        connection.createStatement().use { it.execute("PRAGMA user_version = 4") }
    }

    private fun tableColumns(table: String): Set<String> {
        val columns = mutableSetOf<String>()
        connection.createStatement().use { st ->
            st.executeQuery("PRAGMA table_info($table)").use { rs ->
                while (rs.next()) columns.add(rs.getString("name"))
            }
        }
        return columns
    }

    fun close() {
        synchronized(connection) { runCatching { connection.close() } }
    }

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(dataDir: File): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: run {
                    if (!dataDir.exists()) dataDir.mkdirs()
                    AppDatabase(File(dataDir, "plan_miesiaca.db")).also { INSTANCE = it }
                }
            }
        }

        /** Zamyka współdzielone połączenie i pozwala ponownie otworzyć bazę (np. po imporcie kopii zapasowej). */
        fun closeInstance() {
            synchronized(this) {
                INSTANCE?.close()
                INSTANCE = null
            }
        }
    }
}

/** Odczyt wierszy encji z ResultSet (wspólny dla wszystkich zapytań). */
internal object Rows {
    fun parishSettings(rs: ResultSet): ParishSettingsEntity = ParishSettingsEntity(
        id = rs.getInt("id"),
        parishNameLine1 = rs.getString("parishNameLine1"),
        parishNameLine2 = rs.getString("parishNameLine2"),
        parishNameLine3 = rs.getString("parishNameLine3"),
        headerBadgeText = rs.getString("headerBadgeText"),
        addressPhone = rs.getString("addressPhone"),
        websiteEmail = rs.getString("websiteEmail"),
        youtubeNote = rs.getString("youtubeNote"),
        socialLinks = rs.getString("socialLinks"),
        defaultConcertsVenueNote = rs.getString("defaultConcertsVenueNote"),
        defaultMeetingsVenueNote = rs.getString("defaultMeetingsVenueNote"),
        savedPastorsCsv = rs.getString("savedPastorsCsv"),
        planFontStyle = rs.getString("planFontStyle") ?: PlanFontStyle.LEAGUE_SPARTAN.name
    )

    fun churchLocation(rs: ResultSet): ChurchLocationEntity = ChurchLocationEntity(
        id = rs.getLong("id"),
        name = rs.getString("name"),
        address = rs.getString("address"),
        defaultTimesCsv = rs.getString("defaultTimesCsv"),
        sortOrder = rs.getInt("sortOrder")
    )

    fun monthlyPlan(rs: ResultSet): MonthlyPlanEntity = MonthlyPlanEntity(
        id = rs.getLong("id"),
        year = rs.getInt("year"),
        month = rs.getInt("month"),
        quoteText = rs.getString("quoteText"),
        quoteReference = rs.getString("quoteReference"),
        quoteSourceUrl = rs.getString("quoteSourceUrl"),
        concertsSubtitle = rs.getString("concertsSubtitle"),
        meetingsSubtitle = rs.getString("meetingsSubtitle"),
        compactMode = rs.getInt("compactMode") != 0,
        updatedAtMillis = rs.getLong("updatedAtMillis")
    )

    fun documentBlock(rs: ResultSet): DocumentBlockEntity = DocumentBlockEntity(
        id = rs.getLong("id"),
        planId = rs.getLong("planId"),
        pageIndex = rs.getInt("pageIndex"),
        slotIndex = rs.getInt("slotIndex"),
        blockKind = rs.getString("blockKind"),
        title = rs.getString("title"),
        subtitle = rs.getString("subtitle"),
        dayOfMonth = rs.getInt("dayOfMonth"),
        timeText = rs.getString("timeText"),
        slotsJson = rs.getString("slotsJson"),
        subSlotIndex = rs.getInt("subSlotIndex")
    )

    fun bindNullableLong(st: java.sql.PreparedStatement, index: Int, value: Long?) {
        if (value == null) st.setNull(index, Types.INTEGER) else st.setLong(index, value)
    }
}
