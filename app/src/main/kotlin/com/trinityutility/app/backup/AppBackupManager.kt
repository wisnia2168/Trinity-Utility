package com.trinityutility.app.backup

import com.trinityutility.core.settings.AppSettings
import com.trinityutility.plan.data.AppDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.sql.DriverManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/** Wyjątek oznaczający, że plik nie jest poprawną kopią zapasową Trinity Utility. */
class BackupFormatException(message: String) : Exception(message)

/** Wynik utworzenia kopii zapasowej. */
data class BackupResult(
    val file: File,
    val includedEntries: List<String>,
    val prunedFiles: List<File>,
    val createdAtMillis: Long
)

/** Wynik importu kopii zapasowej. */
data class BackupImportResult(
    val restoredEntries: List<String>,
    val removedEntries: List<String>
)

/**
 * Tworzy, przycina i przywraca kopie zapasowe danych modułów aplikacji:
 * Plan miesiąca (`plan/plan_miesiaca.db`), Ogłoszenia (`announcements/announcements.json`)
 * oraz Statystyka (`statistics/statistics.db`).
 *
 * Kopie zapasowe są zapisywane jako pliki ZIP `trinity-utility-backup-RRRR-MM-DD_GG-mm-ss.zip`
 * w wybranym katalogu. Bazy SQLite są kopiowane spójnie przez `VACUUM INTO`, dzięki czemu
 * kopia zawiera także zmiany oczekujące w pliku WAL.
 */
object AppBackupManager {

    const val BACKUP_FILE_PREFIX = "trinity-utility-backup-"
    const val BACKUP_FILE_EXTENSION = "zip"

    private const val METADATA_ENTRY = "backup.json"
    private const val BACKUP_FORMAT = "trinity-utility-backup"
    private const val BACKUP_VERSION = 1

    private const val PLAN_ENTRY = "plan/plan_miesiaca.db"
    private const val ANNOUNCEMENTS_ENTRY = "announcements/announcements.json"
    private const val STATISTICS_ENTRY = "statistics/statistics.db"

    private val MODULE_ENTRIES = listOf(PLAN_ENTRY, ANNOUNCEMENTS_ENTRY, STATISTICS_ENTRY)
    private val SQLITE_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

    /** Zwraca listę plików kopii zapasowych w katalogu, od najnowszej. */
    fun listBackups(backupDir: File): List<File> {
        if (!backupDir.isDirectory) return emptyList()
        return backupDir.listFiles()
            .orEmpty()
            .filter {
                it.isFile &&
                    it.name.startsWith(BACKUP_FILE_PREFIX) &&
                    it.name.endsWith(".$BACKUP_FILE_EXTENSION", ignoreCase = true)
            }
            .sortedWith(
                compareByDescending<File> { it.lastModified() }
                    .thenByDescending { it.name }
            )
    }

    /** Sprawdza, czy zgodnie z ustawieniami należy utworzyć automatyczną kopię zapasową. */
    fun isBackupDue(
        lastBackupAtMillis: Long,
        intervalDays: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (intervalDays <= 0) return false
        if (lastBackupAtMillis <= 0L) return true
        val intervalMillis = intervalDays.toLong() * 24L * 60L * 60L * 1000L
        return nowMillis - lastBackupAtMillis >= intervalMillis
    }

    /**
     * Czy w danej chwili harmonogram powinien utworzyć kopię zapasową:
     * wymaga włączonego przełącznika „Regularne tworzenie kopii zapasowej”,
     * wybranego katalogu oraz dodatniego interwału.
     */
    fun shouldCreateScheduledBackup(
        settings: AppSettings,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (!settings.backupRegularEnabled) return false
        if (settings.backupDirectory.isBlank()) return false
        if (settings.backupIntervalDays <= 0) return false
        return isBackupDue(settings.lastBackupAtMillis, settings.backupIntervalDays, nowMillis)
    }

