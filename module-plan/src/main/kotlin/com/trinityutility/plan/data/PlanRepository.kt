package com.trinityutility.plan.data

import com.trinityutility.plan.domain.PlanJsonImportResult
import com.trinityutility.plan.domain.PlanJsonImporter
import com.trinityutility.plan.domain.PolishCalendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed interface ImportPlanOutcome {
    data class Success(
        val planId: Long,
        val monthYearTitle: String,
        val skippedCount: Int
    ) : ImportPlanOutcome

    data class Error(val message: String) : ImportPlanOutcome
}

class PlanRepository(private val dao: PlanDao) {

    fun observeParishSettings(): Flow<ParishSettingsEntity> =
        dao.observeParishSettings().map { it ?: ParishSettingsEntity() }

    fun observeChurchLocations(): Flow<List<ChurchLocationEntity>> =
        dao.observeChurchLocations()

    fun observeAllPlans(): Flow<List<PlanWithDetails>> =
        dao.observeAllPlansWithDetails()

    fun observePlan(planId: Long): Flow<PlanWithDetails?> =
        dao.observePlanWithDetails(planId)

    suspend fun getMostRecentPlanId(): Long? = dao.getMostRecentPlanId()

    suspend fun ensureDefaultsInitialized() {
        if (dao.getParishSettingsOnce() == null) {
            dao.upsertParishSettings(ParishSettingsEntity())
        }
        if (dao.getChurchLocationsOnce().isEmpty()) {
            defaultChurches().forEach { dao.upsertChurchLocation(it) }
        }
    }

    suspend fun saveParishSettings(settings: ParishSettingsEntity) {
        dao.upsertParishSettings(settings)
    }

    suspend fun updatePlanFontStyle(fontStyle: PlanFontStyle) {
        ensureDefaultsInitialized()
        val current = dao.getParishSettingsOnce() ?: ParishSettingsEntity()
        if (current.planFontStyle != fontStyle.name) {
            dao.upsertParishSettings(current.copy(planFontStyle = fontStyle.name))
        }
    }

    suspend fun saveChurchLocation(location: ChurchLocationEntity): Long =
        dao.upsertChurchLocation(location)

    suspend fun deleteChurchLocation(id: Long) {
        dao.deleteChurchLocationById(id)
    }

    suspend fun createBlankPlan(year: Int, month: Int): Long {
        ensureDefaultsInitialized()
        val settings = dao.getParishSettingsOnce() ?: ParishSettingsEntity()
        val planId = dao.insertPlan(
            MonthlyPlanEntity(
                year = year,
                month = month,
                concertsSubtitle = settings.defaultConcertsVenueNote,
                meetingsSubtitle = settings.defaultMeetingsVenueNote
            )
        )

        val churches = dao.getChurchLocationsOnce().ifEmpty { defaultChurches() }
        val defaults = defaultChurches()
        val trojcy = churches.firstOrNull { it.name.contains("Trójcy", ignoreCase = true) } ?: defaults[0]
        val tabita = churches.firstOrNull { it.name.contains("Tabit", ignoreCase = true) } ?: defaults[1]
        val wlochy = churches.firstOrNull { it.name.contains("Włoch", ignoreCase = true) } ?: defaults[2]

        val sundays = PolishCalendar.sundaysInMonth(year, month)
        val initialBlocks = buildList {
            listOf(
                0 to trojcy,
                1 to tabita,
                2 to wlochy
            ).forEach { (pageIndex, church) ->
                add(
                    DocumentBlockEntity(
                        planId = planId,
                        pageIndex = pageIndex,
                        slotIndex = 0,
                        blockKind = BlockKind.HEADER_CHURCH.name,
                        title = church.name,
                        subtitle = church.address
                    )
                )
                val maxSlots = TemplateGrid.slotCountForPage(pageIndex)
                val slots = church.defaultTimesList()
                    .ifEmpty { listOf("10:00") }
                    .map { ServiceSlot(time = it, pastors = "") }
                val encodedSlots = ServiceSlotCodec.encode(slots)

                sundays.forEachIndexed { idx, sunday ->
                    val slotIdx = idx + 1
                    if (slotIdx < maxSlots) {
                        add(
                            DocumentBlockEntity(
                                planId = planId,
                                pageIndex = pageIndex,
                                slotIndex = slotIdx,
                                blockKind = BlockKind.SERVICE.name,
                                title = PolishCalendar.suggestLiturgicalTitle(year, month, sunday),
                                subtitle = "",
                                dayOfMonth = sunday,
                                slotsJson = encodedSlots
                            )
                        )
                    }
                }
            }
        }

        if (initialBlocks.isNotEmpty()) {
            dao.insertBlocks(initialBlocks)
        }
        return planId
    }

