package com.trinityutility.announcements.pdf

import com.trinityutility.announcements.data.AnnouncementDocument
import com.trinityutility.announcements.data.AnnouncementItem
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class AnnouncementsPdfGeneratorTest {

    private fun extractText(bytes: ByteArray): String =
        Loader.loadPDF(bytes).use { PDFTextStripper().getText(it) }

    @Test
    fun generatesExampleLikeSinglePagePdf() {
        val doc = AnnouncementDocument(
            title = "1. Niedziela po Narodzeniu Pańskim",
            date = "2026-12-27",
            dateLabel = "27 grudnia 2026",
            verse = "Ujrzeliśmy Jego chwałę, chwałę jako Jednorodzonego od Ojca.",
            verseRef = "J,14b (BE)",
            items = listOf(
                AnnouncementItem.announcement(
                    "Po przedpołudniowym nabożeństwie w kościele Świętej Trójcy zapraszamy do kawiarenki " +
                        "i wspólnego śpiewania kolęd. Zapraszamy!"
                ),
                AnnouncementItem.announcement(
                    "Zachęcamy również do nabywania przewodnika czytań biblijnych „Z Biblią na co dzień 2027”."
                )
            )
        )
        val bytes = AnnouncementsPdfGenerator.generateBytes(doc)
        assertTrue(bytes.isNotEmpty())

        Loader.loadPDF(bytes).use { pdf ->
            assertEquals(1, pdf.numberOfPages)
            val box = pdf.getPage(0).mediaBox
            assertEquals(595.68f, box.width, 0.1f)
            assertEquals(842.4f, box.height, 0.1f)
        }

        val text = extractText(bytes)
        assertTrue(text.contains("1. Niedziela po Narodzeniu Pańskim"))
        assertTrue(text.contains("Ujrzeliśmy Jego chwałę"))
        assertTrue(text.contains("J,14b (BE)"))
        assertTrue(text.contains("Zapraszamy"))
        assertTrue(text.contains("Strona 1 z 1"))
        assertTrue(text.contains("www.trojca.waw.pl"))
    }

    @Test
    fun paginatesLongDocumentWithoutSectionContinuationHeadingAndPageNumbers() {
        val paragraphs = (1..30).map { index ->
            "To jest akapit numer $index w długim ogłoszeniu parafialnym, który ma kilka zdań, " +
                "aby dokument nie zmieścił się na jednej stronie i wymagał automatycznego podziału treści."
        }
        val doc = AnnouncementDocument(
            title = "Niedziela",
            verse = "Werset testowy.",
            items = listOf(
                AnnouncementItem.section("Ogłoszenia"),
                AnnouncementItem.announcement(paragraphs.joinToString("\n\n")),
                AnnouncementItem.announcement("Ostatnie ogłoszenie sekcji."),
                AnnouncementItem.section("Wydarzenia"),
                AnnouncementItem.announcement(
                    "Zapraszamy na wydarzenia:",
                    "pierwszy podpunkt\n drugi podpunkt"
                )
            )
        )
        val bytes = AnnouncementsPdfGenerator.generateBytes(doc)
        val pageCount = Loader.loadPDF(bytes).use { it.numberOfPages }
        assertTrue("Oczekiwano co najmniej 2 stron, jest $pageCount", pageCount >= 2)

        val text = extractText(bytes)
        assertTrue(!text.contains("OGŁOSZENIA - CIĄG DALSZY", ignoreCase = true))
        assertTrue(text.contains("Ostatnie ogłoszenie sekcji."))
        for (page in 1..pageCount) {
            assertTrue("Brak numeru Strona $page z $pageCount", text.contains("Strona $page z $pageCount"))
        }
    }

    @Test
    fun overlaysCustomDocumentNameOnEveryPage() {
        val paragraphs = (1..30).map { index ->
            "Akapit $index z dostatecznie długą treścią, aby wymusić przejście na kolejną stronę dokumentu."
        }
        val doc = AnnouncementDocument(
            documentName = "Ogłoszenia adwentowe",
            items = listOf(
                AnnouncementItem.section("Ogłoszenia"),
                AnnouncementItem.announcement(paragraphs.joinToString("\n\n"))
            )
        )
        val bytes = AnnouncementsPdfGenerator.generateBytes(doc)
        val pageCount = Loader.loadPDF(bytes).use { it.numberOfPages }
        assertTrue(pageCount >= 2)
        Loader.loadPDF(bytes).use { pdf ->
            for (i in 0 until pdf.numberOfPages) {
                val pageText = PDFTextStripper().apply {
                    startPage = i + 1
                    endPage = i + 1
                }.getText(pdf)
                assertTrue("Brak nazwy dokumentu na stronie ${i + 1}", pageText.contains("OGŁOSZENIA ADWENTOWE"))
                assertTrue(pageText.contains("Strona ${i + 1} z $pageCount"))
            }
        }
    }

    @Test
    fun writesPdfToTargetFile() {
        val dir = Files.createTempDirectory("announcements-pdf-test").toFile()
        try {
            val target = java.io.File(dir, "ogloszenia.pdf")
            AnnouncementsPdfGenerator.generate(
                AnnouncementDocument(items = listOf(AnnouncementItem.announcement("Treść ogłoszenia."))),
                target
            )
            assertTrue(target.isFile)
            assertTrue(target.length() > 1000)
            Loader.loadPDF(target).use { assertEquals(1, it.numberOfPages) }
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun suggestsSafeFileNameWithDate() {
        val name = AnnouncementsPdfGenerator.suggestedFileName(
            AnnouncementDocument(documentName = "Ogłoszenia parafialne", date = "2026-12-27")
        )
        assertEquals("Ogłoszenia parafialne - 2026-12-27.pdf", name)
        val unsafe = AnnouncementsPdfGenerator.suggestedFileName(
            AnnouncementDocument(documentName = "A/B:C*?\"<>|", date = "")
        )
        assertTrue(unsafe.endsWith(".pdf"))
        assertTrue(unsafe.none { it in "/:*?\"<>|" })
    }
}
