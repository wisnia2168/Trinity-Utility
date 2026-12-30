package com.trinityutility.plan.network

import com.trinityutility.plan.domain.PolishCalendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.Locale
import java.util.concurrent.TimeUnit

data class MonthlyBibleQuote(
    val quoteText: String,
    val reference: String,
    val sourceUrl: String
)

sealed interface QuoteFetchResult {
    data class Success(val quote: MonthlyBibleQuote) : QuoteFetchResult
    data class NeedsInteractiveSelection(val reason: String, val targetUrl: String) : QuoteFetchResult
    data class Error(val message: String) : QuoteFetchResult
}

object BibleQuoteFetcher {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private const val USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Safari/537.36"

    /**
     * Niezależny od widoku dostęp do API strony biblianacodzien.pl.
     *
     * Strona udostępnia publiczne endpointy `/bncd/api/dzien/RRRR-MM-DD/` chronione
     * nagłówkiem `validator`, który jest wyliczany w JS ze składowych aktualnego czasu.
     * Odpowiedź zawiera m.in. `miesiac.haslo.text` i `miesiac.haslo.zrodlo`, czyli
     * dokładnie hasło miesiąca widoczne na stronie głównej.
     */
    private fun fetchFromApi(year: Int, month: Int): QuoteFetchResult? {
        val dateStr = String.format(Locale.US, "%04d-%02d-15", year, month)
        val validators = listOf(
            computeValidator(ZonedDateTime.now(ZoneOffset.UTC)),
            computeValidator(ZonedDateTime.now())
        ).distinct()

        for (validator in validators) {
            try {
                val request = Request.Builder()
                    .url("https://biblianacodzien.pl/bncd/api/dzien/$dateStr/")
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header("validator", validator)
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank() || body.trimStart().startsWith("[]")) return@use
                    val array = JSONArray(body)
                    if (array.length() == 0) return@use
                    val day = array.getJSONObject(0)
                    val monthObj = day.optJSONObject("miesiac") ?: return@use
                    val yearObj = day.optJSONObject("rok")
                    if (monthObj.optInt("numer", -1) != month) return@use
                    if (yearObj != null && yearObj.optInt("numer", -1) != year) return@use
                    val haslo = monthObj.optJSONObject("haslo") ?: return@use
                    val text = haslo.optString("text").trim()
                    val reference = haslo.optString("zrodlo").trim()
                    if (text.isNotEmpty()) {
                        return QuoteFetchResult.Success(
                            MonthlyBibleQuote(
                                quoteText = text.replace(Regex("\\s+"), " "),
                                reference = reference,
                                sourceUrl = "https://biblianacodzien.pl/"
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Spróbuj kolejny wariant / przejdź do odczytu HTML.
            }
        }
        return null
    }

    /** Odpowiednik funkcji `jr()` ze strony biblianacodzien.pl. */
    private fun computeValidator(now: ZonedDateTime): String {
        val n = intArrayOf(5, 13, 9, 22, 1517)
        val r = now.minute + n[0]
        val ln65 = Math.log(65.0)
        val lnR = Math.log(r.toDouble())
        fun fixed(value: Double): String = String.format(Locale.US, "%.5f", value)
        val part1 = fixed(Math.log(r.toDouble()) / ln65).substringAfter(".")
        val parts = listOf(
            now.hour + n[1],
            now.dayOfMonth + n[2],
            now.monthValue + n[3],
            now.year + n[4]
        ).joinToString("") { fixed(Math.log(it.toDouble()) / lnR).replace(".", "") }
        return part1 + parts
    }

    suspend fun fetchForMonth(year: Int, month: Int): QuoteFetchResult = withContext(Dispatchers.IO) {
        val apiResult = fetchFromApi(year, month)
        if (apiResult is QuoteFetchResult.Success) return@withContext apiResult

        val dateStr = String.format(Locale.US, "%04d-%02d-15", year, month)
        val dotDateStr = String.format(Locale.US, "15.%02d.%04d", month, year)
        val candidateUrls = listOf(
            "https://biblianacodzien.pl/?date=$dateStr",
            "https://biblianacodzien.pl/?data=$dateStr",
            "https://biblianacodzien.pl/?d=$dateStr",
            "https://biblianacodzien.pl/$dateStr",
            "https://biblianacodzien.pl/?date=$dotDateStr",
            "https://biblianacodzien.pl/"
        )

        val expectedMonthName = PolishCalendar.monthName(month).lowercase(Locale("pl", "PL"))
        val expectedMonthGen = PolishCalendar.monthGenitiveName(month).lowercase(Locale("pl", "PL"))
        val expectedYear = year.toString()

        var sawSite = false
        for (url in candidateUrls) {
            try {
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept-Language", "pl-PL,pl;q=0.9")
                    .build()
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use
                    val html = response.body?.string().orEmpty()
                    if (html.isBlank()) return@use
                    sawSite = true

                    val parsed = parseHtmlForMonthlyQuote(html)
                    if (parsed != null) {
                        val plainLower = stripHtml(html).lowercase(Locale("pl", "PL"))
                        val matchesRequestedMonth =
                            (plainLower.contains(expectedMonthName) || plainLower.contains(expectedMonthGen)) &&
                                plainLower.contains(expectedYear)
                        if (matchesRequestedMonth || url != "https://biblianacodzien.pl/") {
                            // Only trust root URL if the displayed month actually matches the requested month/year
                            if (matchesRequestedMonth) {
                                return@withContext QuoteFetchResult.Success(
                                    MonthlyBibleQuote(
                                        quoteText = parsed.first,
                                        reference = parsed.second,
                                        sourceUrl = url
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Try next candidate URL
            }
        }

        if (sawSite) {
            QuoteFetchResult.NeedsInteractiveSelection(
                reason = "Strona biblianacodzien.pl wymaga wyboru dnia z miesiąca ${PolishCalendar.monthYearTitle(year, month)} w kalendarzu.",
                targetUrl = "https://biblianacodzien.pl/"
            )
        } else {
            QuoteFetchResult.Error("Nie udało się połączyć ze stroną biblianacodzien.pl. Sprawdź połączenie z internetem.")
        }
    }

    /**
     * Extracts (quoteText, reference) from HTML or plain text returned by biblianacodzien.pl.
     */
    fun parseHtmlForMonthlyQuote(rawHtmlOrText: String): Pair<String, String>? {
        val plain = stripHtml(rawHtmlOrText)
        return parsePlainTextForMonthlyQuote(plain)
    }

    private val POLISH_MONTH_LINE_REGEX = Regex(
        "^(?i)(?:stycze[ńn]|stycznia|luty|lutego|marzec|marca|kwiecie[ńn]|kwietnia|maj|maja|czerwiec|czerwca|lipiec|lipca|sierpie[ńn]|sierpnia|wrzesie[ńn]|wrze[śs]nia|pa[źz]dziernik|pa[źz]dziernika|listopad|listopada|grudzie[ńn]|grudnia)(?:\\s+\\d{4}(?:\\s*r\\.)?)?\\s*[:\\-–—]?\\s*$"
    )

    private val LEADING_POLISH_MONTH_PREFIX_REGEX = Regex(
        "^(?i)(?:stycze[ńn]|stycznia|luty|lutego|marzec|marca|kwiecie[ńn]|kwietnia|maj|maja|czerwiec|czerwca|lipiec|lipca|sierpie[ńn]|sierpnia|wrzesie[ńn]|wrze[śs]nia|pa[źz]dziernik|pa[źz]dziernika|listopad|listopada|grudzie[ńn]|grudnia)(?:\\s+\\d{4}(?:\\s*r\\.)?)?(?:\\s*[:\\-–—]\\s*|\\s+)(?=[A-ZĄĆĘŁŃÓŚŹŻ„\"«])"
    )

    fun parsePlainTextForMonthlyQuote(plainText: String): Pair<String, String>? {
        val lines = plainText
            .lines()
            .map { it.replace(Regex("\\s+"), " ").trim() }
            .filter { it.isNotEmpty() }

        val markerRegex = Regex("(?i)(biblijne\\s+has[łl]o\\s+miesi[ąa]ca|has[łl]o\\s+miesi[ąa]ca)")
        val markerIdx = lines.indexOfFirst { markerRegex.containsMatchIn(it) }
        if (markerIdx == -1) return null

        val candidateLines = lines.drop(markerIdx + 1).take(6)
        if (candidateLines.isEmpty()) return null

        // If heading and quote are on the same line after colon
        val sameLineAfterColon = lines[markerIdx].substringAfter(":", "").trim()
        val rawWorkingLines = if (sameLineAfterColon.length > 15 && !POLISH_MONTH_LINE_REGEX.matches(sameLineAfterColon)) {
            listOf(sameLineAfterColon) + candidateLines
        } else {
            candidateLines
        }

        // Drop standalone month header lines (e.g. "grudzień", "grudzień 2026") and strip leading month prefixes
        val workingLines = rawWorkingLines
            .dropWhile { POLISH_MONTH_LINE_REGEX.matches(it) }
            .mapIndexed { idx, line ->
                if (idx == 0) stripLeadingMonthPrefix(line) else line
            }
            .filter { it.isNotBlank() }

        val refRegex = Regex("^(?:[1-3]\\s*)?[A-ZĄĆĘŁŃÓŚŹŻ][a-ząćęłńóśźż]{0,12}\\s+\\d+(?:[,.:]\\d+(?:[-–]\\d+)?)?(?:\\s*[A-Z]{1,4})?$")
        val trailingRefRegex = Regex("^(.*?)\\s*[—–-]?\\s*\\(?((?:[1-3]\\s*)?[A-ZĄĆĘŁŃÓŚŹŻ][a-ząćęłńóśźż]{0,12}\\s+\\d+(?:[,.:]\\d+(?:[-–]\\d+)?)?(?:\\s*[A-Z]{1,4})?)\\)?$")

        val firstLine = workingLines.firstOrNull().orEmpty()
        if (firstLine.isBlank()) return null

        // Case 1: quote on line 1, reference on line 2
        val secondLine = workingLines.getOrNull(1).orEmpty()
        if (secondLine.isNotEmpty() && refRegex.matches(secondLine)) {
            return cleanQuote(firstLine) to secondLine.trim()
        }

        // Case 2: quote + reference at end of line 1
        val trailingMatch = trailingRefRegex.find(firstLine)
        if (trailingMatch != null) {
            val quotePart = cleanQuote(trailingMatch.groupValues[1])
            val refPart = trailingMatch.groupValues[2].trim()
            if (quotePart.length >= 12 && refPart.isNotEmpty()) {
                return quotePart to refPart
            }
        }

        // Case 3: Multi-line quote before reference
        val quoteBuilder = mutableListOf<String>()
        var foundRef = ""
        for (line in workingLines) {
            if (refRegex.matches(line)) {
                foundRef = line.trim()
                break
            }
            if (line.contains("hasło", ignoreCase = true) || line.contains("tekst dnia", ignoreCase = true)) {
                break
            }
            quoteBuilder.add(line)
        }
        val combined = cleanQuote(quoteBuilder.joinToString(" "))
        return if (combined.length >= 10) combined to foundRef else null
    }

    private fun stripLeadingMonthPrefix(text: String): String {
        var current = text.trim()
        while (LEADING_POLISH_MONTH_PREFIX_REGEX.containsMatchIn(current)) {
            current = current.replaceFirst(LEADING_POLISH_MONTH_PREFIX_REGEX, "").trim()
        }
        return current
    }

    private fun cleanQuote(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("„").removePrefix("\"").removePrefix("«")
            .removeSuffix("”").removeSuffix("\"").removeSuffix("»")
            .trim()
        return stripLeadingMonthPrefix(trimmed)
            .removePrefix("„").removePrefix("\"").removePrefix("«")
            .removeSuffix("”").removeSuffix("\"").removeSuffix("»")
            .trim()
    }

    private fun stripHtml(html: String): String {
        return html
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "\n")
            .replace(Regex("(?is)<style[^>]*>.*?</style>"), "\n")
            .replace(Regex("(?i)<(br|p|div|li|h[1-6]|tr|section|article)[^>]*>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&bdquo;", "„")
            .replace("&rdquo;", "”")
            .replace("&ldquo;", "“")
            .replace("&mdash;", "—")
            .replace("&ndash;", "–")
            .replace("&#8222;", "„")
            .replace("&#8221;", "”")
            .replace("&#8212;", "—")
            .replace("&#8211;", "–")
    }
}