    /**
     * Tworzy kopię zapasową danych modułów w [backupDir], a następnie usuwa najstarsze
     * kopie tak, aby pozostało ich nie więcej niż [retention].
     */
    @Synchronized
    fun createBackup(
        dataDir: File,
        backupDir: File,
        retention: Int,
        now: Long = System.currentTimeMillis()
    ): BackupResult {
        if (!backupDir.exists() && !backupDir.mkdirs()) {
            throw IOException("Nie można utworzyć katalogu kopii zapasowej: ${backupDir.absolutePath}")
        }
        if (!backupDir.isDirectory) {
            throw IOException("Wybrane miejsce kopii zapasowej nie jest katalogiem.")
        }

        val stagingDir = Files.createTempDirectory("trinity-backup-src-").toFile()
        val tempZip = Files.createTempFile(backupDir.toPath(), ".trinity-backup-", ".tmp").toFile()
        try {
            val filesToArchive = LinkedHashMap<String, File>()
            snapshotSqlite(File(dataDir, PLAN_ENTRY), File(stagingDir, "plan.db"))?.let {
                filesToArchive[PLAN_ENTRY] = it
            }
            File(dataDir, ANNOUNCEMENTS_ENTRY).takeIf { it.isFile }?.let {
                filesToArchive[ANNOUNCEMENTS_ENTRY] = it
            }
            snapshotSqlite(File(dataDir, STATISTICS_ENTRY), File(stagingDir, "statistics.db"))?.let {
                filesToArchive[STATISTICS_ENTRY] = it
            }

            val metadata = JSONObject()
                .put("format", BACKUP_FORMAT)
                .put("version", BACKUP_VERSION)
                .put("createdAtMillis", now)
                .put("createdAt", isoUtc(now))
                .put("files", JSONArray(filesToArchive.keys.toList()))
                .toString(2)

            ZipOutputStream(tempZip.outputStream().buffered()).use { zip ->
                zip.putNextEntry(ZipEntry(METADATA_ENTRY))
                zip.write(metadata.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
                filesToArchive.forEach { (entryName, source) ->
                    zip.putNextEntry(ZipEntry(entryName))
                    source.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }

            val target = uniqueBackupFile(backupDir, now)
            moveReplacing(tempZip, target)
            target.setLastModified(now)
            val pruned = pruneOldBackups(backupDir, retention)
            return BackupResult(
                file = target,
                includedEntries = filesToArchive.keys.toList(),
                prunedFiles = pruned,
                createdAtMillis = now
            )
        } finally {
            runCatching { tempZip.delete() }
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    /** Usuwa najstarsze kopie zapasowe, pozostawiając [keep] najnowszych. */
    fun pruneOldBackups(backupDir: File, keep: Int): List<File> {
        val limit = keep.coerceAtLeast(1)
        val backups = listBackups(backupDir)
        if (backups.size <= limit) return emptyList()
        val removed = backups.drop(limit)
        removed.forEach { runCatching { it.delete() } }
        return removed.filterNot { it.exists() }
    }

    /**
     * Przywraca dane modułów z pliku kopii zapasowej do [dataDir].
     * Moduły nieobecne w kopii zapasowej mają usuwane bieżące pliki danych.
     */
    @Synchronized
    fun importBackup(dataDir: File, backupFile: File): BackupImportResult {
        if (!backupFile.isFile) {
            throw BackupFormatException("Nie znaleziono pliku kopii zapasowej.")
        }

        val extractDir = Files.createTempDirectory("trinity-backup-import-").toFile()
        try {
            val extracted = HashMap<String, File>()
            ZipFile(backupFile).use { zip ->
                val metadataEntry = zip.getEntry(METADATA_ENTRY)
                    ?: throw BackupFormatException("To nie jest kopia zapasowa Trinity Utility (brak pliku backup.json).")
                val metadata = runCatching {
                    JSONObject(zip.getInputStream(metadataEntry).bufferedReader(Charsets.UTF_8).use { it.readText() })
                }.getOrElse {
                    throw BackupFormatException("Plik backup.json w kopii zapasowej jest uszkodzony.")
                }
                if (metadata.optString("format") != BACKUP_FORMAT) {
                    throw BackupFormatException("To nie jest kopia zapasowa Trinity Utility.")
                }
                val version = metadata.optInt("version", 0)
                if (version <= 0) {
                    throw BackupFormatException("Kopia zapasowa nie zawiera numeru wersji.")
                }
                if (version > BACKUP_VERSION) {
                    throw BackupFormatException(
                        "Kopia zapasowa została utworzona w nowszej wersji aplikacji (wersja $version)."
                    )
                }

                for (entryName in MODULE_ENTRIES) {
                    val entry = zip.getEntry(entryName) ?: continue
                    if (entry.isDirectory) continue
                    val out = File(extractDir, entryName.replace('/', '_'))
                    zip.getInputStream(entry).use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    }
                    validateEntry(entryName, out)
                    extracted[entryName] = out
                }
            }

            // Zamknij połączenie bazy Planu, zanim plik bazy zostanie podmieniony.
            AppDatabase.closeInstance()

            val restored = mutableListOf<String>()
            val removed = mutableListOf<String>()
            for (entryName in MODULE_ENTRIES) {
                val restoredSource = extracted[entryName]
                val target = File(dataDir, entryName)
                deleteAuxiliaryDatabaseFiles(target)
                if (restoredSource != null) {
                    target.absoluteFile.parentFile?.mkdirs()
                    val importing = File(target.absoluteFile.parentFile, "${target.name}.importing")
                    runCatching { importing.delete() }
                    restoredSource.inputStream().use { input ->
                        importing.outputStream().use { output -> input.copyTo(output) }
                    }
                    moveReplacing(importing, target)
                    restored.add(entryName)
                } else {
                    target.delete()
                    removed.add(entryName)
                }
            }
            return BackupImportResult(restored, removed)
        } finally {
            runCatching { extractDir.deleteRecursively() }
        }
    }

    private fun snapshotSqlite(source: File, target: File): File? {
        if (!source.isFile) return null
        runCatching { target.delete() }
        try {
            DriverManager.getConnection("jdbc:sqlite:${source.absolutePath}").use { connection ->
                connection.createStatement().use { st ->
                    st.execute("PRAGMA busy_timeout = 5000")
                    val escapedTarget = target.absolutePath.replace("'", "''")
                    st.execute("VACUUM INTO '$escapedTarget'")
                }
            }
        } catch (e: Exception) {
            throw IOException("Nie udało się wykonać kopii bazy danych ${source.name}: ${e.message ?: e.javaClass.simpleName}", e)
        }
        if (!target.isFile) {
            throw IOException("Nie udało się utworzyć kopii bazy danych ${source.name}.")
        }
        return target
    }

    private fun validateEntry(entryName: String, file: File) {
        when (entryName) {
            PLAN_ENTRY, STATISTICS_ENTRY -> {
                val header = ByteArray(SQLITE_HEADER.size)
                val read = file.inputStream().use { it.read(header) }
                if (read != SQLITE_HEADER.size || !header.contentEquals(SQLITE_HEADER)) {
                    throw BackupFormatException("Plik bazy danych w kopii zapasowej jest uszkodzony.")
                }
            }
            ANNOUNCEMENTS_ENTRY -> {
                val text = file.readText(Charsets.UTF_8)
                val valid = runCatching { JSONObject(text) }.isSuccess
                if (!valid) {
                    throw BackupFormatException("Plik ogłoszeń w kopii zapasowej jest uszkodzony.")
                }
            }
        }
    }

    private fun deleteAuxiliaryDatabaseFiles(target: File) {
        if (!target.name.endsWith(".db", ignoreCase = true)) return
        val parent = target.absoluteFile.parentFile ?: return
        runCatching { File(parent, "${target.name}-wal").delete() }
        runCatching { File(parent, "${target.name}-shm").delete() }
    }

    private fun uniqueBackupFile(backupDir: File, now: Long): File {
        val stamp = formatFileTimestamp(now)
        var candidate = File(backupDir, "$BACKUP_FILE_PREFIX$stamp.$BACKUP_FILE_EXTENSION")
        var suffix = 2
        while (candidate.exists()) {
            candidate = File(backupDir, "$BACKUP_FILE_PREFIX$stamp-$suffix.$BACKUP_FILE_EXTENSION")
            suffix++
        }
        return candidate
    }

    private fun formatFileTimestamp(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT).format(Date(millis))

    private fun isoUtc(millis: Long): String =
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(millis))

    private fun moveReplacing(source: File, target: File) {
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: Exception) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
