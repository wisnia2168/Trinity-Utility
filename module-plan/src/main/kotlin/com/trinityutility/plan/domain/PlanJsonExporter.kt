package com.trinityutility.plan.domain

import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.PlanWithDetails
import java.util.Locale
import java.util.UUID

object PlanJsonExporter {

    fun suggestedFileName(year: Int, month: Int): String {
        val monthSlug = PolishCalendar.monthName(month)
            .lowercase()
            .replace("ą", "a").replace("ć", "c").replace("ę", "e")
            .replace("ł", "l").replace("ń", "n").replace("ó", "o")
            .replace("ś", "s").replace("ź", "z").replace("ż", "z")
        return "Plan_${monthSlug}_${year}.json"
    }

    fun exportToJson(
        planWithDetails: PlanWithDetails,
        parishSettings: ParishSettingsEntity
    ): String {
        val plan = planWithDetails.plan
        val maxDays = PolishCalendar.daysInMonth(plan.year, plan.month)
        val ordered = planWithDetails.orderedBlocks()

        val fullParishName = listOf(
            parishSettings.parishNameLine1,
            parishSettings.parishNameLine2,
            parishSettings.parishNameLine3
        ).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ")

        val (officeAddress, phone) = parseAddressAndPhone(parishSettings.addressPhone)
        val (website, email) = parseWebsiteAndEmail(parishSettings.websiteEmail)
        val (facebook, youtube, instagram) = parseSocialLinks(parishSettings.socialLinks)

        val events = mutableListOf<EventEntry>()
        var currentChurchPlace = ""
        var currentChurchAddress = ""
        var currentEventCategory: String? = null

        for (block in ordered) {
            when (block.kind()) {
                BlockKind.HEADER_CHURCH -> {
                    currentChurchPlace = block.title.trim()
                    currentChurchAddress = block.subtitle.trim()
                }
                BlockKind.HEADER_CONCERTS -> {
                    currentEventCategory = "concert"
                }
                BlockKind.HEADER_MEETINGS -> {
                    currentEventCategory = "meeting"
                }
                BlockKind.SERVICE -> {
                    val day = block.dayOfMonth.coerceIn(1, maxDays)
                    val isoDate = String.format(Locale.US, "%04d-%02d-%02d", plan.year, plan.month, day)
                    val slots = block.slots()
                    val timesJoined = slots
                        .map { it.time.trim() }
                        .filter { it.isNotEmpty() }
                        .joinToString("\n")
                    val detailsJoined = slots.flatMap { slot ->
                        (slot.pastorsLines() + listOf(slot.note.trim())).filter { it.isNotEmpty() }
                    }.joinToString("\n")

                    val uuid = UUID.nameUUIDFromBytes(
                        "plan-${plan.id}-block-${block.id}-${block.pageIndex}-${block.slotIndex}-${block.subSlotIndex}"
                            .toByteArray(Charsets.UTF_8)
                    ).toString()

                    events.add(
                        EventEntry(
                            id = uuid,
                            date = isoDate,
                            category = "service",
                            title = block.title.trim().ifBlank { "Nabożeństwo" },
                            time = timesJoined,
                            place = currentChurchPlace.ifBlank { "Kościół ewangelicko-augsburski Świętej Trójcy" },
                            address = currentChurchAddress,
                            details = detailsJoined,
                            note = block.subtitle.trim()
                        )
                    )
                }
                BlockKind.EVENT -> {
                    val day = block.dayOfMonth.coerceIn(1, maxDays)
                    val isoDate = String.format(Locale.US, "%04d-%02d-%02d", plan.year, plan.month, day)
                    val resolvedCategory = currentEventCategory ?: if (
                        block.title.contains("koncert", ignoreCase = true)
                    ) {
                        "concert"
                    } else {
                        "meeting"
                    }
                    val fullTitle = if (block.subtitle.isNotBlank()) {
                        val base = block.title.trim()
                        val venue = block.subtitle.trim()
                        if (base.contains(venue, ignoreCase = true)) base else "$base ($venue)"
                    } else {
                        block.title.trim()
                    }
                    val uuid = UUID.nameUUIDFromBytes(
                        "plan-${plan.id}-block-${block.id}-${block.pageIndex}-${block.slotIndex}-${block.subSlotIndex}"
                            .toByteArray(Charsets.UTF_8)
                    ).toString()

                    events.add(
                        EventEntry(
                            id = uuid,
                            date = isoDate,
                            category = resolvedCategory,
                            title = fullTitle,
                            time = block.timeText.trim(),
                            place = "",
                            address = "",
                            details = "",
                            note = ""
                        )
                    )
                }
            }
        }

        val sb = StringBuilder()
        sb.appendLine("{")
        sb.appendLine("  \"activeTab\": \"calendar\",")
        sb.appendLine("  \"lastDocumentTab\": \"calendar\",")
        sb.appendLine("  \"zoom\": 0.58,")
        sb.appendLine("  \"settings\": {")
        sb.appendLine("    \"parishName\": ${q(fullParishName)},")
        sb.appendLine("    \"officeAddress\": ${q(officeAddress)},")
        sb.appendLine("    \"churchAddress\": ${q("Kościół Świętej Trójcy, pl. S. Małachowskiego 1")},")
        sb.appendLine("    \"phone\": ${q(phone)},")
        sb.appendLine("    \"email\": ${q(email)},")
        sb.appendLine("    \"website\": ${q(website)},")
        sb.appendLine("    \"facebook\": ${q(facebook)},")
        sb.appendLine("    \"youtube\": ${q(youtube)},")
        sb.appendLine("    \"instagram\": ${q(instagram)},")
        sb.appendLine("    \"footerNote\": ${q(parishSettings.youtubeNote.trim())}")
        sb.appendLine("  },")
        sb.appendLine("  \"calendar\": {")
        // generator2 uses JavaScript 0-based month index (0 = Styczeń .. 11 = Grudzień)
        sb.appendLine("    \"month\": ${(plan.month - 1).coerceIn(0, 11)},")
        sb.appendLine("    \"year\": ${plan.year},")
        sb.appendLine("    \"title\": ${q(PolishCalendar.monthYearTitle(plan.year, plan.month))},")
        sb.appendLine("    \"autoPagination\": true,")
        sb.appendLine("    \"verse\": ${q(plan.quoteText.trim())},")
        sb.appendLine("    \"verseRef\": ${q(plan.quoteReference.trim())},")
        if (events.isEmpty()) {
            sb.appendLine("    \"events\": []")
        } else {
            sb.appendLine("    \"events\": [")
            events.forEachIndexed { idx, ev ->
                val comma = if (idx < events.lastIndex) "," else ""
                sb.appendLine("      {")
                sb.appendLine("        \"id\": ${q(ev.id)},")
                sb.appendLine("        \"date\": ${q(ev.date)},")
                sb.appendLine("        \"category\": ${q(ev.category)},")
                sb.appendLine("        \"title\": ${q(ev.title)},")
                sb.appendLine("        \"time\": ${q(ev.time)},")
                sb.appendLine("        \"place\": ${q(ev.place)},")
                sb.appendLine("        \"address\": ${q(ev.address)},")
                sb.appendLine("        \"details\": ${q(ev.details)},")
                sb.appendLine("        \"note\": ${q(ev.note)}")
                sb.appendLine("      }$comma")
            }
            sb.appendLine("    ]")
        }
        sb.appendLine("  },")
        sb.appendLine("  \"announcements\": {")
        sb.appendLine("    \"title\": \"\",")
        sb.appendLine("    \"date\": \"\",")
        sb.appendLine("    \"dateLabel\": \"\",")
        sb.appendLine("    \"verse\": \"\",")
        sb.appendLine("    \"verseRef\": \"\",")
        sb.appendLine("    \"documentName\": \"Ogłoszenia parafialne\",")
        sb.appendLine("    \"items\": []")
        sb.appendLine("  }")
        sb.append("}")
        return sb.toString()
    }

