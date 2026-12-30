package com.trinityutility.app.backup

import com.trinityutility.core.settings.AppSettings
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.sql.DriverManager
import java.util.zip.ZipFile

class AppBackupManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createPlanDb(file: File, title: String) {
        file.absoluteFile.parentFile?.mkdirs()
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { connection ->
            connection.createStatement().use { st ->
                st.execute("CREATE TABLE IF NOT EXISTS notes (id INTEGER PRIMARY KEY, title TEXT NOT NULL)")
                st.execute("DELETE FROM notes")
                st.execute("INSERT INTO notes(title) VALUES ('$title')")
            }
        }
    }

    private fun createStatisticsDb(file: File, year: Int, month: Int) {
        file.absoluteFile.parentFile?.mkdirs()
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { connection ->
            connection.createStatement().use { st ->
                st.execute("CREATE TABLE IF NOT EXISTS statistics_months (id INTEGER PRIMARY KEY AUTOINCREMENT, year INTEGER NOT NULL, month INTEGER NOT NULL, created_at INTEGER NOT NULL, UNIQUE(year, month))")
                st.execute("DELETE FROM statistics_months")
                st.execute("INSERT INTO statistics_months(year, month, created_at) VALUES ($year, $month, 1000)")
            }
        }
    }

    private fun readPlanTitle(file: File): String =
        DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}").use { connection ->
            connection.createStatement().use { st ->
                st.executeQuery("SELECT title FROM notes LIMIT 1").use { rs ->
                    rs.next()
                    rs.getString(1)
                }
            }
        }

    private fun extractEntry(zipFile: File, entryName: String, target: File) {
        ZipFile(zipFile).use { zip ->
            val entry = zip.getEntry(entryName)
            assertNotNull("Brak wpisu $entryName w archiwum", entry)
            zip.getInputStream(entry).use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
        }
    }

    private fun createSampleData(root: File): File {
        val dataDir = File(root, "data").apply { mkdirs() }
        createPlanDb(File(dataDir, "plan/plan_miesiaca.db"), "Plan testowy")
        File(dataDir, "announcements").mkdirs()
        File(dataDir, "announcements/announcements.json").writeText(
            """{"version":1,"title":"Adwent","date":"2026-12-13","items":[]}""",
            Charsets.UTF_8
        )
        createStatisticsDb(File(dataDir, "statistics/statistics.db"), 2026, 12)
        return dataDir
    }

    @Test
    fun createsZipWithMetadataAndAllModuleData() {
        val root = tempFolder.newFolder("backup-create")
        val dataDir = createSampleData(root)
        val backupDir = File(root, "backups")

        val result = AppBackupManager.createBackup(dataDir, backupDir, retention = 3, now = 1_800_000_000_000L)

        assertTrue(result.file.isFile)
        assertTrue(result.file.name.startsWith(AppBackupManager.BACKUP_FILE_PREFIX))
        assertTrue(result.file.name.endsWith(".zip"))
        assertEquals(
            listOf(
                "plan/plan_miesiaca.db",
                "announcements/announcements.json",
                "statistics/statistics.db"
            ),
            result.includedEntries
        )

        ZipFile(result.file).use { zip ->
            val metadata = JSONObject(
                zip.getInputStream(zip.getEntry("backup.json")).bufferedReader(Charsets.UTF_8).use { it.readText() }
            )
            assertEquals("trinity-utility-backup", metadata.getString("format"))
            assertEquals(1, metadata.getInt("version"))
            assertEquals(1_800_000_000_000L, metadata.getLong("createdAtMillis"))
            assertNotNull(zip.getEntry("plan/plan_miesiaca.db"))
            assertNotNull(zip.getEntry("announcements/announcements.json"))
            assertNotNull(zip.getEntry("statistics/statistics.db"))
        }

        val extractedPlan = File(root, "extracted-plan.db")
        extractEntry(result.file, "plan/plan_miesiaca.db", extractedPlan)
        assertEquals("Plan testowy", readPlanTitle(extractedPlan))
    }

    @Test
    fun snapshotIncludesCommittedChangesStillInWal() {
        val root = tempFolder.newFolder("backup-wal")
        val dataDir = File(root, "data")
        val planDb = File(dataDir, "plan/plan_miesiaca.db")
        createPlanDb(planDb, "Przed WAL")

        DriverManager.getConnection("jdbc:sqlite:${planDb.absolutePath}").use { writer ->
            writer.createStatement().use { st ->
                st.execute("PRAGMA journal_mode = WAL")
                st.execute("PRAGMA wal_autocheckpoint = 0")
                st.execute("INSERT INTO notes(title) VALUES ('Zmiana w WAL')")
            }
            // Połączenie pozostaje otwarte, a zmiana nie została jeszcze scalona do pliku głównego.
            val backup = AppBackupManager.createBackup(
                dataDir,
                File(root, "backups"),
                retention = 2,
                now = 1_800_000_000_000L
            ).file
            val extracted = File(root, "plan-from-wal.db")
            extractEntry(backup, "plan/plan_miesiaca.db", extracted)
            val count = DriverManager.getConnection("jdbc:sqlite:${extracted.absolutePath}").use { c ->
                c.createStatement().use { st ->
                    st.executeQuery("SELECT COUNT(*) FROM notes WHERE title = 'Zmiana w WAL'").use { rs ->
                        rs.next()
                        rs.getInt(1)
                    }
                }
            }
            assertEquals(1, count)
        }
    }

    @Test
    fun skipsModulesThatHaveNoDataYet() {
        val root = tempFolder.newFolder("backup-partial")
        val dataDir = File(root, "data")
        File(dataDir, "announcements").mkdirs()
        File(dataDir, "announcements/announcements.json").writeText("""{"version":1,"items":[]}""")

        val result = AppBackupManager.createBackup(dataDir, File(root, "backups"), retention = 2, now = 1000L)

        assertEquals(listOf("announcements/announcements.json"), result.includedEntries)
        ZipFile(result.file).use { zip ->
            assertNull(zip.getEntry("plan/plan_miesiaca.db"))
            assertNull(zip.getEntry("statistics/statistics.db"))
        }
    }

    @Test
    fun prunesOldestBackupsBeyondRetentionLimit() {
        val root = tempFolder.newFolder("backup-prune")
        val dataDir = createSampleData(root)
        val backupDir = File(root, "backups")
        val base = 1_800_000_000_000L

        val first = AppBackupManager.createBackup(dataDir, backupDir, retention = 2, now = base)
        val second = AppBackupManager.createBackup(dataDir, backupDir, retention = 2, now = base + 86_400_000L)
        val third = AppBackupManager.createBackup(dataDir, backupDir, retention = 2, now = base + 2 * 86_400_000L)

        assertFalse(first.file.exists())
        assertTrue(second.file.exists())
        assertTrue(third.file.exists())
        assertEquals(2, AppBackupManager.listBackups(backupDir).size)
        assertEquals(third.file, AppBackupManager.listBackups(backupDir).first())
    }

    @Test
    fun importRestoresAllModuleFilesFromBackup() {
        val root = tempFolder.newFolder("backup-import")
        val sourceData = createSampleData(root)
        val backup = AppBackupManager.createBackup(
            sourceData,
            File(root, "backups"),
            retention = 3,
            now = 1_800_000_000_000L
        ).file

        val targetData = File(root, "target-data")
        createPlanDb(File(targetData, "plan/plan_miesiaca.db"), "Stary plan")
        File(targetData, "announcements").mkdirs()
        File(targetData, "announcements/announcements.json").writeText("""{"version":1,"title":"Stare"}""")
        createStatisticsDb(File(targetData, "statistics/statistics.db"), 2025, 1)
        // Nieaktualne pliki WAL/SHM powinny zostać usunięte.
        File(targetData, "plan/plan_miesiaca.db-wal").writeText("stare wal")
        File(targetData, "statistics/statistics.db-shm").writeText("stare shm")

        val result = AppBackupManager.importBackup(targetData, backup)

        assertEquals(3, result.restoredEntries.size)
        assertEquals("Plan testowy", readPlanTitle(File(targetData, "plan/plan_miesiaca.db")))
        assertTrue(File(targetData, "announcements/announcements.json").readText().contains("Adwent"))
        assertFalse(File(targetData, "plan/plan_miesiaca.db-wal").exists())
        assertFalse(File(targetData, "statistics/statistics.db-shm").exists())
        DriverManager.getConnection("jdbc:sqlite:${File(targetData, "statistics/statistics.db").absolutePath}").use { c ->
            c.createStatement().use { st ->
                st.executeQuery("SELECT year, month FROM statistics_months").use { rs ->
                    assertTrue(rs.next())
                    assertEquals(2026, rs.getInt(1))
                    assertEquals(12, rs.getInt(2))
                }
            }
        }
    }

    @Test
    fun importRemovesModuleDataMissingFromBackup() {
        val root = tempFolder.newFolder("backup-import-remove")
        val sourceData = File(root, "source-data")
        File(sourceData, "announcements").mkdirs()
        File(sourceData, "announcements/announcements.json").writeText("""{"version":1,"title":"Tylko ogłoszenia"}""")
        val backup = AppBackupManager.createBackup(
            sourceData,
            File(root, "backups"),
            retention = 2,
            now = 1_800_000_000_000L
        ).file

        val targetData = createSampleData(root)
        val result = AppBackupManager.importBackup(targetData, backup)

        assertEquals(listOf("announcements/announcements.json"), result.restoredEntries)
        assertTrue(result.removedEntries.contains("plan/plan_miesiaca.db"))
        assertTrue(result.removedEntries.contains("statistics/statistics.db"))
        assertFalse(File(targetData, "plan/plan_miesiaca.db").exists())
        assertFalse(File(targetData, "statistics/statistics.db").exists())
        assertTrue(File(targetData, "announcements/announcements.json").readText().contains("Tylko ogłoszenia"))
    }

    @Test
    fun rejectsZipThatIsNotATrinityBackup() {
        val root = tempFolder.newFolder("backup-invalid")
        val fake = File(root, "fake.zip")
        java.util.zip.ZipOutputStream(fake.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("readme.txt"))
            zip.write("to nie backup".toByteArray())
            zip.closeEntry()
        }
        val error = runCatching {
            AppBackupManager.importBackup(File(root, "data"), fake)
        }.exceptionOrNull()
        assertTrue(error is BackupFormatException)
    }

    @Test
    fun scheduledBackupRequiresRegularToggleDirectoryAndInterval() {
        val now = 10L * 24L * 60L * 60L * 1000L
        val base = AppSettings(
            backupDirectory = "/tmp/kopie",
            backupRegularEnabled = false,
            backupIntervalDays = 1,
            lastBackupAtMillis = 0L
        )
        assertFalse(AppBackupManager.shouldCreateScheduledBackup(base, now))
        assertFalse(
            AppBackupManager.shouldCreateScheduledBackup(base.copy(backupRegularEnabled = true, backupDirectory = ""), now)
        )
        assertFalse(
            AppBackupManager.shouldCreateScheduledBackup(base.copy(backupRegularEnabled = true, backupIntervalDays = 0), now)
        )
        assertTrue(AppBackupManager.shouldCreateScheduledBackup(base.copy(backupRegularEnabled = true), now))
        assertFalse(
            AppBackupManager.shouldCreateScheduledBackup(
                base.copy(backupRegularEnabled = true, lastBackupAtMillis = now - 60_000L),
                now
            )
        )
    }

    @Test
    fun backupDueRespectsIntervalAndLastBackupTime() {
        val day = 24L * 60L * 60L * 1000L
        val now = 10 * day
        assertFalse(AppBackupManager.isBackupDue(0L, 0, now))
        assertTrue(AppBackupManager.isBackupDue(0L, 1, now))
        assertFalse(AppBackupManager.isBackupDue(now - day / 2, 1, now))
        assertTrue(AppBackupManager.isBackupDue(now - day, 1, now))
        assertFalse(AppBackupManager.isBackupDue(now - 6 * day, 7, now))
        assertTrue(AppBackupManager.isBackupDue(now - 7 * day, 7, now))
    }
}
