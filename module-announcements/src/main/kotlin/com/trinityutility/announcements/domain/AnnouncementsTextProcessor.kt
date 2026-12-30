package com.trinityutility.announcements.domain

import com.trinityutility.announcements.data.AnnouncementItemType
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ImportedMetadata(
    val title: String = "",
    val date: String = "",
    val dateLabel: String = "",
    val verse: String = "",
    val verseRef: String = ""
)

data class CleanedImport(
    val content: String,
    val metadata: ImportedMetadata,
    val removedLines: List<String>,
    val rawCleaned: String
)

data class ParsedImportItem(
    val type: AnnouncementItemType,
    val heading: String = "",
    val body: String = "",
    val subpoints: String = ""
)

data class ImportAnalysis(
    val cleaned: CleanedImport,
    val items: List<ParsedImportItem>
) {
    val announcementCount: Int get() = items.count { it.type == AnnouncementItemType.ANNOUNCEMENT }
    val sectionCount: Int get() = items.count { it.type == AnnouncementItemType.SECTION }
    val subpointCount: Int get() = items
        .filter { it.type == AnnouncementItemType.ANNOUNCEMENT }
        .sumOf { AnnouncementsTextProcessor.splitLines(it.subpoints).count(String::isNotBlank) }
}

data class DateOccurrence(val iso: String, val start: Int, val end: Int)

/**
 * Logika importu i czyszczenia tekstu ogłoszeń – odpowiednik funkcji
 * `cleanImportedText`, `extractMetadata` i `parseAnnouncementItems`
 * z generatora na trojca.waw.pl.
 */
object AnnouncementsTextProcessor {

    private val MONTHS_GENITIVE = listOf(
        "stycznia", "lutego", "marca", "kwietnia", "maja", "czerwca",
        "lipca", "sierpnia", "września", "października", "listopada", "grudnia"
    )

    private val MONTH_NUMBERS = mapOf(
        "styczen" to 0, "stycznia" to 0,
        "luty" to 1, "lutego" to 1,
        "marzec" to 2, "marca" to 2,
        "kwiecien" to 3, "kwietnia" to 3,
        "maj" to 4, "maja" to 4,
        "czerwiec" to 5, "czerwca" to 5,
        "lipiec" to 6, "lipca" to 6,
        "sierpien" to 7, "sierpnia" to 7,
        "wrzesien" to 8, "wrzesnia" to 8,
        "pazdziernik" to 9, "pazdziernika" to 9,
        "listopad" to 10, "listopada" to 10,
        "grudzien" to 11, "grudnia" to 11
    )

    private const val MONTH_PATTERN =
        "(?:stycz(?:eń|nia)|lut(?:y|ego)|mar(?:zec|ca)|kwie(?:cień|tnia)|maj(?:a)?|czerw(?:iec|ca)|lip(?:iec|ca)|sierp(?:ień|nia)|wrzes(?:ień|nia)|październik(?:a)?|listopad(?:a)?|grudzień|grudnia)"

    private val NOISE_FOLDED = setOf(
        "parafia",
        "ewangelickoaugsburska",
        "swietejtrojcywwarszawie",
        "ogloszeniaparafialne",
        "ogloszeniaparafialneciagdalszy"
    )

    private val KNOWN_HEADINGS = setOf(
        "ogloszenia", "wydarzenia", "kalendarz", "intencje", "intencje mszalne",
        "wspomnienie", "informacje", "nabozenstwa", "koncerty", "spotkania"
    )

    private val REF_REGEX = Regex(
        "\\(([1-3]?\\s*[A-ZŁŚŻŹĆŃÓ][A-Za-zĄąĆćĘęŁłŃńÓóŚśŹźŻż]{0,14}\\.?\\s*\\d{0,3}\\s*[,.:]\\s*\\d[0-9A-Za-z.,;:–—\\-]*)\\)"
    )

