package com.trinityutility.announcements.domain

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class AnnouncementsImporterTest {

    @Test
    fun readsUtf8TextAndCsvFiles() {
        val dir = Files.createTempDirectory("announcements-import-test").toFile()
        try {
            val txt = File(dir, "ogloszenia.txt")
            txt.writeText("1. Zapraszamy na nabożeństwo.\n2. Kawiarenka nieczynna.", Charsets.UTF_8)
            val text = AnnouncementsImporter.readFile(txt)
            assertTrue(text.contains("Zapraszamy na nabożeństwo."))

            val csv = File(dir, "ogloszenia.csv")
            csv.writeText("1.;Zapraszamy na koncert;w sobotę", Charsets.UTF_8)
            assertTrue(AnnouncementsImporter.readFile(csv).contains("Zapraszamy na koncert"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun readsUtf8WithBom() {
        val dir = Files.createTempDirectory("announcements-import-bom").toFile()
        try {
            val file = File(dir, "bom.txt")
            val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "Żółć".toByteArray(Charsets.UTF_8)
            file.writeBytes(bytes)
            assertTrue(AnnouncementsImporter.readFile(file).startsWith("Żółć"))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun extractsTextFromGeneratedPdf() {
        val dir = Files.createTempDirectory("announcements-import-pdf").toFile()
        try {
            val pdf = File(dir, "ogloszenia.pdf")
            com.trinityutility.announcements.pdf.AnnouncementsPdfGenerator.generate(
                com.trinityutility.announcements.data.AnnouncementDocument(
                    title = "Niedziela testowa",
                    items = listOf(
                        com.trinityutility.announcements.data.AnnouncementItem.announcement(
                            "Zapraszamy na wspólne śpiewanie kolęd w kościele."
                        )
                    )
                ),
                pdf
            )
            val text = AnnouncementsImporter.readFile(pdf)
            assertTrue(text.contains("Niedziela testowa"))
            assertTrue(text.contains("śpiewanie kolęd"))
        } finally {
            dir.deleteRecursively()
        }
    }
}
