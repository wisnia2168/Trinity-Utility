package com.trinityutility.plan.domain

import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.DocumentBlockEntity
import com.trinityutility.plan.data.MonthlyPlanEntity
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.ServiceSlot
import com.trinityutility.plan.data.ServiceSlotCodec
import com.trinityutility.plan.data.TemplateGrid
import java.util.Calendar
import java.util.Locale

sealed interface PlanJsonImportResult {
    data class Success(
        val plan: MonthlyPlanEntity,
        val blocks: List<DocumentBlockEntity>,
        val skippedCount: Int
    ) : PlanJsonImportResult

    data class Error(val message: String) : PlanJsonImportResult
}

object PlanJsonImporter {

    fun parse(jsonText: String, parishSettings: ParishSettingsEntity): PlanJsonImportResult {
        val cleaned = jsonText.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return PlanJsonImportResult.Error("Wybrany plik .json jest pusty.")
        }

        val root = try {
            MiniJson.parse(cleaned) as? MiniJson.Obj
                ?: return PlanJsonImportResult.Error("Plik .json nie zawiera obiektu planu miesiąca.")
        } catch (_: Exception) {
            return PlanJsonImportResult.Error("Nie udało się odczytać pliku .json. Sprawdź poprawność formatu.")
        }

        val calendarObj = root.obj("calendar") ?: root
        val eventsArr = calendarObj.arr("events")
            ?: return PlanJsonImportResult.Error("Wybrany plik .json nie zawiera sekcji wydarzeń planu (calendar.events).")

        val eventObjs = eventsArr.items.mapNotNull { it as? MiniJson.Obj }
        val firstEventDate = eventObjs.firstNotNullOfOrNull { parseIsoDate(it.str("date")) }

        val rawYear = calendarObj.int("year") ?: firstEventDate?.first
            ?: Calendar.getInstance().get(Calendar.YEAR)
        val year = rawYear.coerceIn(2000, 2100)

        val month = resolveMonth(
            rawMonth = calendarObj.int("month"),
            titleText = calendarObj.str("title"),
            eventMonth = firstEventDate?.second
        )

        val quoteText = calendarObj.str("verse")?.trim().orEmpty()
        val quoteReference = calendarObj.str("verseRef")?.trim().orEmpty()

        val plan = MonthlyPlanEntity(
            year = year,
            month = month,
            quoteText = quoteText,
            quoteReference = quoteReference,
            quoteSourceUrl = "https://biblianacodzien.pl/",
            concertsSubtitle = parishSettings.defaultConcertsVenueNote,
            meetingsSubtitle = parishSettings.defaultMeetingsVenueNote
        )

        val sections = buildSections(eventObjs, year, month, parishSettings)
        val (placedBlocks, skippedCount) = placeSectionsOnGrid(sections)

