package com.trinityutility.plan.data

data class ServiceSlot(
    val time: String,
    val pastors: String,
    val note: String = ""
) {
    fun pastorsLines(): List<String> =
        pastors.split(',', '\n', ';')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
}

object ServiceSlotCodec {
    private fun escape(s: String): String =
        s.replace("\\", "\\\\").replace("|", "\\p").replace("\n", "\\n")

    private fun unescape(s: String): String {
        val sb = StringBuilder()
        var i = 0
        while (i < s.length) {
            if (s[i] == '\\' && i + 1 < s.length) {
                when (s[i + 1]) {
                    '\\' -> sb.append('\\')
                    'p' -> sb.append('|')
                    'n' -> sb.append('\n')
                    else -> sb.append(s[i + 1])
                }
                i += 2
            } else {
                sb.append(s[i])
                i++
            }
        }
        return sb.toString()
    }

    fun encode(slots: List<ServiceSlot>): String {
        return slots.joinToString("\n") { slot ->
            "${escape(slot.time)}|${escape(slot.pastors)}|${escape(slot.note)}"
        }
    }

    fun decode(raw: String): List<ServiceSlot> {
        if (raw.isBlank()) return emptyList()
        return raw.lines()
            .filter { it.isNotBlank() }
            .mapNotNull { line ->
                val parts = line.split("|")
                if (parts.isEmpty()) null
                else ServiceSlot(
                    time = unescape(parts.getOrElse(0) { "" }),
                    pastors = unescape(parts.getOrElse(1) { "" }),
                    note = unescape(parts.getOrElse(2) { "" })
                )
            }
    }
}

enum class PlanFontStyle(
    val displayName: String,
    val description: String
) {
    LEAGUE_SPARTAN("League Spartan", "Domyślna czcionka planu"),
    LATO("Lato", "Zwykłe Lato + Lato Black"),
    FUTURA_PT("Futura PT", "Geometryczna Futura PT")
}

data class ParishSettingsEntity(
    val id: Int = 1,
    val parishNameLine1: String = "Parafia",
    val parishNameLine2: String = "Ewangelicko-Augsburska",
    val parishNameLine3: String = "Świętej Trójcy w Warszawie",
    val headerBadgeText: String = "KALENDARZ PARAFIALNY",
    val addressPhone: String = "00-062 Warszawa, ul. Kredytowa 4; tel.: 22 556-46-60",
    val websiteEmail: String = "www.trojca.waw.pl  e-mail: warszawa-trojca@luteranie.pl",
    val youtubeNote: String = "transmisja nabożeństwa głównego przez YouTube",
    val socialLinks: String = "Facebook: @luteraniewwarszawie  |  YouTube: Luteranie w Warszawie  |  Instagram: @trojcaluteranie",
    val defaultConcertsVenueNote: String = "Odbywają się w kościele Świętej Trójcy na pl. Małachowskiego 1",
    val defaultMeetingsVenueNote: String = "Odbywają się przy ul. Kredytowej 4 oraz w kościele Świętej Trójcy na pl. Małachowskiego 1",
    val savedPastorsCsv: String = "ks. Piotr Gaś,ks. Daniel Wiśniewski,ks. Sebastian Madejski,ks. Grzegorz Giemza,bp Jan Cieślar,ks. Małgorzata Gaś",
    val planFontStyle: String = PlanFontStyle.LEAGUE_SPARTAN.name
) {
    fun pastorsList(): List<String> =
        savedPastorsCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    fun resolvedFontStyle(): PlanFontStyle =
        PlanFontStyle.entries.firstOrNull { it.name == planFontStyle } ?: PlanFontStyle.LEAGUE_SPARTAN
}

data class ChurchLocationEntity(
    val id: Long = 0L,
    val name: String,
    val address: String,
    val defaultTimesCsv: String,
    val sortOrder: Int
) {
    fun defaultTimesList(): List<String> =
        defaultTimesCsv.split(",").map { it.trim() }.filter { it.isNotEmpty() }
}