    suspend fun addDefaultServiceBlockAt(
        planId: Long,
        pageIndex: Int,
        slotIndex: Int
    ): Long? {
        val details = dao.getPlanWithDetailsOnce(planId) ?: return null
        if (details.blocksAt(pageIndex, slotIndex).isNotEmpty()) return null

        val nearestHeader = details.findNearestHeaderAbove(pageIndex, slotIndex)
        val headerTitle = nearestHeader?.title.orEmpty()
        val churches = dao.getChurchLocationsOnce().ifEmpty { defaultChurches() }

        val defaultSlots = when {
            headerTitle.contains("Trójcy", ignoreCase = true) -> listOf(
                ServiceSlot("10:30", ""),
                ServiceSlot("19:00", "")
            )
            headerTitle.contains("Tabit", ignoreCase = true) -> listOf(
                ServiceSlot("11:00", "")
            )
            headerTitle.contains("Włoch", ignoreCase = true) -> listOf(
                ServiceSlot("10:00", "")
            )
            else -> {
                val matched = churches.firstOrNull {
                    headerTitle.isNotBlank() && it.name.equals(headerTitle, ignoreCase = true)
                }
                val times = matched?.defaultTimesList()?.ifEmpty { listOf("10:00") } ?: listOf("10:30", "19:00")
                times.map { ServiceSlot(it, "") }
            }
        }

        val blockId = dao.insertBlock(
            DocumentBlockEntity(
                planId = planId,
                pageIndex = pageIndex,
                slotIndex = slotIndex,
                blockKind = BlockKind.SERVICE.name,
                title = "Nabożeństwo",
                subtitle = "",
                dayOfMonth = 1,
                slotsJson = ServiceSlotCodec.encode(defaultSlots)
            )
        )
        touchPlan(planId)
        return blockId
    }

    suspend fun addHeaderBlockAt(
        planId: Long,
        pageIndex: Int,
        slotIndex: Int,
        kind: BlockKind,
        title: String,
        subtitle: String
    ): Long? {
        val details = dao.getPlanWithDetailsOnce(planId) ?: return null
        if (details.blocksAt(pageIndex, slotIndex).isNotEmpty()) return null

        val blockId = dao.insertBlock(
            DocumentBlockEntity(
                planId = planId,
                pageIndex = pageIndex,
                slotIndex = slotIndex,
                blockKind = kind.name,
                title = title.trim(),
                subtitle = subtitle.trim()
            )
        )
        touchPlan(planId)
        return blockId
    }

    suspend fun addEventBlockAt(
        planId: Long,
        pageIndex: Int,
        slotIndex: Int,
        subSlotIndex: Int = 0,
        title: String? = null,
        timeText: String? = null,
        venueSubtitle: String = ""
    ): Long? {
        val details = dao.getPlanWithDetailsOnce(planId) ?: return null
        val atSlot = details.blocksAt(pageIndex, slotIndex)
        if (atSlot.any { !it.kind().isHalfSlot() }) return null
        val normalizedSub = subSlotIndex.coerceIn(0, 1)
        if (atSlot.any { it.subSlotIndex == normalizedSub }) return null

        val nearestHeader = details.findNearestHeaderAbove(pageIndex, slotIndex)
        val isConcertSection = nearestHeader?.kind() == BlockKind.HEADER_CONCERTS
        val resolvedTitle = title?.trim()?.ifBlank { null }
            ?: if (isConcertSection) "Koncert" else "Spotkanie"
        val resolvedTime = timeText?.trim()?.ifBlank { null }
            ?: if (isConcertSection) "12:00" else "17:30"

        val blockId = dao.insertBlock(
            DocumentBlockEntity(
                planId = planId,
                pageIndex = pageIndex,
                slotIndex = slotIndex,
                subSlotIndex = normalizedSub,
                blockKind = BlockKind.EVENT.name,
                title = resolvedTitle,
                subtitle = venueSubtitle.trim(),
                dayOfMonth = 1,
                timeText = resolvedTime
            )
        )
        touchPlan(planId)
        return blockId
    }