        return PlanJsonImportResult.Success(
            plan = plan,
            blocks = placedBlocks,
            skippedCount = skippedCount
        )
    }

    private data class ChurchGroup(
        var place: String,
        var address: String,
        val services: MutableList<DocumentBlockEntity> = mutableListOf()
    )

    private sealed interface SlotUnit {
        data class Single(val block: DocumentBlockEntity) : SlotUnit
        data class HalfPair(val first: DocumentBlockEntity, val second: DocumentBlockEntity? = null) : SlotUnit

        fun blocks(): List<DocumentBlockEntity> = when (this) {
            is Single -> listOf(block)
            is HalfPair -> listOfNotNull(first, second)
        }
    }

    private fun buildSections(
        events: List<MiniJson.Obj>,
        year: Int,
        month: Int,
        parishSettings: ParishSettingsEntity
    ): List<List<SlotUnit>> {
        val churchGroups = LinkedHashMap<String, ChurchGroup>()
        val concerts = mutableListOf<DocumentBlockEntity>()
        val meetings = mutableListOf<DocumentBlockEntity>()

        for (ev in events) {
            val category = ev.str("category")?.trim()?.lowercase(Locale.ROOT).orEmpty()
            val day = parseDayFromIso(ev.str("date"), year, month)

            when (category) {
                "concert" -> {
                    val (cleanTitle, cleanVenue) = splitEventTitleAndVenue(
                        rawTitle = ev.str("title").orEmpty(),
                        explicitPlace = ev.str("place").orEmpty(),
                        explicitNote = ev.str("note").orEmpty()
                    )
                    concerts.add(
                        DocumentBlockEntity(
                            planId = 0L,
                            pageIndex = 0,
                            slotIndex = 0,
                            subSlotIndex = 0,
                            blockKind = BlockKind.EVENT.name,
                            title = cleanTitle.ifBlank { "Koncert" },
                            subtitle = cleanVenue,
                            dayOfMonth = day,
                            timeText = ev.str("time")?.trim().orEmpty()
                        )
                    )
                }

                "meeting" -> {
                    val (cleanTitle, cleanVenue) = splitEventTitleAndVenue(
                        rawTitle = ev.str("title").orEmpty(),
                        explicitPlace = ev.str("place").orEmpty(),
                        explicitNote = ev.str("note").orEmpty()
                    )
                    meetings.add(
                        DocumentBlockEntity(
                            planId = 0L,
                            pageIndex = 0,
                            slotIndex = 0,
                            subSlotIndex = 0,
                            blockKind = BlockKind.EVENT.name,
                            title = cleanTitle.ifBlank { "Spotkanie" },
                            subtitle = cleanVenue,
                            dayOfMonth = day,
                            timeText = ev.str("time")?.trim().orEmpty()
                        )
                    )
                }

                else -> {
                    val place = ev.str("place")?.trim().orEmpty()
                        .ifBlank { "Kościół ewangelicko-augsburski Świętej Trójcy" }
                    val address = ev.str("address")?.trim().orEmpty()
                    val key = place.lowercase(Locale("pl", "PL"))
                    val group = churchGroups.getOrPut(key) {
                        ChurchGroup(place = place, address = address)
                    }
                    if (group.address.isBlank() && address.isNotBlank()) {
                        group.address = address
                    }

                    val slots = parseServiceSlots(
                        rawTime = ev.str("time").orEmpty(),
                        rawDetails = ev.str("details").orEmpty()
                    )
                    group.services.add(
                        DocumentBlockEntity(
                            planId = 0L,
                            pageIndex = 0,
                            slotIndex = 0,
                            subSlotIndex = 0,
                            blockKind = BlockKind.SERVICE.name,
                            title = ev.str("title")?.trim().orEmpty().ifBlank { "Nabożeństwo" },
                            subtitle = ev.str("note")?.trim().orEmpty(),
                            dayOfMonth = day,
                            slotsJson = ServiceSlotCodec.encode(slots)
                        )
                    )
                }
            }
        }

        val sections = mutableListOf<List<SlotUnit>>()

        for (group in churchGroups.values) {
            if (group.services.isEmpty()) continue
            val units = mutableListOf<SlotUnit>()
            units.add(
                SlotUnit.Single(
                    DocumentBlockEntity(
                        planId = 0L,
                        pageIndex = 0,
                        slotIndex = 0,
                        subSlotIndex = 0,
                        blockKind = BlockKind.HEADER_CHURCH.name,
                        title = group.place,
                        subtitle = group.address
                    )
                )
            )
            group.services.forEach { units.add(SlotUnit.Single(it)) }
            sections.add(units)
        }

        if (concerts.isNotEmpty()) {
            val units = mutableListOf<SlotUnit>()
            units.add(
                SlotUnit.Single(
                    DocumentBlockEntity(
                        planId = 0L,
                        pageIndex = 0,
                        slotIndex = 0,
                        subSlotIndex = 0,
                        blockKind = BlockKind.HEADER_CONCERTS.name,
                        title = "Koncerty ${PolishCalendar.monthLocativePhrase(month)} $year r.:",
                        subtitle = parishSettings.defaultConcertsVenueNote
                    )
                )
            )
            concerts.chunked(2).forEach { pair ->
                units.add(SlotUnit.HalfPair(pair[0], pair.getOrNull(1)))
            }
            sections.add(units)
        }

        if (meetings.isNotEmpty()) {
            val units = mutableListOf<SlotUnit>()
            units.add(
                SlotUnit.Single(
                    DocumentBlockEntity(
                        planId = 0L,
                        pageIndex = 0,
                        slotIndex = 0,
                        subSlotIndex = 0,
                        blockKind = BlockKind.HEADER_MEETINGS.name,
                        title = "Spotkania ${PolishCalendar.monthLocativePhrase(month)} $year r.:",
                        subtitle = parishSettings.defaultMeetingsVenueNote
                    )
                )
            )
            meetings.chunked(2).forEach { pair ->
                units.add(SlotUnit.HalfPair(pair[0], pair.getOrNull(1)))
            }
            sections.add(units)
        }

        return sections
    }

    private fun placeSectionsOnGrid(sections: List<List<SlotUnit>>): Pair<List<DocumentBlockEntity>, Int> {
        if (sections.isEmpty()) return emptyList<DocumentBlockEntity>() to 0

        val totalSlotsNeeded = sections.sumOf { it.size }
        val totalCapacity = (0 until TemplateGrid.PAGE_COUNT).sumOf { TemplateGrid.slotCountForPage(it) }
        val tightPacking = totalSlotsNeeded > totalCapacity

        val result = mutableListOf<DocumentBlockEntity>()
        var skippedCount = 0
        var page = 0
        var slot = 0

        fun advanceCursor() {
            slot++
            while (page < TemplateGrid.PAGE_COUNT && slot >= TemplateGrid.slotCountForPage(page)) {
                page++
                slot = 0
            }
        }

        sections.forEachIndexed { secIdx, section ->
            if (!tightPacking && secIdx > 0 && slot > 0 && page < TemplateGrid.PAGE_COUNT - 1) {
                val remainingOnCurrentPage = TemplateGrid.slotCountForPage(page) - slot
                val remainingPagesCapacity = ((page + 1) until TemplateGrid.PAGE_COUNT)
                    .sumOf { TemplateGrid.slotCountForPage(it) }
                val remainingSlotsNeeded = sections.drop(secIdx).sumOf { it.size }

                if (section.size > remainingOnCurrentPage && remainingSlotsNeeded <= remainingPagesCapacity) {
                    page++
                    slot = 0
                }
            }

            for (unit in section) {
                if (page >= TemplateGrid.PAGE_COUNT) {
                    skippedCount += unit.blocks().size
                    continue
                }
                when (unit) {
                    is SlotUnit.Single -> {
                        result.add(
                            unit.block.copy(
                                pageIndex = page,
                                slotIndex = slot,
                                subSlotIndex = 0
                            )
                        )
                    }
                    is SlotUnit.HalfPair -> {
                        result.add(
                            unit.first.copy(
                                pageIndex = page,
                                slotIndex = slot,
                                subSlotIndex = 0
                            )
                        )
                        unit.second?.let { secondBlock ->
                            result.add(
                                secondBlock.copy(
                                    pageIndex = page,
                                    slotIndex = slot,
                                    subSlotIndex = 1
                                )
                            )
                        }
                    }
                }
                advanceCursor()
            }
        }

        return result to skippedCount
    }

    internal fun resolveMonth(rawMonth: Int?, titleText: String?, eventMonth: Int?): Int {
        val titleMonth = parseMonthFromTitle(titleText)
        if (rawMonth != null) {
            val zeroBased = rawMonth + 1
            if (titleMonth != null) {
                if (zeroBased == titleMonth) return zeroBased
                if (rawMonth == titleMonth && rawMonth in 1..12) return rawMonth
            }
            if (eventMonth != null) {
                if (zeroBased == eventMonth) return zeroBased
                if (rawMonth == eventMonth && rawMonth in 1..12) return rawMonth
            }
            return zeroBased.coerceIn(1, 12)
        }
        return (titleMonth ?: eventMonth ?: 1).coerceIn(1, 12)
    }

    private fun parseMonthFromTitle(titleText: String?): Int? {
        if (titleText.isNullOrBlank()) return null
        val lower = titleText.lowercase(Locale("pl", "PL"))
        for (m in 1..12) {
            val nom = PolishCalendar.monthName(m).lowercase(Locale("pl", "PL"))
            val gen = PolishCalendar.monthGenitiveName(m).lowercase(Locale("pl", "PL"))
            if (lower.contains(nom) || lower.contains(gen)) return m
        }
        return null
    }

    private fun parseIsoDate(raw: String?): Triple<Int, Int, Int>? {
        if (raw.isNullOrBlank()) return null
        val match = Regex("(\\d{4})-(\\d{1,2})-(\\d{1,2})").find(raw.trim()) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (m !in 1..12 || d !in 1..31) return null
        return Triple(y, m, d)
    }

    private fun parseDayFromIso(rawDate: String?, fallbackYear: Int, fallbackMonth: Int): Int {
        val parsed = parseIsoDate(rawDate)
        val maxDays = PolishCalendar.daysInMonth(fallbackYear, fallbackMonth)
        return (parsed?.third ?: 1).coerceIn(1, maxDays)
    }

    internal fun parseServiceSlots(rawTime: String, rawDetails: String): List<ServiceSlot> {
        val timeLines = rawTime.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val detailLines = rawDetails.lines().map { it.trim() }.filter { it.isNotEmpty() }

        fun isNoteLine(line: String): Boolean {
            val l = line.lowercase(Locale("pl", "PL"))
            return (l.startsWith("(") && l.endsWith(")")) || l.contains("komuni")
        }

        if (timeLines.isEmpty()) {
            if (detailLines.isEmpty()) return emptyList()
            val pastors = detailLines.filterNot(::isNoteLine).joinToString("\n")
            val notes = detailLines.filter(::isNoteLine).joinToString("\n")
            return listOf(ServiceSlot(time = "", pastors = pastors, note = notes))
        }

        if (timeLines.size == 1) {
            val pastors = detailLines.filterNot(::isNoteLine).joinToString("\n")
            val notes = detailLines.filter(::isNoteLine).joinToString("\n")
            return listOf(ServiceSlot(time = timeLines[0], pastors = pastors, note = notes))
        }

        // Multiple times: pair each non-note line with any following note lines
        val grouped = mutableListOf<Pair<String, MutableList<String>>>()
        for (line in detailLines) {
            if (isNoteLine(line)) {
                if (grouped.isEmpty()) {
                    grouped.add("" to mutableListOf(line))
                } else {
                    grouped.last().second.add(line)
                }
            } else {
                grouped.add(line to mutableListOf())
            }
        }

        val slots = mutableListOf<ServiceSlot>()
        for (i in timeLines.indices) {
            val time = timeLines[i]
            if (i < timeLines.lastIndex) {
                val entry = grouped.getOrNull(i)
                slots.add(
                    ServiceSlot(
                        time = time,
                        pastors = entry?.first.orEmpty(),
                        note = entry?.second?.joinToString("\n").orEmpty()
                    )
                )
            } else {
                val remaining = if (i < grouped.size) grouped.subList(i, grouped.size) else emptyList()
                val pastors = remaining.mapNotNull { it.first.takeIf(String::isNotBlank) }.joinToString("\n")
                val notes = remaining.flatMap { it.second }.joinToString("\n")
                slots.add(ServiceSlot(time = time, pastors = pastors, note = notes))
            }
        }
        return slots
    }

    internal fun splitEventTitleAndVenue(
        rawTitle: String,
        explicitPlace: String,
        explicitNote: String
    ): Pair<String, String> {
        val trimmed = rawTitle.trim()
        val explicitVenue = explicitPlace.trim().ifBlank { explicitNote.trim() }
        if (explicitVenue.isNotBlank()) {
            return trimmed to explicitVenue
        }
        val match = Regex("^(.+?)\\s*\\(([^()]{2,80})\\)\\s*$").matchEntire(trimmed)
        return if (match != null) {
            match.groupValues[1].trim() to match.groupValues[2].trim()
        } else {
            trimmed to ""
        }
    }

    private object MiniJson {
        sealed interface Val
        data class Obj(val map: Map<String, Val>) : Val {
            fun obj(key: String): Obj? = map[key] as? Obj
            fun arr(key: String): Arr? = map[key] as? Arr
            fun str(key: String): String? = (map[key] as? Str)?.value
            fun int(key: String): Int? = (map[key] as? Num)?.value?.toInt()
        }
        data class Arr(val items: List<Val>) : Val
        data class Str(val value: String) : Val
        data class Num(val value: Double) : Val
        data class Bool(val value: Boolean) : Val
        data object Null : Val

        fun parse(input: String): Val {
            val parser = Parser(input)
            val result = parser.parseValue()
            parser.skipWs()
            if (!parser.eof()) {
                throw IllegalArgumentException("Unexpected trailing characters in JSON")
            }
            return result
        }

        private class Parser(private val s: String) {
            private var pos = 0

            fun eof(): Boolean = pos >= s.length

            fun skipWs() {
                while (pos < s.length && s[pos].isWhitespace()) pos++
            }

            fun parseValue(): Val {
                skipWs()
                if (eof()) throw IllegalArgumentException("Unexpected end of JSON")
                return when (val c = s[pos]) {
                    '{' -> parseObj()
                    '[' -> parseArr()
                    '"' -> Str(parseString())
                    't' -> {
                        expect("true")
                        Bool(true)
                    }
                    'f' -> {
                        expect("false")
                        Bool(false)
                    }
                    'n' -> {
                        expect("null")
                        Null
                    }
                    '-', in '0'..'9' -> Num(parseNumber())
                    else -> throw IllegalArgumentException("Unexpected char '$c' at $pos")
                }
            }

            private fun parseObj(): Obj {
                pos++ // '{'
                skipWs()
                val map = LinkedHashMap<String, Val>()
                if (!eof() && s[pos] == '}') {
                    pos++
                    return Obj(map)
                }
                while (true) {
                    skipWs()
                    if (eof() || s[pos] != '"') throw IllegalArgumentException("Expected string key at $pos")
                    val key = parseString()
                    skipWs()
                    if (eof() || s[pos] != ':') throw IllegalArgumentException("Expected ':' at $pos")
                    pos++
                    val value = parseValue()
                    map[key] = value
                    skipWs()
                    if (eof()) throw IllegalArgumentException("Unterminated object")
                    when (s[pos]) {
                        ',' -> pos++
                        '}' -> {
                            pos++
                            return Obj(map)
                        }
                        else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                    }
                }
            }

            private fun parseArr(): Arr {
                pos++ // '['
                skipWs()
                val list = mutableListOf<Val>()
                if (!eof() && s[pos] == ']') {
                    pos++
                    return Arr(list)
                }
                while (true) {
                    list.add(parseValue())
                    skipWs()
                    if (eof()) throw IllegalArgumentException("Unterminated array")
                    when (s[pos]) {
                        ',' -> pos++
                        ']' -> {
                            pos++
                            return Arr(list)
                        }
                        else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                    }
                }
            }

            private fun parseString(): String {
                pos++ // '"'
                val sb = StringBuilder()
                while (pos < s.length) {
                    val c = s[pos++]
                    when (c) {
                        '"' -> return sb.toString()
                        '\\' -> {
                            if (pos >= s.length) throw IllegalArgumentException("Unterminated escape")
                            when (val esc = s[pos++]) {
                                '"', '\\', '/' -> sb.append(esc)
                                'b' -> sb.append('\b')
                                'f' -> sb.append('\u000C')
                                'n' -> sb.append('\n')
                                'r' -> sb.append('\r')
                                't' -> sb.append('\t')
                                'u' -> {
                                    if (pos + 4 > s.length) throw IllegalArgumentException("Invalid unicode escape")
                                    val hex = s.substring(pos, pos + 4)
                                    sb.append(hex.toInt(16).toChar())
                                    pos += 4
                                }
                                else -> throw IllegalArgumentException("Invalid escape '\\$esc'")
                            }
                        }
                        else -> sb.append(c)
                    }
                }
                throw IllegalArgumentException("Unterminated string")
            }

            private fun parseNumber(): Double {
                val start = pos
                if (s[pos] == '-') pos++
                while (pos < s.length && s[pos].isDigit()) pos++
                if (pos < s.length && s[pos] == '.') {
                    pos++
                    while (pos < s.length && s[pos].isDigit()) pos++
                }
                if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                    pos++
                    if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                    while (pos < s.length && s[pos].isDigit()) pos++
                }
                return s.substring(start, pos).toDouble()
            }

            private fun expect(token: String) {
                if (!s.startsWith(token, pos)) throw IllegalArgumentException("Expected '$token' at $pos")
                pos += token.length
            }
        }
    }
}
