package com.trinityutility.announcements.layout

import com.trinityutility.announcements.data.AnnouncementDocument
import com.trinityutility.announcements.data.AnnouncementItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private object FakeFontContext : AnnouncementFontContext {
    override fun sanitize(font: AnnouncementFont, text: String): String = text
    override fun width(font: AnnouncementFont, text: String, size: Float): Float = text.length * size * 0.5f
}

class AnnouncementsLayoutTest {

    private fun layout(document: AnnouncementDocument): List<AnnouncementPageLayout> =
        AnnouncementsLayout(FakeFontContext).layout(document)

    private fun AnnouncementPageLayout.texts(): List<String> =
        ops.filterIsInstance<TextOp>().map { it.text }

    @Test
    fun placesTitleVerseAndBodyOnFirstPage() {
        val pages = layout(
            AnnouncementDocument(
                title = "1. Niedziela po Narodzeniu Pańskim",
                verse = "Ujrzeliśmy Jego chwałę.",
                verseRef = "J,14b",
                items = listOf(
                    AnnouncementItem.section("Ogłoszenia"),
                    AnnouncementItem.announcement("Pierwsze ogłoszenie.")
                )
            )
        )
        assertEquals(1, pages.size)
        val texts = pages[0].texts()
        assertTrue(texts.contains("1. Niedziela po Narodzeniu Pańskim"))
        assertTrue(texts.any { it.contains("„Ujrzeliśmy Jego chwałę. J,14b”") })
        assertTrue(texts.contains("OGŁOSZENIA"))
        assertTrue(texts.contains("Pierwsze ogłoszenie."))
        assertTrue(texts.contains("1."))
        assertTrue(texts.contains("Strona 1 z 1"))
    }

    @Test
    fun wrapsLongTitleAndVerseAndPushesBodyDown() {
        val short = layout(
            AnnouncementDocument(
                items = listOf(AnnouncementItem.section("Sekcja"), AnnouncementItem.announcement("Treść."))
            )
        )
        val long = layout(
            AnnouncementDocument(
                title = "Bardzo długi tytuł niedzieli, który z pewnością nie zmieści się w jednej linii na stronie",
                verse = "Bardzo długi werset biblijny, który również powinien zawinąć się na kilka linijek " +
                    "pod tytułem dokumentu i odsunąć treść ogłoszeń w dół strony.",
                verseRef = "Rz 8,28",
                items = listOf(AnnouncementItem.section("Sekcja"), AnnouncementItem.announcement("Treść."))
            )
        )
        val shortBody = short[0].ops.filterIsInstance<TextOp>().first { it.text == "Treść." }
        val longBody = long[0].ops.filterIsInstance<TextOp>().first { it.text == "Treść." }
        assertTrue(longBody.baselineY > shortBody.baselineY + 40f)
        assertTrue(long[0].texts().count { it.startsWith("Bardzo długi tytuł") } >= 1)
    }

    @Test
    fun splitsLongAnnouncementWithoutRepeatingSectionHeading() {
        val paragraphs = (1..25).map { index ->
            "Akapit numer $index zawiera dość długi tekst, który zostanie zawinięty na kilka wierszy, " +
                "aby sprawdzić automatyczne dzielenie treści pomiędzy kolejne strony dokumentu."
        }
        val pages = layout(
            AnnouncementDocument(
                items = listOf(
                    AnnouncementItem.section("Ogłoszenia"),
                    AnnouncementItem.announcement(paragraphs.joinToString("\n\n")),
                    AnnouncementItem.announcement("Ostatnie ogłoszenie w sekcji.")
                )
            )
        )
        assertTrue("Dokument powinien mieć więcej niż jedną stronę", pages.size >= 2)
        for (page in pages) {
            assertFalse(
                "Kolejne strony nie powinny powtarzać nagłówka sekcji z dopiskiem ciąg dalszy",
                page.texts().any { it.contains("CIĄG DALSZY", ignoreCase = true) }
            )
        }
        // Numeracja stron na wszystkich stronach
        pages.forEachIndexed { index, page ->
            assertTrue(page.texts().contains("Strona ${index + 1} z ${pages.size}"))
        }
        // Ogłoszenie nr 2 jest kontynuowane na kolejnych stronach i nadal ma numer 2
        val allTexts = pages.flatMap { it.texts() }
        assertTrue(allTexts.contains("2."))
        assertTrue(allTexts.any { it.contains("Ostatnie ogłoszenie w sekcji.") })
    }

    @Test
    fun resetsNumberingAfterSectionHeadingAndUsesBulletsForEventsAndIntentions() {
        val pages = layout(
            AnnouncementDocument(
                items = listOf(
                    AnnouncementItem.section("Ogłoszenia"),
                    AnnouncementItem.announcement("Pierwsze."),
                    AnnouncementItem.announcement("Drugie."),
                    AnnouncementItem.section("Nabożeństwa i wydarzenia"),
                    AnnouncementItem.announcement("Wydarzenie pierwsze."),
                    AnnouncementItem.section("Intencje"),
                    AnnouncementItem.announcement("Za parafian.")
                )
            )
        )
        assertEquals(2, pages.size)
        val firstPageTexts = pages[0].texts()
        assertTrue(firstPageTexts.contains("1."))
        assertTrue(firstPageTexts.contains("2."))
        assertTrue(firstPageTexts.contains("NABOŻEŃSTWA I WYDARZENIA"))
        // W sekcji wydarzeń ogłoszenie ma złoty punktor zamiast numeru.
        assertEquals(1, firstPageTexts.count { it == "•" })
        assertTrue(firstPageTexts.contains("Wydarzenie pierwsze."))

        // Sekcja intencji zaczyna się od nowej strony.
        val secondPageTexts = pages[1].texts()
        assertTrue(secondPageTexts.contains("INTENCJE"))
        assertTrue(secondPageTexts.contains("Za parafian."))
        assertEquals(1, secondPageTexts.count { it == "•" })
        assertFalse(secondPageTexts.contains("1."))
        assertFalse(secondPageTexts.contains("3."))
    }

