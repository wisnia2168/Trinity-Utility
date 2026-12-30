package com.trinityutility.core.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File

class AppSettingsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun scaleOptionsCover100To250InStepsOf25() {
        assertEquals(
            listOf(100, 125, 150, 175, 200, 225, 250),
            AppSettings.SCALE_OPTIONS
        )
    }

    @Test
    fun sanitizeScaleRejectsUnsupportedValues() {
        assertEquals(100, AppSettings.sanitizeScale(99))
        assertEquals(100, AppSettings.sanitizeScale(110))
        assertEquals(175, AppSettings.sanitizeScale(175))
        assertEquals(250, AppSettings.sanitizeScale(300))
    }

    @Test
    fun backupOptionsAndLabelsCoverRequirements() {
        assertEquals(listOf(0, 1, 3, 7, 14, 30), AppSettings.BACKUP_INTERVAL_OPTIONS)
        assertEquals(listOf(1, 2, 3, 4), AppSettings.BACKUP_RETENTION_OPTIONS)
        assertEquals("nigdy", AppSettings.backupIntervalLabel(0))
        assertEquals("1 dzień", AppSettings.backupIntervalLabel(1))
        assertEquals("3 dni", AppSettings.backupIntervalLabel(3))
        assertEquals("1 tydzień", AppSettings.backupIntervalLabel(7))
        assertEquals("2 tygodnie", AppSettings.backupIntervalLabel(14))
        assertEquals("miesiąc", AppSettings.backupIntervalLabel(30))
        assertEquals("1 ostatnia kopia", AppSettings.backupRetentionLabel(1))
        assertEquals("3 ostatnie kopie", AppSettings.backupRetentionLabel(3))
        assertFalse(AppSettings().backupRegularEnabled)
    }

    @Test
    fun sanitizeBackupSettingsRejectsUnsupportedValues() {
        assertEquals(0, AppSettings.sanitizeBackupInterval(2))
        assertEquals(7, AppSettings.sanitizeBackupInterval(7))
        assertEquals(0, AppSettings.sanitizeBackupInterval(31))
        assertEquals(3, AppSettings.sanitizeBackupRetention(0))
        assertEquals(3, AppSettings.sanitizeBackupRetention(5))
        assertEquals(1, AppSettings.sanitizeBackupRetention(1))
        assertEquals(4, AppSettings.sanitizeBackupRetention(4))
    }

    @Test
    fun ensureExtensionAddsOnlyMissingExtension() {
        assertEquals("Plan_styczen_2028.pdf", ensureExtension("Plan_styczen_2028", "pdf"))
        assertEquals("Plan_styczen_2028.PDF", ensureExtension("Plan_styczen_2028.PDF", "pdf"))
        assertEquals("Plan_styczen_2028.json", ensureExtension("Plan_styczen_2028", ".json"))
        assertEquals("Plan", ensureExtension("Plan", null))
    }

    @Test
    fun resolveDefaultSaveTargetReturnsNullWhenDisabledOrDirectoryMissing() {
        val dir = tempFolder.newFolder("exports")
        assertNull(
            resolveDefaultSaveTarget(
                AppSettings(useDefaultSaveDirectory = false, defaultSaveDirectory = dir.absolutePath),
                "Plan.pdf", "pdf"
            )
        )
        assertNull(
            resolveDefaultSaveTarget(
                AppSettings(useDefaultSaveDirectory = true, defaultSaveDirectory = ""),
                "Plan.pdf", "pdf"
            )
        )
        assertNull(
            resolveDefaultSaveTarget(
                AppSettings(useDefaultSaveDirectory = true, defaultSaveDirectory = File(dir, "nie-ma").absolutePath),
                "Plan.pdf", "pdf"
            )
        )
    }

    @Test
    fun resolveDefaultSaveTargetBuildsFileInSelectedFolder() {
        val dir = tempFolder.newFolder("exports")
        val target = resolveDefaultSaveTarget(
            AppSettings(useDefaultSaveDirectory = true, defaultSaveDirectory = dir.absolutePath),
            "Plan_styczen_2028",
            "pdf"
        )
        assertEquals(File(dir, "Plan_styczen_2028.pdf"), target)
    }
}