    suspend fun saveBlock(block: DocumentBlockEntity) {
        if (block.id == 0L) {
            dao.insertBlock(block)
        } else {
            dao.updateBlock(block)
        }
        touchPlan(block.planId)
    }

    suspend fun duplicateBlock(block: DocumentBlockEntity): Boolean {
        val details = dao.getPlanWithDetailsOnce(block.planId) ?: return false
        val targetPos = details.findNextEmptyPositionAfter(block) ?: return false
        dao.insertBlock(
            block.copy(
                id = 0L,
                pageIndex = targetPos.first,
                slotIndex = targetPos.second,
                subSlotIndex = targetPos.third
            )
        )
        touchPlan(block.planId)
        return true
    }

    suspend fun moveOrSwapBlock(
        planId: Long,
        blockId: Long,
        toPage: Int,
        toSlot: Int,
        toSubSlot: Int
    ) {
        dao.moveOrSwapBlock(planId, blockId, toPage, toSlot, toSubSlot)
        touchPlan(planId)
    }

    suspend fun deleteBlock(planId: Long, blockId: Long) {
        dao.deleteBlockById(blockId)
        touchPlan(planId)
    }

    suspend fun updatePlan(plan: MonthlyPlanEntity) {
        dao.updatePlan(plan.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun deletePlan(planId: Long) {
        dao.deletePlanById(planId)
    }

    suspend fun importPlanFromJson(jsonText: String): ImportPlanOutcome {
        ensureDefaultsInitialized()
        val settings = dao.getParishSettingsOnce() ?: ParishSettingsEntity()
        return when (val parsed = PlanJsonImporter.parse(jsonText, settings)) {
            is PlanJsonImportResult.Error -> ImportPlanOutcome.Error(parsed.message)
            is PlanJsonImportResult.Success -> {
                val planId = dao.insertPlan(parsed.plan)
                if (parsed.blocks.isNotEmpty()) {
                    dao.insertBlocks(parsed.blocks.map { it.copy(planId = planId) })
                }
                ImportPlanOutcome.Success(
                    planId = planId,
                    monthYearTitle = PolishCalendar.monthYearTitle(parsed.plan.year, parsed.plan.month),
                    skippedCount = parsed.skippedCount
                )
            }
        }
    }

    suspend fun loadListopad2026ExamplePlan(): Long {
        ensureDefaultsInitialized()
        val planId = dao.insertPlan(
            MonthlyPlanEntity(
                year = 2026,
                month = 11,
                quoteText = "Rozsądzać będzie narody i rozstrzygać sprawy wielu ludów. I przekują swoje miecze na lemiesze, a swoje włócznie na sierpy. Żaden naród nie podniesie miecza przeciwko drugiemu narodowi i nie będą się już uczyć sztuki wojennej.",
                quoteReference = "Iz 2,4",
                quoteSourceUrl = "https://biblianacodzien.pl/",
                concertsSubtitle = "Odbywają się w kościele Świętej Trójcy na pl. Małachowskiego 1",
                meetingsSubtitle = "Odbywają się przy ul. Kredytowej 4 oraz w kościele Świętej Trójcy na pl. Małachowskiego 1"
            )
        )

        val blocks = listOf(
            // Page 1 (8 slots: 0..7)
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 0,
                blockKind = BlockKind.HEADER_CHURCH.name,
                title = "Kościół ewangelicko-augsburski Świętej Trójcy",
                subtitle = "pl. S. Małachowskiego 1"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 1,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 1,
                title = "22. Niedziela po Trójcy Świętej",
                subtitle = "(Pamiątka Umarłych / Pamiątka Świętych Pańskich)",
                slotsJson = ServiceSlotCodec.encode(
                    listOf(ServiceSlot("10:30", "ks. Piotr Gaś"), ServiceSlot("19:00", "ks. Piotr Gaś"))
                )
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 2,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 2,
                title = "Nabożeństwo Ekumeniczne",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("18:00", "")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 3,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 8,
                title = "3. Niedziela przed końcem Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(
                    listOf(ServiceSlot("10:30", "ks. Piotr Gaś"), ServiceSlot("19:00", "ks. Daniel Wiśniewski"))
                )
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 4,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 15,
                title = "Przedostatnia Niedziela Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(
                    listOf(ServiceSlot("10:30", "ks. Piotr Gaś"), ServiceSlot("19:00", "ks. Piotr Gaś"))
                )
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 5,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 22,
                title = "Ostatnia Niedziela Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(
                    listOf(ServiceSlot("10:30", "ks. Piotr Gaś"), ServiceSlot("19:00", "ks. Sebastian Madejski"))
                )
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 6,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 23,
                title = "Nabożeństwo Ekumeniczne",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("19:00", "")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 0, slotIndex = 7,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 29,
                title = "1. Niedziela Adwentu",
                slotsJson = ServiceSlotCodec.encode(
                    listOf(ServiceSlot("10:30", "ks. Piotr Gaś"), ServiceSlot("19:00", "ks. Piotr Gaś"))
                )
            ),

