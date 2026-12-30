package com.trinityutility.statistics

import com.trinityutility.statistics.data.StatisticsMonth
import com.trinityutility.statistics.domain.StatisticsCalendar
import com.trinityutility.statistics.pdf.StatisticsPdfGenerator
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class StatisticsPdfGeneratorTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun generatedPdf_matchesTemplateGeometryTitleMonthNameEntriesAndSums() {
        val output = File(temp.root, "Statystyka - Luty 2027.pdf")
        val base = StatisticsMonth(1L, 2027, 2, StatisticsMonth.emptyEntries())
        val month = base
            .withEntry(
                base.entry(0).copy(
                    dateText = "07/02",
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
            )
            .withEntry(base.entry(5).copy(trojcaDominicantes = 80, tabitaDominicantes = 12, wlochyDominicantes = 5))
            .withEntry(base.entry(10).copy(tabitaCommunicantes = 11))

        StatisticsPdfGenerator.generate(month, output)
        assertTrue(output.isFile)
        assertTrue(output.length() > 1000)

        Loader.loadPDF(output).use { document ->
            assertEquals(1, document.numberOfPages)
            val box = document.getPage(0).mediaBox
            assertEquals(791.95f, box.width, 0.05f)
            assertEquals(611.95f, box.height, 0.05f)
            assertEquals("Frekwencja na nabożeństwach: Luty 2027", document.documentInformation.title)

            val text = PDFTextStripper().getText(document)
            assertTrue(text.contains("Frekwencja na nabożeństwach: Luty 2027"))
            assertFalse(text.contains("Styczeń"))
            assertTrue(text.contains("Razem w tym miesiącu"))
            assertTrue(text.contains("Data"))
            assertTrue(text.contains("Nazwa"))
            assertTrue(text.contains("Godzina"))
            assertTrue(text.contains("Trójca"))
            assertTrue(text.contains("Tabita"))
            assertTrue(text.contains("Włochy"))
            assertTrue(text.contains("(dominicantes)"))
            assertTrue(text.contains("(communicantes)"))
            assertTrue(text.contains("(internet)"))
            assertTrue(text.contains("07/02"))
            assertTrue(text.contains("Nabożeństwo niedzielne"))
            assertTrue(text.contains("10:30"))

            // Sumy kolumn: 120+80=200, 98, 15, 30+12=42, 28+11=39, 55+5=60, 50.
            fun containsToken(token: String): Boolean =
                Regex("(^|\\s)${Regex.escape(token)}(\\s|$)").containsMatchIn(text)
            listOf("200", "98", "15", "42", "39", "60", "50").forEach { sum ->
                assertTrue("Brak sumy $sum w PDF:\n$text", containsToken(sum))
            }
        }
    }

    @Test
    fun everyMonthNameIsSwappedIntoTitleAndLongTextIsSafelyFitted() {
        for (month in 1..12) {
            val model = StatisticsMonth(1L, 2028, month, StatisticsMonth.emptyEntries())
            assertEquals(
                "Frekwencja na nabożeństwach: ${StatisticsCalendar.monthName(month)} 2028",
                StatisticsPdfGenerator.documentTitle(model)
            )
        }
        assertEquals("Statystyka - Styczeń 2027.pdf", StatisticsPdfGenerator.suggestedFileName(2027, 1))

        val base = StatisticsMonth(1L, 2027, 1, StatisticsMonth.emptyEntries())
        val month = base
            .withEntry(
                base.entry(0).copy(
                    nameText = "Bardzo długi opis nabożeństwa ekumenicznego z udziałem wielu wspólnot i chóru parafialnego",
                    timeText = "10:30",
                    trojcaDominicantes = 123456
                )
            )
            .withEntry(base.entry(1).copy(nameText = "Nabożeństwo 🎵 z emoji"))
        val output = File(temp.root, "long-text.pdf")
        StatisticsPdfGenerator.generate(month, output)

        Loader.loadPDF(output).use { document ->
            val text = PDFTextStripper().getText(document)
            assertTrue(text.contains("Frekwencja na nabożeństwach: Styczeń 2027"))
            assertTrue(text.contains("123456"))
            assertTrue(text.contains("Nabożeństwo"))
            assertTrue(text.contains("Razem w tym miesiącu"))
        }
    }
}