    @Test
    fun placesSubpointsAsSeparateBlocksWithOwnBullets() {
        val pages = layout(
            AnnouncementDocument(
                items = listOf(
                    AnnouncementItem.section("Ogłoszenia"),
                    AnnouncementItem.announcement(
                        body = "Zapraszamy na nabożeństwa:",
                        subpoints = "w kościele o godz. 10.30\nw kaplicy o godz. 11.00"
                    )
                )
            )
        )
        val texts = pages[0].texts()
        assertEquals(2, texts.count { it == "•" })
        assertTrue(texts.contains("w kościele o godz. 10.30"))
        assertTrue(texts.contains("w kaplicy o godz. 11.00"))
        val textsOps = pages[0].ops.filterIsInstance<TextOp>()
        val firstBullet = textsOps.first { it.text == "•" }
        val secondBullet = textsOps.last { it.text == "•" }
        assertTrue(secondBullet.baselineY > firstBullet.baselineY)
    }

    @Test
    fun overlaysCustomDocumentNameAndEmptyMessage() {
        val customPages = layout(
            AnnouncementDocument(
                documentName = "Ogłoszenia adwentowe",
                items = listOf(AnnouncementItem.announcement("Treść."))
            )
        )
        assertTrue(customPages[0].texts().contains("OGŁOSZENIA ADWENTOWE"))
        assertTrue(customPages[0].ops.any { it is RectOp && it.color == RgbColor.White })

        val emptyPages = layout(AnnouncementDocument.empty())
        assertTrue(emptyPages[0].texts().contains("Dodaj pierwsze ogłoszenie."))
        assertTrue(emptyPages[0].texts().contains("Strona 1 z 1"))
    }

    @Test
    fun movesItemsWithinDocument() {
        val doc = AnnouncementDocument(
            items = listOf(
                AnnouncementItem.section("A"),
                AnnouncementItem.announcement("B"),
                AnnouncementItem.announcement("C"),
                AnnouncementItem.announcement("D")
            )
        )
        val moved = doc.withItemMoved(2, -1)
        assertEquals(listOf("A", "C", "B", "D"), moved.items.map { it.heading.ifBlank { it.body } })
        assertEquals(doc, doc.withItemMoved(0, -1))
        assertEquals(doc, doc.withItemMoved(3, 1))

        // Przeciągnięcie D pomiędzy A i B: B i C przesuwają się o jedno pole w dół.
        val dragged = doc.withItemMovedTo(3, 1)
        assertEquals(listOf("A", "D", "B", "C"), dragged.items.map { it.heading.ifBlank { it.body } })
        // Przeciągnięcie B na koniec listy.
        assertEquals(
            listOf("A", "C", "D", "B"),
            doc.withItemMovedTo(1, 3).items.map { it.heading.ifBlank { it.body } }
        )
        assertEquals(doc, doc.withItemMovedTo(0, 99))
    }

    @Test
    fun usesLargerGapBeforeNextSectionHeading() {
        val pages = layout(
            AnnouncementDocument(
                items = listOf(
                    AnnouncementItem.section("Pierwsza sekcja"),
                    AnnouncementItem.announcement("Treść pierwszej sekcji."),
                    AnnouncementItem.section("Druga sekcja"),
                    AnnouncementItem.announcement("Treść drugiej sekcji.")
                )
            )
        )
        val ops = pages[0].ops.filterIsInstance<TextOp>()
        val body = ops.first { it.text == "Treść pierwszej sekcji." }
        val heading = ops.first { it.text == "DRUGA SEKCJA" }
        val gap = heading.baselineY - body.baselineY
        assertTrue("Odstęp przed nową sekcją powinien być wyraźnie większy (był $gap)", gap >= 35f)
    }

    @Test
    fun duplicatesAnnouncementDirectlyBelowOriginal() {
        val original = AnnouncementItem.announcement(
            body = "Treść ogłoszenia.\n\nDrugi akapit.",
            subpoints = "Pierwszy punkt\nDrugi punkt"
        )
        val doc = AnnouncementDocument(
            items = listOf(
                AnnouncementItem.section("Sekcja"),
                original,
                AnnouncementItem.announcement("Następne ogłoszenie.")
            )
        )
        val duplicated = doc.withItemDuplicated(1)
        assertEquals(4, duplicated.items.size)
        assertEquals("Sekcja", duplicated.items[0].heading)
        assertEquals(original.body, duplicated.items[1].body)
        assertEquals(original.body, duplicated.items[2].body)
        assertEquals(original.subpoints, duplicated.items[2].subpoints)
        assertTrue(duplicated.items[2].id != original.id)
        assertEquals("Następne ogłoszenie.", duplicated.items[3].body)
        // Nagłówków sekcji nie duplikujemy.
        assertEquals(doc, doc.withItemDuplicated(0))
        assertEquals(doc, doc.withItemDuplicated(99))
    }
}