    private val CONTROL_CHARS = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]")
    private val HYPHEN_BREAK = Regex("(\\p{L})-\\s*\\n\\s*(\\p{L})")
    private val PAGE_MARKER = Regex("Strona\\s*\\d+\\s*z\\s*\\d+", RegexOption.IGNORE_CASE)
    private val ARROW_MARKER = Regex("[ \\t]*(➢|►|▶|❯|→)[ \\t]*")
    private val BULLET_MARKER = Regex("[ \\t]+([•●▪◦])[ \\t]+")
    private val ONLY_NUMBER = Regex("^\\d+[.)]?$")

    fun foldText(value: String): String {
        val lower = value.lowercase(Locale.forLanguageTag("pl-PL"))
        val decomposed = Normalizer.normalize(lower, Normalizer.Form.NFD)
        val builder = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            if (ch.code in 0x0300..0x036F) continue
            builder.append(if (ch == 'ł') 'l' else ch)
        }
        return builder.toString()
    }

    fun normalizeLineSpacing(value: String): String = value
        .replace(Regex("\\s+"), " ")
        .replace(Regex("\\s+([,.;:!?])"), "$1")
        .replace(Regex("([„(])\\s+"), "$1")
        .replace(Regex("\\s+([”）)])"), "$1")
        .trim()

    fun splitLines(value: String): List<String> =
        value.split(Regex("\\r?\\n")).map { it.trim() }

    fun formatLongDate(isoDate: String): String {
        val date = runCatching { LocalDate.parse(isoDate) }.getOrNull() ?: return ""
        return "${date.dayOfMonth} ${MONTHS_GENITIVE[date.monthValue - 1]} ${date.year}"
    }

    fun extractAllDates(text: String, defaultYear: Int): List<DateOccurrence> {
        val value = text
        val found = mutableListOf<DateOccurrence>()

        val isoPattern = Regex("\\b(20\\d{2})-(0?[1-9]|1[0-2])-([0-2]?\\d|3[01])\\b")
        isoPattern.findAll(value).forEach { m ->
            val iso = toIsoDate(m.groupValues[1].toInt(), m.groupValues[2].toInt() - 1, m.groupValues[3].toInt())
            if (iso != null) found.add(DateOccurrence(iso, m.range.first, m.range.last + 1))
        }

        val numericPattern = Regex("\\b([0-2]?\\d|3[01])[./-](0?[1-9]|1[0-2])[./-](\\d{2}|20\\d{2})\\b")
        numericPattern.findAll(value).forEach { m ->
            var year = m.groupValues[3].toInt()
            if (year < 100) year += 2000
            val iso = toIsoDate(year, m.groupValues[2].toInt() - 1, m.groupValues[1].toInt())
            if (iso != null) found.add(DateOccurrence(iso, m.range.first, m.range.last + 1))
        }

        val wordPattern = Regex(
            "\\b([0-2]?\\d|3[01])\\s+($MONTH_PATTERN)(?:\\s+(20\\d{2}))?\\b",
            RegexOption.IGNORE_CASE
        )
        wordPattern.findAll(value).forEach { m ->
            val month = MONTH_NUMBERS[foldText(m.groupValues[2])] ?: return@forEach
            val year = m.groupValues[3].takeIf { it.isNotBlank() }?.toInt() ?: defaultYear
            val iso = toIsoDate(year, month, m.groupValues[1].toInt())
            if (iso != null) found.add(DateOccurrence(iso, m.range.first, m.range.last + 1))
        }

        found.sortBy { it.start }
        val result = mutableListOf<DateOccurrence>()
        for (occurrence in found) {
            if (result.isEmpty() || occurrence.start >= result.last().end) result.add(occurrence)
        }
        return result
    }

    private fun toIsoDate(year: Int, monthIndex: Int, day: Int): String? = runCatching {
        LocalDate.of(year, monthIndex + 1, day).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }.getOrNull()

    fun cleanImportedText(raw: String, defaultYear: Int): CleanedImport {
        var text = raw
            .replace("\u00AD", "")
            .replace("\u00A0", " ")
            .replace(CONTROL_CHARS, "")
            .replace("\r", "")
        text = HYPHEN_BREAK.replace(text) { m -> "${m.groupValues[1]}${m.groupValues[2]}" }
        text = PAGE_MARKER.replace(text, "")
        text = ARROW_MARKER.replace(text) { m -> "\n${m.groupValues[1]} " }
        text = BULLET_MARKER.replace(text) { m -> "\n${m.groupValues[1]} " }

        val kept = mutableListOf<String>()
        val removed = mutableListOf<String>()
        text.split('\n').forEach { rawLine ->
            var line = normalizeLineSpacing(rawLine)
            if (line.isEmpty()) {
                if (kept.isNotEmpty() && kept.last() != "") kept.add("")
                return@forEach
            }
            if (isNoiseLine(line)) {
                removed.add(line)
                return@forEach
            }
            if (ONLY_NUMBER.matches(line)) {
                removed.add(line)
                return@forEach
            }
            line = PAGE_MARKER.replace(line, " ").trim()
            if (line.isNotEmpty()) kept.add(line)
        }
        while (kept.firstOrNull() == "") kept.removeAt(0)
        while (kept.lastOrNull() == "") kept.removeAt(kept.lastIndex)

        val extracted = extractMetadata(kept, defaultYear)
        val contentLines = mutableListOf<String>()
        extracted.cleanedLines.forEachIndexed { index, line ->
            if (line.isEmpty() && index > 0 && extracted.cleanedLines[index - 1].isEmpty()) return@forEachIndexed
            contentLines.add(line)
        }
        while (contentLines.firstOrNull() == "") contentLines.removeAt(0)
        while (contentLines.lastOrNull() == "") contentLines.removeAt(contentLines.lastIndex)
        val content = contentLines.joinToString("\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

        return CleanedImport(
            content = content,
            metadata = extracted.metadata,
            removedLines = removed,
            rawCleaned = kept.joinToString("\n")
        )
    }

    fun isNoiseLine(line: String): Boolean {
        val folded = foldText(line).filter { it in 'a'..'z' || it in '0'..'9' }
        if (folded.isEmpty()) return true
        if (Regex("^www\\.trojca\\.waw\\.pl", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        if (line.contains("warszawa-trojca@luteranie.pl", ignoreCase = true)) return true
        if (Regex("^00-062 Warszawa", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        if (Regex(
                "^Parafia Ewangelicko-Augsburska Świętej Trójcy w Warszawie(?:\\s*[•·-].*)?$",
                RegexOption.IGNORE_CASE
            ).matches(line)
        ) return true
        if (Regex("^Facebook:", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        if (Regex("^Podkasty luterańskie", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        if (Regex("^transmisja nabożeństwa głównego", RegexOption.IGNORE_CASE).containsMatchIn(line)) return true
        return folded in NOISE_FOLDED
    }

    private data class MetadataWork(
        var title: String = "",
        var date: String = "",
        var dateLabel: String = "",
        var verse: String = "",
        var verseRef: String = "",
        val cleanedLines: MutableList<String>
    ) {
        fun toImported(): ImportedMetadata =
            ImportedMetadata(title, date, dateLabel, verse, verseRef)
    }

    private data class ExtractedMetadata(
        val metadata: ImportedMetadata,
        val cleanedLines: List<String>
    )

    private fun extractMetadata(lines: List<String>, defaultYear: Int): ExtractedMetadata {
        val cleaned = lines.toMutableList()
        val meta = MetadataWork(cleanedLines = cleaned)
        val topLimit = minOf(cleaned.size, 18)

        for (i in 0 until topLimit) {
            val line = cleaned[i]
            if (line.isEmpty()) continue
            if (meta.title.isEmpty() && isLiturgicalTitle(line)) {
                meta.title = line.trim()
                cleaned[i] = ""
                continue
            }
            if (meta.date.isEmpty()) {
                val dates = extractAllDates(line, defaultYear)
                if (dates.isNotEmpty() && line.length < 180) {
                    val d = dates.first()
                    meta.date = d.iso
                    meta.dateLabel = formatLongDate(d.iso)
                    cleaned[i] = normalizeLineSpacing(
                        line.substring(0, d.start) + " " + line.substring(d.end.coerceAtMost(line.length))
                    )
                }
            }
        }

        for (i in 0 until topLimit) {
            val line = cleaned[i]
            val match = REF_REGEX.find(line) ?: continue
            var before = line.substring(0, match.range.first).trim()
            val after = line.substring(match.range.last + 1).trim()
            before = removeMetadataPrefix(before, defaultYear, meta.title)
            val verseParts = mutableListOf<String>()
            if (before.length >= 8) verseParts.add(0, before)
            var j = i - 1
            while (j >= maxOf(0, i - 2) && verseParts.joinToString(" ").length < 45) {
                val prev = cleaned[j].trim()
                if (prev.isEmpty() || isHeadingLine(prev) || isLiturgicalTitle(prev)) break
                val candidate = removeMetadataPrefix(
                    prev.replace(Regex("^\\d+[.)]\\s*"), ""),
                    defaultYear,
                    meta.title
                )
                if (candidate.isNotEmpty() && candidate.length < 220 &&
                    !Regex("^(?:parafia|ogłoszenia)", RegexOption.IGNORE_CASE).containsMatchIn(candidate)
                ) {
                    verseParts.add(0, candidate)
                    cleaned[j] = ""
                } else {
                    break
                }
                j--
            }
            val verse = normalizeLineSpacing(verseParts.joinToString(" "))
            if (verse.length in 8..500) {
                meta.verse = verse
                meta.verseRef = match.groupValues[1].trim()
                cleaned[i] = after
            }
            break
        }

        cleaned.forEachIndexed { index, raw ->
            val v = raw.trim()
            if (v.isEmpty()) return@forEachIndexed
            if (Regex("^[•·-]$").matches(v)) {
                cleaned[index] = ""
                return@forEachIndexed
            }
            if (meta.title.isNotEmpty() && foldText(v) == foldText(meta.title)) {
                cleaned[index] = ""
                return@forEachIndexed
            }
            if (meta.title.isNotEmpty() && index < 12 &&
                Regex("^\\d+[.)]\\s*niedziela po trójcy świętej$", RegexOption.IGNORE_CASE).matches(v)
            ) {
                cleaned[index] = ""
                return@forEachIndexed
            }
            if (meta.date.isNotEmpty()) {
                val dates = extractAllDates(v, defaultYear)
                if (dates.any { it.iso == meta.date } && v.length < 60) cleaned[index] = ""
            }
        }
        return ExtractedMetadata(meta.toImported(), cleaned.toList())
    }

    private fun removeMetadataPrefix(text: String, defaultYear: Int, title: String): String {
        var s = normalizeLineSpacing(text)
        if (s.isEmpty()) return ""
        if (title.isNotEmpty() && foldText(s).startsWith(foldText(title))) {
            s = s.substring(title.length.coerceAtMost(s.length)).trim()
        }
        val dates = extractAllDates(s, defaultYear)
        if (dates.isNotEmpty() && dates[0].start < 35) {
            val d = dates[0]
            s = normalizeLineSpacing(
                s.substring(0, d.start) + " " + s.substring(d.end.coerceAtMost(s.length))
            )
        }
        s = Regex(
            "^(?:ogłoszenia parafialne|parafia ewangelicko-augsburska świętej trójcy w warszawie)\\s*[•·-]?\\s*",
            RegexOption.IGNORE_CASE
        ).replaceFirst(s, "")
        return s.trim()
    }

    fun isLiturgicalTitle(line: String): Boolean {
        val folded = foldText(line).trim()
        return line.length < 110 && Regex(
            "^(?:\\d+\\.\\s*)?(?:niedziel|swieto|adwent|boze narodzenie|epifani|czas pasyjn|wielkanoc|zeslanie|pamiatka reformacji)"
        ).containsMatchIn(folded)
    }

    fun parseAnnouncementItems(text: String): List<ParsedImportItem> {
        val lines = text.split('\n')
        val items = mutableListOf<ParsedImportItem>()
        var currentBody: StringBuilder? = null
        var currentSubpoints = mutableListOf<String>()
        var blank = false
        var section = ""
        var lastWasSubpoint = false

        fun flush() {
            val body = currentBody
            if (body != null && body.toString().trim().isNotEmpty()) {
                items.add(
                    ParsedImportItem(
                        type = AnnouncementItemType.ANNOUNCEMENT,
                        body = body.toString().trim(),
                        subpoints = currentSubpoints.joinToString("\n")
                    )
                )
            }
            currentBody = null
            currentSubpoints = mutableListOf()
            lastWasSubpoint = false
        }

        fun nextNonEmpty(index: Int): String {
            for (j in index + 1 until lines.size) {
                val v = lines[j].trim()
                if (v.isNotEmpty()) return v
            }
            return ""
        }

        for (index in lines.indices) {
            val line = lines[index].trim()
            if (line.isEmpty()) {
                blank = true
                continue
            }
            val headingCandidate = isHeadingLine(line)
            val currentText = currentBody?.toString()?.trim().orEmpty()
            val continuationHeading = currentBody != null && (
                Regex("(?:\\bna|:)\\s*$", RegexOption.IGNORE_CASE).containsMatchIn(currentText) ||
                    Regex("^[a-ząćęłńóśźż]").containsMatchIn(line)
                )
            if (headingCandidate && !continuationHeading) {
                flush()
                section = line.removeSuffix(":").trim()
                items.add(ParsedImportItem(type = AnnouncementItemType.SECTION, heading = section))
                blank = false
                continue
            }
            val type = markerType(line)
            val clean = stripMarker(line)
            if (type == "subpoint") {
                if (currentBody == null) {
                    currentBody = StringBuilder(if (section.isNotEmpty()) "Informacje - $section:" else "")
                    currentSubpoints = mutableListOf()
                }
                currentSubpoints.add(clean)
                lastWasSubpoint = true
                blank = false
                continue
            }
            if (type == "numeric" && currentBody != null &&
                Regex("(?:§|(?:ul|al|pl)\\.?(?:\\s+[\\p{L}.-]+){0,4})\\s*$").containsMatchIn(currentBody.toString())
            ) {
                currentBody = StringBuilder(smartJoin(currentBody.toString(), line))
                lastWasSubpoint = false
                blank = false
                continue
            }
            if (type == "item" || type == "numeric") {
                flush()
                currentBody = StringBuilder(clean)
                currentSubpoints = mutableListOf()
                blank = false
                continue
            }
            if (lastWasSubpoint && !blank && currentSubpoints.isNotEmpty()) {
                val lastIndex = currentSubpoints.lastIndex
                currentSubpoints[lastIndex] = smartJoin(currentSubpoints[lastIndex], clean)
                blank = false
                continue
            }
            if (currentBody == null) {
                currentBody = StringBuilder(clean)
                currentSubpoints = mutableListOf()
                blank = false
                continue
            }
            val next = nextNonEmpty(index)
            if (blank && Regex("[.!?;:]$").containsMatchIn(currentBody.toString().trim())) {
                flush()
                currentBody = StringBuilder(clean)
                currentSubpoints = mutableListOf()
            } else {
                currentBody = StringBuilder(smartJoin(currentBody.toString(), clean))
            }
            lastWasSubpoint = false
            blank = false
            // Zmienna `next` celowo odczytana, aby zachować zgodność z logiką generatora.
            if (next.isEmpty() && index == lines.lastIndex) {
                // brak dalszych linii
            }
        }
        flush()
        if (items.isNotEmpty() && items.first().type != AnnouncementItemType.SECTION) {
            items.add(0, ParsedImportItem(type = AnnouncementItemType.SECTION, heading = "Ogłoszenia"))
        }
        return items
    }

    private fun markerType(line: String): String {
        if (isLiturgicalTitle(line)) return ""
        if (Regex("^\\s*(?:➢|►|▶|❯|→|[•●▪◦])\\s*").containsMatchIn(line)) return "subpoint"
        if (Regex("^\\s*[-–—]\\s+").containsMatchIn(line)) return "item"
        if (Regex("^\\s*\\d+[.)]\\s+").containsMatchIn(line)) return "numeric"
        return ""
    }

    private fun stripMarker(line: String): String =
        Regex("^\\s*(?:➢|►|▶|❯|→|[•●▪◦]|[-–—]\\s+|\\d+[.)]\\s+)\\s*").replaceFirst(line, "").trim()

    fun isHeadingLine(line: String): Boolean {
        val v = line.trim()
        if (v.isEmpty() || v.length > 95) return false
        if (extractAllDates(v, LocalDate.now().year).isNotEmpty()) return false
        val folded = foldText(v.removeSuffix(":"))
        if (folded in KNOWN_HEADINGS) return true
        val letters = v.filter { it.isLetter() }
        return letters.length >= 4 && v == v.uppercase(Locale.forLanguageTag("pl-PL"))
    }

    private fun smartJoin(a: String, b: String): String {
        if (a.isEmpty()) return b
        if (a.endsWith("-") && b.firstOrNull()?.isLowerCase() == true) return a.dropLast(1) + b
        return "$a $b"
    }

    fun analyzeImportedText(raw: String, defaultYear: Int = LocalDate.now().year): ImportAnalysis {
        val cleaned = cleanImportedText(raw, defaultYear)
        return ImportAnalysis(cleaned = cleaned, items = parseAnnouncementItems(cleaned.content))
    }
}