            // Page 2 (10 slots: 0..9)
            DocumentBlockEntity(
                planId = planId, pageIndex = 1, slotIndex = 0,
                blockKind = BlockKind.HEADER_CHURCH.name,
                title = "Kaplica Tabita w Konstancinie-Jeziornie",
                subtitle = "ul. Długa 43, Ewangelicki Ośrodek Diakonii"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 1, slotIndex = 1,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 1,
                title = "22. Niedziela po Trójcy Świętej",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("11:00", "ks. Sebastian Madejski", "(z Komunią Świętą)")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 1, slotIndex = 2,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 8,
                title = "3. Niedziela przed końcem Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("11:00", "ks. Sebastian Madejski")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 1, slotIndex = 3,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 15,
                title = "Przedostatnia Niedziela Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("11:00", "ks. Daniel Wiśniewski", "(z Komunią Świętą)")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 1, slotIndex = 4,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 22,
                title = "Ostatnia Niedziela Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("11:00", "ks. Sebastian Madejski")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 1, slotIndex = 5,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 29,
                title = "1. Niedziela Adwentu",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("11:00", "ks. Daniel Wiśniewski", "(z Komunią Świętą)")))
            ),

            // Page 3 (10 slots: 0..9)
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 0,
                blockKind = BlockKind.HEADER_CHURCH.name,
                title = "Kościół Objawienia Pańskiego w Warszawie-Włochach",
                subtitle = "ul. Cietrzewia 22"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 1,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 1,
                title = "22. Niedziela po Trójcy Świętej",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("10:00", "ks. Daniel Wiśniewski")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 2,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 8,
                title = "3. Niedziela przed końcem Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("10:00", "ks. Daniel Wiśniewski", "(z Komunią Świętą)")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 3,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 15,
                title = "Przedostatnia Niedziela Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("10:00", "ks. Sebastian Madejski")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 4,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 22,
                title = "Ostatnia Niedziela Roku Kościelnego",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("10:00", "ks. Daniel Wiśniewski", "(z Komunią Świętą)")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 5,
                blockKind = BlockKind.SERVICE.name, dayOfMonth = 29,
                title = "1. Niedziela Adwentu",
                slotsJson = ServiceSlotCodec.encode(listOf(ServiceSlot("10:00", "ks. Sebastian Madejski")))
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 6,
                blockKind = BlockKind.HEADER_CONCERTS.name,
                title = "Koncerty w listopadzie 2026 r.:",
                subtitle = "Odbywają się w kościele Świętej Trójcy na pl. Małachowskiego 1"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 7, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 4, timeText = "12:00",
                title = "Koncert w porze lunchu"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 7, subSlotIndex = 1,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 8, timeText = "17:00",
                title = "Koncert reformacyjny"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 8, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 11, timeText = "12:00",
                title = "Koncert w porze lunchu"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 8, subSlotIndex = 1,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 18, timeText = "12:00",
                title = "Koncert w porze lunchu"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 2, slotIndex = 9, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 25, timeText = "12:00",
                title = "Koncert w porze lunchu"
            ),

            // Page 4 (10 slots: 0..9 — 2 meetings per field)
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 0,
                blockKind = BlockKind.HEADER_MEETINGS.name,
                title = "Spotkania w listopadzie 2026 r.:",
                subtitle = "Odbywają się przy ul. Kredytowej 4 oraz w kościele Świętej Trójcy na pl. Małachowskiego 1"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 1, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 3, timeText = "19:30",
                title = "grupa Abraham", subtitle = "kościół Świętej Trójcy"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 1, subSlotIndex = 1,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 7, timeText = "17:30",
                title = "Wspólnota wsparcia dla opiekunów osób z niepełnosprawnością i niesamodzielnych",
                subtitle = "Sala nr 1"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 2, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 17, timeText = "19:30",
                title = "grupa Abraham", subtitle = "kościół Świętej Trójcy"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 2, subSlotIndex = 1,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 19, timeText = "15:00",
                title = "Koło Pań i Koło Seniorów", subtitle = "Sala nr 1"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 3, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 21, timeText = "17:30",
                title = "Wspólnota wsparcia dla osób w żałobie", subtitle = "Sala nr 1"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 3, subSlotIndex = 1,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 22, timeText = "12:30",
                title = "Wernisaż prac p. Ingi Dembowskiej", subtitle = "Lutheraneum"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 4, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 24, timeText = "18:00",
                title = "Posiedzenie Rady Parafialnej", subtitle = "Kancelaria parafialna"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 4, subSlotIndex = 1,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 26, timeText = "17:30",
                title = "XI Debata \"Rozmowy pod Kopułą\"", subtitle = "kościół Świętej Trójcy"
            ),
            DocumentBlockEntity(
                planId = planId, pageIndex = 3, slotIndex = 5, subSlotIndex = 0,
                blockKind = BlockKind.EVENT.name, dayOfMonth = 28, timeText = "11:00",
                title = "Uroczystość z okazji 40-lecia Warszawskiego oddziału Polskiego Towarzystwa Ewangelickiego",
                subtitle = "kościół Świętej Trójcy"
            )
        )

        dao.insertBlocks(blocks)
        return planId
    }

    private suspend fun touchPlan(planId: Long) {
        dao.getPlanWithDetailsOnce(planId)?.plan?.let {
            dao.updatePlan(it.copy(updatedAtMillis = System.currentTimeMillis()))
        }
    }

    private fun defaultChurches(): List<ChurchLocationEntity> = listOf(
        ChurchLocationEntity(
            name = "Kościół ewangelicko-augsburski Świętej Trójcy",
            address = "pl. S. Małachowskiego 1",
            defaultTimesCsv = "10:30, 19:00",
            sortOrder = 0
        ),
        ChurchLocationEntity(
            name = "Kaplica Tabita w Konstancinie-Jeziornie",
            address = "ul. Długa 43, Ewangelicki Ośrodek Diakonii",
            defaultTimesCsv = "11:00",
            sortOrder = 1
        ),
        ChurchLocationEntity(
            name = "Kościół Objawienia Pańskiego w Warszawie-Włochach",
            address = "ul. Cietrzewia 22",
            defaultTimesCsv = "10:00",
            sortOrder = 2
        )
    )
}