    private data class EventEntry(
        val id: String,
        val date: String,
        val category: String,
        val title: String,
        val time: String,
        val place: String,
        val address: String,
        val details: String,
        val note: String
    )

    private fun parseAddressAndPhone(raw: String): Pair<String, String> {
        val telRegex = Regex("(?i)(?:;|,)?\\s*tel\\.?\\s*:?\\s*(.+)$")
        val match = telRegex.find(raw)
        return if (match != null) {
            val addr = raw.substring(0, match.range.first).trim().trimEnd(';', ',')
            val phone = match.groupValues[1].trim()
            addr to phone
        } else {
            raw.trim() to ""
        }
    }

    private fun parseWebsiteAndEmail(raw: String): Pair<String, String> {
        val emailRegex = Regex("(?i)\\s*e-?mail\\s*:?\\s*(\\S+)")
        val match = emailRegex.find(raw)
        return if (match != null) {
            val web = raw.substring(0, match.range.first).trim().trimEnd(';', ',')
            val email = match.groupValues[1].trim()
            web to email
        } else {
            raw.trim() to ""
        }
    }

    private fun parseSocialLinks(raw: String): Triple<String, String, String> {
        var fb = ""
        var yt = ""
        var ig = ""
        raw.split("|").map { it.trim() }.forEach { part ->
            when {
                part.startsWith("Facebook:", ignoreCase = true) ->
                    fb = part.substringAfter(":").trim()
                part.startsWith("YouTube:", ignoreCase = true) ->
                    yt = part.substringAfter(":").trim()
                part.startsWith("Instagram:", ignoreCase = true) ->
                    ig = part.substringAfter(":").trim()
            }
        }
        return Triple(fb, yt, ig)
    }

    private fun q(value: String): String {
        val sb = StringBuilder(value.length + 2)
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(ch)
            }
        }
        sb.append('"')
        return sb.toString()
    }
}
