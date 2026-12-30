package com.trinityutility.announcements.domain

import com.trinityutility.announcements.data.AnnouncementItemType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AnnouncementsTextProcessorTest {

    @Test
    fun formatsPolishLongDates() {
        assertEquals("26 lipca 2026", AnnouncementsTextProcessor.formatLongDate("2026-07-26"))
        assertEquals("1 stycznia 2027", AnnouncementsTextProcessor.formatLongDate("2027-01-01"))
        assertEquals("", AnnouncementsTextProcessor.formatLongDate(""))
    }

    @Test
    fun foldsPolishCharacters() {
        assertEquals("ogloszenia parafialne", AnnouncementsTextProcessor.foldText("OGŁOSZENIA PARAFIALNE"))
        assertEquals("ksiazka", AnnouncementsTextProcessor.foldText("książka"))
        assertEquals("zazolc gesla jazn", AnnouncementsTextProcessor.foldText("zażółć gęślą jaźń"))
    }

    @Test
    fun cleansNoiseAndJoinsHyphenatedWords() {
        val raw = "OGŁOSZENIA PARAFIALNE\r\n" +
            "www.trojca.waw.pl\r\n" +
            "warszawa-trojca@luteranie.pl · 22 556-46-60\r\n" +
            "Dzisiaj kawia-\n" +
            "renka jest nieczynna.\r\n" +
            "\r\n" +
            "Strona 1 z 2\r\n" +
            "1\r\n"
        val cleaned = AnnouncementsTextProcessor.cleanImportedText(raw, 2026)
        assertTrue(cleaned.content.contains("Dzisiaj kawiarenka jest nieczynna."))
        assertFalse(cleaned.content.contains("www.trojca.waw.pl"))
        assertFalse(cleaned.content.contains("Strona 1 z 2"))
        assertTrue(cleaned.removedLines.any { it.contains("www.trojca.waw.pl") })
    }

    @Test
    fun extractsTitleDateAndVerseMetadata() {
        val raw = """
            1. Niedziela po Narodzeniu Pańskim
            27 grudnia 2026
            Ujrzeliśmy Jego chwałę, chwałę jako Jednorodzonego od Ojca. (J,14b)
            OGŁOSZENIA PARAFIALNE
            1. Zapraszamy na nabożeństwo o godz. 10.30.
        """.trimIndent()
        val analysis = AnnouncementsTextProcessor.analyzeImportedText(raw, 2026)
        val metadata = analysis.cleaned.metadata
        assertEquals("1. Niedziela po Narodzeniu Pańskim", metadata.title)
        assertEquals("2026-12-27", metadata.date)
        assertEquals("27 grudnia 2026", metadata.dateLabel)
        assertTrue(metadata.verse.contains("Ujrzeliśmy Jego chwałę"))
        assertEquals("J,14b", metadata.verseRef)
        assertFalse(analysis.cleaned.content.contains("27 grudnia 2026"))
        assertTrue(analysis.cleaned.content.contains("Zapraszamy na nabożeństwo"))
    }

    @Test
    fun extractsShortVerseReferencesIncludingSingleDigitVerse() {
        val raw = "3. Niedziela Adwentu\n" +
            "13 grudnia 2026\n" +
            "Przygotujcie drogę Pańską, prostujcie ścieżki dla Niego. (Iz 40,3)\n" +
            "OGŁOSZENIA\n" +
            "1. Ogłoszenie pierwsze."
        val analysis = AnnouncementsTextProcessor.analyzeImportedText(raw, 2026)
        val metadata = analysis.cleaned.metadata
        assertEquals("3. Niedziela Adwentu", metadata.title)
        assertEquals("2026-12-13", metadata.date)
        assertEquals("Iz 40,3", metadata.verseRef)
        assertTrue(metadata.verse.startsWith("Przygotujcie drogę Pańską"))
        assertEquals(1, analysis.announcementCount)
        assertEquals(1, analysis.sectionCount)
        assertFalse(analysis.cleaned.content.contains("Przygotujcie"))
    }

    @Test
    fun extractsDateFromVariousFormats() {
        val dates = AnnouncementsTextProcessor.extractAllDates(
            "Spotkanie 28.07.2026 oraz 3 sierpnia i 2027-01-06",
            2026
        )
        assertEquals(listOf("2026-07-28", "2026-08-03", "2027-01-06"), dates.map { it.iso })
    }

    @Test
    fun parsesSectionsAnnouncementsAndSubpoints() {
        val text = """
            OGŁOSZENIA
            1. Dzisiaj kawiarenka jest nieczynna.
            2. W środę 29 lipca o godz. 12.00 zapraszamy na koncert.
            ➢ w kościele Świętej Trójcy o godz. 10.30
            ➢ w kaplicy Tabita o godz. 11.00
            NABOŻEŃSTWA
            W 9. Niedzielę po Trójcy Świętej zapraszamy na nabożeństwa:
            • w kościele Świętej Trójcy o godz. 10.30
            • w kaplicy Tabita o godz. 11.00
        """.trimIndent()
        val items = AnnouncementsTextProcessor.parseAnnouncementItems(text)
        assertEquals(AnnouncementItemType.SECTION, items[0].type)
        assertEquals("OGŁOSZENIA", items[0].heading)
        assertEquals(AnnouncementItemType.ANNOUNCEMENT, items[1].type)
        assertEquals("Dzisiaj kawiarenka jest nieczynna.", items[1].body)
        assertEquals(AnnouncementItemType.ANNOUNCEMENT, items[2].type)
        assertTrue(items[2].body.startsWith("W środę 29 lipca"))
        assertEquals(2, AnnouncementsTextProcessor.splitLines(items[2].subpoints).count { it.isNotBlank() })
        assertTrue(items.any { it.type == AnnouncementItemType.SECTION && it.heading == "NABOŻEŃSTWA" })
        val last = items.last()
        assertEquals(AnnouncementItemType.ANNOUNCEMENT, last.type)
        assertEquals(2, AnnouncementsTextProcessor.splitLines(last.subpoints).count { it.isNotBlank() })
    }

    @Test
    fun prependsDefaultSectionWhenTextStartsWithAnnouncement() {
        val items = AnnouncementsTextProcessor.parseAnnouncementItems("1. Pierwsze ogłoszenie.\n2. Drugie ogłoszenie.")
        assertEquals(AnnouncementItemType.SECTION, items.first().type)
        assertEquals("Ogłoszenia", items.first().heading)
        assertEquals(3, items.size)
    }

    @Test
    fun joinsWrappedNumberedLines() {
        val text = "1. Kancelaria jest czynna w dni powszednie.\n   w godzinach od 9.00 do 15.00."
        val items = AnnouncementsTextProcessor.parseAnnouncementItems(text)
        val announcement = items.first { it.type == AnnouncementItemType.ANNOUNCEMENT }
        assertEquals("Kancelaria jest czynna w dni powszednie. w godzinach od 9.00 do 15.00.", announcement.body)
    }

    @Test
    fun analyzesRealisticBulletin() {
        val raw = """
            Parafia Ewangelicko-Augsburska Świętej Trójcy w Warszawie
            OGŁOSZENIA PARAFIALNE
            8. Niedziela po Trójcy Świętej
            26 lipca 2026
            Postępujcie więc jak dzieci światłości, bo owoc światłości jest we wszelkiej dobroci, sprawiedliwości i prawdzie. (Ef 5,8b.9)
            1. Dzisiaj kawiarenka jest nieczynna.
            2. W środę 29 lipca o godz. 12.00 zapraszamy na koncert w porze lunchu.
            • w kościele Świętej Trójcy na pl. Małachowskiego 1 o godz. 10.30
            • w kaplicy Tabita w Konstancinie-Jeziornie o godz. 11.00
            www.trojca.waw.pl
            Strona 1 z 2
        """.trimIndent()
        val analysis = AnnouncementsTextProcessor.analyzeImportedText(raw, LocalDate.now().year)
        assertTrue(analysis.cleaned.metadata.title.contains("Niedziela po Trójcy"))
        assertEquals("2026-07-26", analysis.cleaned.metadata.date)
        assertTrue(analysis.cleaned.metadata.verse.contains("Postępujcie"))
        assertTrue(analysis.cleaned.metadata.verseRef.contains("Ef 5,8b.9"))
        assertTrue(analysis.announcementCount >= 2)
        assertTrue(analysis.sectionCount >= 1)
        assertTrue(analysis.subpointCount >= 2)
    }
}