data class MonthlyPlanEntity(
    val id: Long = 0L,
    val year: Int,
    val month: Int,
    val quoteText: String = "",
    val quoteReference: String = "",
    val quoteSourceUrl: String = "https://biblianacodzien.pl/",
    val concertsSubtitle: String = "",
    val meetingsSubtitle: String = "",
    val compactMode: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

enum class BlockKind {
    HEADER_CHURCH,
    HEADER_CONCERTS,
    HEADER_MEETINGS,
    SERVICE,
    EVENT;

    fun isHeader(): Boolean =
        this == HEADER_CHURCH || this == HEADER_CONCERTS || this == HEADER_MEETINGS

    fun isHalfSlot(): Boolean = this == EVENT
}

data class DocumentBlockEntity(
    val id: Long = 0L,
    val planId: Long,
    val pageIndex: Int, // 0..3
    val slotIndex: Int, // 0..7 on page 0; 0..9 on pages 1..3
    val blockKind: String,
    val title: String = "",
    val subtitle: String = "",
    val dayOfMonth: Int = 1,
    val timeText: String = "",
    val slotsJson: String = "[]",
    val subSlotIndex: Int = 0 // 0 = upper half / full slot, 1 = lower half
) {
    fun kind(): BlockKind =
        BlockKind.entries.firstOrNull { it.name == blockKind } ?: BlockKind.SERVICE

    fun slots(): List<ServiceSlot> = ServiceSlotCodec.decode(slotsJson)
}

object TemplateGrid {
    const val PAGE_COUNT = 4
    const val PAGE_1_SLOTS = 9
    const val OTHER_PAGE_SLOTS = 11

    fun slotCountForPage(pageIndex: Int): Int =
        if (pageIndex == 0) PAGE_1_SLOTS else OTHER_PAGE_SLOTS

    fun allPositions(): List<Pair<Int, Int>> = buildList {
        for (p in 0 until PAGE_COUNT) {
            for (s in 0 until slotCountForPage(p)) {
                add(p to s)
            }
        }
    }
}

data class PlanWithDetails(
    val plan: MonthlyPlanEntity,
    val blocks: List<DocumentBlockEntity>
) {
    fun blocksAt(pageIndex: Int, slotIndex: Int): List<DocumentBlockEntity> =
        blocks.filter { it.pageIndex == pageIndex && it.slotIndex == slotIndex }
            .sortedWith(compareBy<DocumentBlockEntity> { it.subSlotIndex }.thenBy { it.id })

    fun blockAt(pageIndex: Int, slotIndex: Int, subSlotIndex: Int = 0): DocumentBlockEntity? =
        blocks.firstOrNull { it.pageIndex == pageIndex && it.slotIndex == slotIndex && it.subSlotIndex == subSlotIndex }

    fun orderedBlocks(): List<DocumentBlockEntity> =
        blocks.sortedWith(
            compareBy<DocumentBlockEntity> { it.pageIndex }
                .thenBy { it.slotIndex }
                .thenBy { it.subSlotIndex }
                .thenBy { it.id }
        )

    fun findNearestHeaderAbove(pageIndex: Int, slotIndex: Int): DocumentBlockEntity? {
        return orderedBlocks()
            .filter { b ->
                b.kind().isHeader() &&
                    (b.pageIndex < pageIndex || (b.pageIndex == pageIndex && b.slotIndex < slotIndex))
            }
            .lastOrNull()
    }

    fun findNextEmptySlotAfter(pageIndex: Int, slotIndex: Int): Pair<Int, Int>? {
        val occupied = blocks.map { it.pageIndex to it.slotIndex }.toSet()
        val all = TemplateGrid.allPositions()
        val startIdx = all.indexOfFirst { it.first == pageIndex && it.second == slotIndex }
        if (startIdx >= 0) {
            for (i in (startIdx + 1) until all.size) {
                if (all[i] !in occupied) return all[i]
            }
        }
        return all.firstOrNull { it !in occupied }
    }

    fun findNextEmptyPositionAfter(block: DocumentBlockEntity): Triple<Int, Int, Int>? {
        if (!block.kind().isHalfSlot()) {
            val slot = findNextEmptySlotAfter(block.pageIndex, block.slotIndex) ?: return null
            return Triple(slot.first, slot.second, 0)
        }

        val allHalfPositions = TemplateGrid.allPositions().flatMap { (p, s) ->
            listOf(Triple(p, s, 0), Triple(p, s, 1))
        }
        val current = Triple(block.pageIndex, block.slotIndex, block.subSlotIndex.coerceIn(0, 1))
        val startIdx = allHalfPositions.indexOf(current).coerceAtLeast(0)
        val orderedCandidates = allHalfPositions.drop(startIdx + 1) + allHalfPositions.take(startIdx)

        return orderedCandidates.firstOrNull { (p, s, sub) ->
            val atSlot = blocksAt(p, s)
            when {
                atSlot.isEmpty() -> sub == 0 || (p == block.pageIndex && s == block.slotIndex)
                atSlot.any { !it.kind().isHalfSlot() } -> false
                else -> atSlot.none { it.subSlotIndex == sub }
            }
        }
    }
}
