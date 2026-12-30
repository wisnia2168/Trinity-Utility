package com.trinityutility.plan

import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.DocumentBlockEntity
import com.trinityutility.plan.data.MonthlyPlanEntity
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.PlanFontStyle
import com.trinityutility.plan.data.PlanWithDetails
import com.trinityutility.plan.data.ServiceSlot
import com.trinityutility.plan.data.ServiceSlotCodec
import com.trinityutility.plan.data.TemplateGrid
import com.trinityutility.plan.domain.PolishCalendar
import com.trinityutility.plan.network.BibleQuoteFetcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlanMiesiacaTest {

    @Test
    fun polishCalendar_declensionsAndSundays_areCorrect() {
        assertEquals("we wrześniu", PolishCalendar.monthLocativePhrase(9))
        assertEquals("w październiku", PolishCalendar.monthLocativePhrase(10))
        assertEquals("PAŹDZIERNIK 2026 - CIĄG DALSZY", PolishCalendar.monthYearHeaderUpper(2026, 10))
        assertEquals("LISTOPAD 2026 - CIĄG DALSZY", PolishCalendar.monthYearHeaderUpper(2026, 11))
        assertEquals(listOf(4, 11, 18, 25), PolishCalendar.sundaysInMonth(2026, 10))
        assertEquals("Dziękczynne Święto Żniw", PolishCalendar.suggestLiturgicalTitle(2026, 10, 4))
        assertEquals("19. Niedziela po Trójcy Świętej", PolishCalendar.suggestLiturgicalTitle(2026, 10, 11))
        assertEquals("Pamiątka Reformacji", PolishCalendar.suggestLiturgicalTitle(2026, 10, 31))
        assertEquals("1. Niedziela Adwentu", PolishCalendar.suggestLiturgicalTitle(2026, 11, 29))
    }

    @Test
    fun bibleQuoteParser_extractsQuoteAndReference() {
        val sampleText = """
            Biblia na co dzień
            Biblijne hasło miesiąca
            „Chrystus wyzwolił nas, abyśmy w tej wolności żyli. Stójcie więc niezachwianie i nie poddawajcie się znowu pod jarzmo niewoli.”
            Ga 5,1
            Tekst dnia
        """.trimIndent()

        val parsed = BibleQuoteFetcher.parsePlainTextForMonthlyQuote(sampleText)
        assertNotNull(parsed)
        assertEquals(
            "Chrystus wyzwolił nas, abyśmy w tej wolności żyli. Stójcie więc niezachwianie i nie poddawajcie się znowu pod jarzmo niewoli.",
            parsed!!.first
        )
        assertEquals("Ga 5,1", parsed.second)

        val decInline = """
            Biblijne hasło miesiąca
            grudzień Krowa będzie pasła się razem z niedźwiedzicą, ich młode będą leżeć razem.
            Iz 11,7
        """.trimIndent()
        val parsedDecInline = BibleQuoteFetcher.parsePlainTextForMonthlyQuote(decInline)
        assertNotNull(parsedDecInline)
        assertEquals(
            "Krowa będzie pasła się razem z niedźwiedzicą, ich młode będą leżeć razem.",
            parsedDecInline!!.first
        )
        assertEquals("Iz 11,7", parsedDecInline.second)

        val decMultiline = """
            Biblijne hasło miesiąca
            grudzień
            Krowa będzie pasła się razem z niedźwiedzicą.
            Iz 11,7
        """.trimIndent()
        val parsedDecMulti = BibleQuoteFetcher.parsePlainTextForMonthlyQuote(decMultiline)
        assertNotNull(parsedDecMulti)
        assertEquals("Krowa będzie pasła się razem z niedźwiedzicą.", parsedDecMulti!!.first)
        assertEquals("Iz 11,7", parsedDecMulti.second)
    }

    @Test
    fun serviceSlotCodec_roundTrip_preservesAllFields() {
        val slots = listOf(
            ServiceSlot("10:30", "ks. Grzegorz Giemza, ks. Piotr Gaś"),
            ServiceSlot("11:00", "ks. Sebastian Madejski", "(z Komunią Świętą)"),
            ServiceSlot("16:00", "ks. Piotr Gaś\nks. Małgorzata Gaś\nks. Daniel Wiśniewski")
        )
        val json = ServiceSlotCodec.encode(slots)
        val decoded = ServiceSlotCodec.decode(json)
        assertEquals(slots, decoded)
        assertEquals(listOf("ks. Grzegorz Giemza", "ks. Piotr Gaś"), decoded[0].pastorsLines())
        assertEquals(
            listOf("ks. Piotr Gaś", "ks. Małgorzata Gaś", "ks. Daniel Wiśniewski"),
            decoded[2].pastorsLines()
        )
    }

    @Test
    fun templateGrid_slotCountsAndNearestHeaderResolution_workCorrectly() {
        assertEquals(9, TemplateGrid.slotCountForPage(0))
        assertEquals(11, TemplateGrid.slotCountForPage(1))
        assertEquals(11, TemplateGrid.slotCountForPage(2))
        assertEquals(11, TemplateGrid.slotCountForPage(3))
        assertEquals(42, TemplateGrid.allPositions().size)

        val plan = MonthlyPlanEntity(id = 1L, year = 2026, month = 11)
        val trojcy = DocumentBlockEntity(
            id = 1L, planId = 1L, pageIndex = 0, slotIndex = 0,
            blockKind = BlockKind.HEADER_CHURCH.name,
            title = "Kościół ewangelicko-augsburski Świętej Trójcy"
        )
        val tabita = DocumentBlockEntity(
            id = 2L, planId = 1L, pageIndex = 1, slotIndex = 0,
            blockKind = BlockKind.HEADER_CHURCH.name,
            title = "Kaplica Tabita w Konstancinie-Jeziornie"
        )
        val wlochy = DocumentBlockEntity(
            id = 3L, planId = 1L, pageIndex = 2, slotIndex = 2,
            blockKind = BlockKind.HEADER_CHURCH.name,
            title = "Kościół Objawienia Pańskiego w Warszawie-Włochach"
        )
        val details = PlanWithDetails(plan, listOf(trojcy, tabita, wlochy))

        assertEquals(trojcy, details.findNearestHeaderAbove(0, 5))
        assertEquals(tabita, details.findNearestHeaderAbove(2, 1))
        assertEquals(wlochy, details.findNearestHeaderAbove(2, 5))
        assertNull(details.findNearestHeaderAbove(0, 0))

        assertEquals(0 to 1, details.findNextEmptySlotAfter(0, 0))
        assertEquals(2 to 3, details.findNextEmptySlotAfter(2, 2))
    }

    @Test
    fun pdfLayoutConstants_matchRequestedFontSizesAndColumnProportions() {
        assertEquals(21f, com.trinityutility.plan.pdf.PlanPdfGenerator.FONT_SIZE_SERVICE_DATE, 0.01f)
        assertEquals(12f, com.trinityutility.plan.pdf.PlanPdfGenerator.FONT_SIZE_CLERGY, 0.01f)
        assertEquals(12f, com.trinityutility.plan.pdf.PlanPdfGenerator.FONT_SIZE_NOTE, 0.01f)
        assertEquals(18f, com.trinityutility.plan.pdf.PlanPdfGenerator.FONT_SIZE_HEADER, 0.01f)
        assertEquals(12f, com.trinityutility.plan.pdf.PlanPdfGenerator.FONT_SIZE_HEADER_SUBTITLE, 0.01f)
        assertEquals(26f, com.trinityutility.plan.pdf.PlanPdfGenerator.FONT_SIZE_MONTH_TITLE, 0.01f)
        assertEquals(14f, com.trinityutility.plan.pdf.PlanPdfGenerator.FONT_SIZE_BODY, 0.01f)
        assertEquals(82f, com.trinityutility.plan.pdf.PlanPdfGenerator.DATE_COL_WIDTH, 0.01f)
        assertEquals(212f, com.trinityutility.plan.pdf.PlanPdfGenerator.TITLE_COL_WIDTH, 0.01f)
        assertEquals(171f, com.trinityutility.plan.pdf.PlanPdfGenerator.SLOTS_COL_WIDTH, 0.01f)
        assertEquals(39f, com.trinityutility.plan.pdf.PlanPdfGenerator.SLOT_TIME_COL_WIDTH, 0.01f)
        assertEquals(127f, com.trinityutility.plan.pdf.PlanPdfGenerator.SLOT_DETAILS_COL_WIDTH, 0.01f)
    }

    @Test
    fun parishSettings_resolvesPlanFontStyleCorrectly() {
        assertEquals(PlanFontStyle.LEAGUE_SPARTAN, ParishSettingsEntity().resolvedFontStyle())
        assertEquals(
            PlanFontStyle.LATO,
            ParishSettingsEntity(planFontStyle = PlanFontStyle.LATO.name).resolvedFontStyle()
        )
        assertEquals(
            PlanFontStyle.FUTURA_PT,
            ParishSettingsEntity(planFontStyle = PlanFontStyle.FUTURA_PT.name).resolvedFontStyle()
        )
        assertEquals(
            PlanFontStyle.LEAGUE_SPARTAN,
            ParishSettingsEntity(planFontStyle = "UNKNOWN_FONT").resolvedFontStyle()
        )
    }

    @Test
    fun halfSlotEvents_shareFieldAndDuplicateIntoSecondHalf() {
        val plan = MonthlyPlanEntity(id = 1L, year = 2026, month = 11)
        val header = DocumentBlockEntity(
            id = 1L, planId = 1L, pageIndex = 3, slotIndex = 0,
            blockKind = BlockKind.HEADER_MEETINGS.name,
            title = "Spotkania w listopadzie 2026 r.:"
        )
        val eventTop = DocumentBlockEntity(
            id = 2L, planId = 1L, pageIndex = 3, slotIndex = 1, subSlotIndex = 0,
            blockKind = BlockKind.EVENT.name, dayOfMonth = 3, timeText = "19:30",
            title = "grupa Abraham"
        )
        val details = PlanWithDetails(plan, listOf(header, eventTop))

        assertEquals(true, BlockKind.EVENT.isHalfSlot())
        assertEquals(false, BlockKind.SERVICE.isHalfSlot())
        // Next position after eventTop should be the lower half of the SAME field (3, 1, 1)
        assertEquals(Triple(3, 1, 1), details.findNextEmptyPositionAfter(eventTop))

        val eventBottom = eventTop.copy(id = 3L, subSlotIndex = 1, dayOfMonth = 7, title = "Spotkanie")
        val fullSlotDetails = PlanWithDetails(plan, listOf(header, eventTop, eventBottom))
        assertEquals(2, fullSlotDetails.blocksAt(3, 1).size)
        assertEquals(Triple(3, 2, 0), fullSlotDetails.findNextEmptyPositionAfter(eventBottom))
    }

    @Test
    fun planJsonExporter_matchesGenerator2Schema() {
        val plan = MonthlyPlanEntity(
            id = 5L,
            year = 2026,
            month = 12,
            quoteText = "Krowa będzie się pasła z niedźwiedzicą.",
            quoteReference = "Iz 11,7"
        )
        val blocks = listOf(
            DocumentBlockEntity(
                id = 1L, planId = 5L, pageIndex = 0, slotIndex = 0,
                blockKind = BlockKind.HEADER_CHURCH.name,
                title = "Kościół ewangelicko-augsburski Świętej Trójcy",
                subtitle = "pl. S. Małachowskiego 1"
            ),
            DocumentBlockEntity(
                id = 2L, planId = 5L, pageIndex = 0, slotIndex = 1,
                blockKind = BlockKind.SERVICE.name,
                dayOfMonth = 6,
                title = "2. Niedziela Adwentu",
                slotsJson = ServiceSlotCodec.encode(
                    listOf(
                        ServiceSlot("10:30", "ks. Piotr Gaś"),
                        ServiceSlot("19:00", "ks. Sebastian Madejski", "(z Komunią Świętą)")
                    )
                )
            ),
            DocumentBlockEntity(
                id = 3L, planId = 5L, pageIndex = 2, slotIndex = 6,
                blockKind = BlockKind.HEADER_CONCERTS.name,
                title = "Koncerty w grudniu 2026 r.:"
            ),
            DocumentBlockEntity(
                id = 4L, planId = 5L, pageIndex = 2, slotIndex = 7, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name,
                dayOfMonth = 2,
                timeText = "12:00",
                title = "Koncert w porze lunchu"
            ),
            DocumentBlockEntity(
                id = 5L, planId = 5L, pageIndex = 3, slotIndex = 0,
                blockKind = BlockKind.HEADER_MEETINGS.name,
                title = "Spotkania w grudniu 2026 r.:"
            ),
            DocumentBlockEntity(
                id = 6L, planId = 5L, pageIndex = 3, slotIndex = 1, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name,
                dayOfMonth = 12,
                timeText = "19:30",
                title = "Świąteczne pierniczkowanie dla dzieci",
                subtitle = "Sala nr 1"
            )
        )
        val json = com.trinityutility.plan.domain.PlanJsonExporter.exportToJson(
            PlanWithDetails(plan, blocks),
            com.trinityutility.plan.data.ParishSettingsEntity()
        )
        assert(json.contains("\"month\": 11"))
        assert(json.contains("\"year\": 2026"))
        assert(json.contains("\"title\": \"Grudzień 2026\""))
        assert(json.contains("\"verse\": \"Krowa będzie się pasła z niedźwiedzicą.\""))
        assert(json.contains("\"verseRef\": \"Iz 11,7\""))
        assert(json.contains("\"date\": \"2026-12-06\""))
        assert(json.contains("\"category\": \"service\""))
        assert(json.contains("\"time\": \"10:30\\n19:00\""))
        assert(json.contains("\"details\": \"ks. Piotr Gaś\\nks. Sebastian Madejski\\n(z Komunią Świętą)\""))
        assert(json.contains("\"category\": \"concert\""))
        assert(json.contains("\"category\": \"meeting\""))
        assert(json.contains("\"title\": \"Świąteczne pierniczkowanie dla dzieci (Sala nr 1)\""))
        assert(json.contains("\"announcements\": {"))
        assert(json.contains("\"phone\": \"22 556-46-60\""))
        assert(json.contains("\"email\": \"warszawa-trojca@luteranie.pl\""))
        assert(json.contains("\"website\": \"www.trojca.waw.pl\""))
    }

    @Test
    fun planJsonImporter_roundTripAndGenerator2Schema_workCorrectly() {
        val originalPlan = MonthlyPlanEntity(
            id = 7L,
            year = 2026,
            month = 11,
            quoteText = "Rozsądzać będzie narody.",
            quoteReference = "Iz 2,4"
        )
        val originalBlocks = listOf(
            DocumentBlockEntity(
                id = 1L, planId = 7L, pageIndex = 0, slotIndex = 0,
                blockKind = BlockKind.HEADER_CHURCH.name,
                title = "Kościół ewangelicko-augsburski Świętej Trójcy",
                subtitle = "pl. S. Małachowskiego 1"
            ),
            DocumentBlockEntity(
                id = 2L, planId = 7L, pageIndex = 0, slotIndex = 1,
                blockKind = BlockKind.SERVICE.name,
                dayOfMonth = 1,
                title = "22. Niedziela po Trójcy Świętej",
                subtitle = "(Pamiątka Umarłych)",
                slotsJson = ServiceSlotCodec.encode(
                    listOf(
                        ServiceSlot("10:30", "ks. Piotr Gaś"),
                        ServiceSlot("19:00", "ks. Sebastian Madejski", "(z Komunią Świętą)")
                    )
                )
            ),
            DocumentBlockEntity(
                id = 3L, planId = 7L, pageIndex = 2, slotIndex = 6,
                blockKind = BlockKind.HEADER_CONCERTS.name,
                title = "Koncerty w listopadzie 2026 r.:"
            ),
            DocumentBlockEntity(
                id = 4L, planId = 7L, pageIndex = 2, slotIndex = 7, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name,
                dayOfMonth = 4,
                timeText = "12:00",
                title = "Koncert w porze lunchu"
            ),
            DocumentBlockEntity(
                id = 5L, planId = 7L, pageIndex = 3, slotIndex = 0,
                blockKind = BlockKind.HEADER_MEETINGS.name,
                title = "Spotkania w listopadzie 2026 r.:"
            ),
            DocumentBlockEntity(
                id = 6L, planId = 7L, pageIndex = 3, slotIndex = 1, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name,
                dayOfMonth = 12,
                timeText = "19:30",
                title = "Świąteczne pierniczkowanie dla dzieci",
                subtitle = "Sala nr 1"
            ),
            DocumentBlockEntity(
                id = 7L, planId = 7L, pageIndex = 3, slotIndex = 1, subSlotIndex = 1,
                blockKind = BlockKind.EVENT.name,
                dayOfMonth = 15,
                timeText = "18:00",
                title = "Posiedzenie Rady Parafialnej",
                subtitle = "Kancelaria parafialna"
            )
        )

        val settings = com.trinityutility.plan.data.ParishSettingsEntity()
        val exportedJson = com.trinityutility.plan.domain.PlanJsonExporter.exportToJson(
            PlanWithDetails(originalPlan, originalBlocks),
            settings
        )

        val imported = com.trinityutility.plan.domain.PlanJsonImporter.parse(exportedJson, settings)
        assert(imported is com.trinityutility.plan.domain.PlanJsonImportResult.Success)
        val ok = imported as com.trinityutility.plan.domain.PlanJsonImportResult.Success
        assertEquals(2026, ok.plan.year)
        assertEquals(11, ok.plan.month)
        assertEquals("Rozsądzać będzie narody.", ok.plan.quoteText)
        assertEquals("Iz 2,4", ok.plan.quoteReference)
        assertEquals(0, ok.skippedCount)

        val services = ok.blocks.filter { it.kind() == BlockKind.SERVICE }
        assertEquals(1, services.size)
        assertEquals("(Pamiątka Umarłych)", services[0].subtitle)
        assertEquals(
            listOf(
                ServiceSlot("10:30", "ks. Piotr Gaś", ""),
                ServiceSlot("19:00", "ks. Sebastian Madejski", "(z Komunią Świętą)")
            ),
            services[0].slots()
        )

        val events = ok.blocks.filter { it.kind() == BlockKind.EVENT }
        assertEquals(3, events.size)
        assertEquals("Świąteczne pierniczkowanie dla dzieci", events[1].title)
        assertEquals("Sala nr 1", events[1].subtitle)
        assertEquals(0, events[1].subSlotIndex)
        assertEquals(1, events[2].subSlotIndex)

        val generator2DecSample = """
            {
              "calendar": {
                "month": 11,
                "year": 2026,
                "title": "Grudzień 2026",
                "verse": "Krowa będzie się pasła.",
                "verseRef": "Iz 11,7",
                "events": [
                  {
                    "date": "2026-12-24",
                    "category": "service",
                    "title": "Wigilia Narodzenia Pańskiego",
                    "time": "16:00",
                    "place": "Kościół ewangelicko-augsburski Świętej Trójcy",
                    "address": "pl. S. Małachowskiego 1",
                    "details": "ks. Piotr Gaś\nks. Małgorzata Gaś\nks. Daniel Wiśniewski",
                    "note": ""
                  }
                ]
              }
            }
        """.trimIndent()
        val decImported = com.trinityutility.plan.domain.PlanJsonImporter.parse(generator2DecSample, settings)
            as com.trinityutility.plan.domain.PlanJsonImportResult.Success
        assertEquals(2026, decImported.plan.year)
        assertEquals(12, decImported.plan.month)
        val wigilia = decImported.blocks.first { it.kind() == BlockKind.SERVICE }
        assertEquals(24, wigilia.dayOfMonth)
        assertEquals(
            listOf(ServiceSlot("16:00", "ks. Piotr Gaś\nks. Małgorzata Gaś\nks. Daniel Wiśniewski", "")),
            wigilia.slots()
        )

        val invalid = com.trinityutility.plan.domain.PlanJsonImporter.parse("{bad json", settings)
        assert(invalid is com.trinityutility.plan.domain.PlanJsonImportResult.Error)
    }
}
