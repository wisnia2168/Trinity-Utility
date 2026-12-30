package com.trinityutility.announcements.layout

import com.trinityutility.announcements.data.AnnouncementDocument
import com.trinityutility.announcements.data.AnnouncementItem
import com.trinityutility.announcements.data.AnnouncementItemType
import com.trinityutility.announcements.domain.AnnouncementsTextProcessor
import java.util.Locale
import kotlin.math.floor

enum class AnnouncementFont {
    CORMORANT_SEMIBOLD,
    CORMORANT_BOLD,
    LATO_REGULAR,
    LATO_BOLD,
    LATO_ITALIC,
    LATO_BLACK
}

data class RgbColor(val r: Float, val g: Float, val b: Float) {
    companion object {
        val Black = RgbColor(0f, 0f, 0f)
        val White = RgbColor(1f, 1f, 1f)
        val Title = RgbColor(0.301991f, 0.231403f, 0.15288f)
        val Verse = RgbColor(0.309804f, 0.28629f, 0.254917f)
        val FooterPage = RgbColor(0.1529f, 0.1451f, 0.1294f)
        val MainHeading = RgbColor(0.0392f, 0.0392f, 0.0353f)
        val Gold = RgbColor(0.6471f, 0.4863f, 0.2627f)
        val Heading = RgbColor(0.09f, 0.078f, 0.066f)
        val Muted = RgbColor(0.467f, 0.447f, 0.408f)
        val IntentionsBackground = RgbColor(0.9843f, 0.9725f, 0.9490f)
        val IntentionsBorder = RgbColor(0.82f, 0.735f, 0.615f)
    }
}

/** Dostęp do metryk fontów i normalizacji znaków używany przez wspólny układ stron. */
interface AnnouncementFontContext {
    fun sanitize(font: AnnouncementFont, text: String): String
    fun width(font: AnnouncementFont, text: String, size: Float): Float
}

enum class AnnouncementSectionKind { GENERAL, EVENTS, INTENTIONS }

sealed interface AnnouncementDrawOp

data class TextOp(
    val text: String,
    val x: Float,
    val baselineY: Float,
    val font: AnnouncementFont,
    val size: Float,
    val color: RgbColor,
    val letterSpacing: Float = 0f
) : AnnouncementDrawOp

data class RectOp(
    val x: Float,
    val yTop: Float,
    val width: Float,
    val height: Float,
    val color: RgbColor
) : AnnouncementDrawOp

data class LineOp(
    val x1: Float,
    val y1: Float,
    val x2: Float,
    val y2: Float,
    val color: RgbColor,
    val lineWidth: Float
) : AnnouncementDrawOp

data class CircleOp(
    val cx: Float,
    val cy: Float,
    val radius: Float,
    val strokeColor: RgbColor,
    val fillColor: RgbColor?,
    val lineWidth: Float
) : AnnouncementDrawOp

data class IconOp(
    val kind: AnnouncementSectionKind,
    val cx: Float,
    val cy: Float,
    val size: Float,
    val color: RgbColor
) : AnnouncementDrawOp

data class AnnouncementPageLayout(
    val isFirstPage: Boolean,
    val ops: List<AnnouncementDrawOp>
)

/**
 * Wspólny układ stron A4 (595,68 × 842,4 pt) odwzorowujący szablony
 * `Template.pdf` / `Template 2 pages.pdf` oraz przykład `Example.pdf`.
 *
 * Współrzędne tekstu to położenie linii bazowej mierzone od górnej krawędzi strony.
 * Generator PDF rysuje dokładnie te same operacje, więc podgląd (render PDF)
 * i plik wynikowy są identyczne.
 */
class AnnouncementsLayout(private val fonts: AnnouncementFontContext) {

    companion object {
        const val PAGE_WIDTH = 595.68f
        const val PAGE_HEIGHT = 842.4f

        const val PAGE_CENTER_X = 297.84f

        // Strona 1 – nagłówek dynamiczny (tytuł i werset)
        const val TITLE_BASELINE = 268.347f
        const val TITLE_FONT_SIZE = 21f
        const val TITLE_LINE_HEIGHT = 22.68f
        const val TITLE_MAX_WIDTH = 470f
        const val TITLE_LETTER_SPACING = -1.2873f

        const val VERSE_BASELINE_WITH_TITLE = 291.776f
        const val VERSE_BASELINE_ONLY = 271.0f
        const val VERSE_FONT_SIZE = 12.495f
        const val VERSE_LINE_HEIGHT = 17.75f
        const val VERSE_MAX_WIDTH = 456f

        // Treść
        const val BODY_FONT_SIZE = 13f
        const val BODY_LINE_HEIGHT = 15.6f
        const val MARKER_LEFT = 46.8277f
        const val TEXT_LEFT = 64.8277f
        const val TEXT_RIGHT = 549.3f
        const val TEXT_WIDTH = TEXT_RIGHT - TEXT_LEFT

        const val SUBPOINT_BULLET_LEFT = 64.8277f
        const val SUBPOINT_TEXT_LEFT = 79.8277f
        const val SUBPOINT_TEXT_WIDTH = TEXT_RIGHT - SUBPOINT_TEXT_LEFT

        const val PAGE1_BODY_BASELINE = 300.24f
        const val NEXT_PAGE_BODY_BASELINE = 300.24f
        const val BODY_MAX_BASELINE = 752.0f

        const val PARAGRAPH_GAP = 12.0f
        const val CONTINUATION_PARAGRAPH_GAP = 8.25f
        const val SUBPOINT_GAP = 3.0f
        const val HEADING_GAP = 26.0f

        // Nagłówki sekcji
        const val HEADING_FONT_SIZE = 24f
        const val HEADING_LINE_HEIGHT = 24.5f
        const val HEADING_LEFT = 72f
        const val HEADING_RIGHT = 549.3f
        const val HEADING_WIDTH = HEADING_RIGHT - HEADING_LEFT
        const val HEADING_UNDERLINE_OFFSET = 6.0f
        const val HEADING_AFTER = 26.0f
        const val ICON_CENTER_X = 48.0f
        const val ICON_RADIUS = 15.5f
        const val ICON_SIZE = 18.0f

        // Stopka
        const val PAGE_NUMBER_RIGHT = 562.43f
        const val PAGE_NUMBER_BASELINE = 791.60f
        const val PAGE_NUMBER_FONT_SIZE = 10.9916f
        const val PAGE_NUMBER_WHITE_X = 466f
        const val PAGE_NUMBER_WHITE_Y = 779.0f
        const val PAGE_NUMBER_WHITE_W = 101f
        const val PAGE_NUMBER_WHITE_H = 18f

        // Nadpisanie nazwy dokumentu (gdy różna od domyślnej)
        const val DOC_NAME_BASELINE = 204.593f
        const val DOC_NAME_FONT_SIZE = 33.7477f
        const val DOC_NAME_MAX_WIDTH = 452f
        const val DOC_NAME_WHITE_X = 58f
        const val DOC_NAME_WHITE_Y = 166f
        const val DOC_NAME_WHITE_W = 480f
        const val DOC_NAME_WHITE_H = 52f
    }

    fun sectionKind(heading: String): AnnouncementSectionKind {
        val folded = AnnouncementsTextProcessor.foldText(heading)
        return when {
            folded.contains("wydarzen") || folded.contains("kalendarz") -> AnnouncementSectionKind.EVENTS
            folded.contains("intencj") -> AnnouncementSectionKind.INTENTIONS
            else -> AnnouncementSectionKind.GENERAL
        }
    }

    fun layout(document: AnnouncementDocument): List<AnnouncementPageLayout> {
        val pages = mutableListOf<PageState>()
        var page = PageState(isFirst = true)
        pages.add(page)

        var nextBaseline = PAGE1_BODY_BASELINE
        var hasAnyElement = false
        var justPlacedHeading = false
        var pageHasBlock = false

        var currentKind = AnnouncementSectionKind.GENERAL
        var counter = 0

        fun textWidth(font: AnnouncementFont, text: String, size: Float, letterSpacing: Float): Float {
            if (text.isEmpty()) return 0f
            val tracking = if (letterSpacing != 0f) (text.length - 1) * letterSpacing else 0f
            return fonts.width(font, text, size) + tracking
        }

        fun wrap(
            raw: String,
            font: AnnouncementFont,
            size: Float,
            maxWidth: Float,
            letterSpacing: Float = 0f
        ): List<String> {
            val text = fonts.sanitize(font, raw).replace(Regex("\\s+"), " ").trim()
            if (text.isEmpty()) return listOf("")
            val words = text.split(' ').filter { it.isNotEmpty() }
            val lines = mutableListOf<String>()
            var line = StringBuilder()
            fun flushLine() {
                if (line.isNotEmpty()) {
                    lines.add(line.toString())
                    line = StringBuilder()
                }
            }
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                if (textWidth(font, candidate, size, letterSpacing) <= maxWidth) {
                    line = StringBuilder(candidate)
                } else {
                    if (line.isNotEmpty()) {
                        flushLine()
                        if (textWidth(font, word, size, letterSpacing) <= maxWidth) {
                            line = StringBuilder(word)
                            continue
                        }
                    }
                    // Bardzo długie słowo – łamanie znak po znaku.
                    var chunk = StringBuilder()
                    for (ch in word) {
                        val test = chunk.toString() + ch
                        if (chunk.isNotEmpty() && textWidth(font, test, size, letterSpacing) > maxWidth) {
                            lines.add(chunk.toString())
                            chunk = StringBuilder().append(ch)
                        } else {
                            chunk.append(ch)
                        }
                    }
                    line = chunk
                }
            }
            flushLine()
            return if (lines.isEmpty()) listOf("") else lines
        }


        // --- Nagłówki sekcji ---
        data class HeadingBuilt(val ops: List<AnnouncementDrawOp>, val lastBaseline: Float)

        fun buildHeadingOps(text: String, kind: AnnouncementSectionKind, firstBaseline: Float): HeadingBuilt {
            val upper = text.ifBlank { "Sekcja" }.trim().uppercase(Locale.forLanguageTag("pl-PL"))
            val lines = wrap(upper, AnnouncementFont.CORMORANT_SEMIBOLD, HEADING_FONT_SIZE, HEADING_WIDTH)
            val lastBaseline = firstBaseline + (lines.size - 1) * HEADING_LINE_HEIGHT
            val ops = mutableListOf<AnnouncementDrawOp>()
            val iconCenterY = lastBaseline - 8.5f
            ops.add(
                CircleOp(
                    cx = ICON_CENTER_X,
                    cy = iconCenterY,
                    radius = ICON_RADIUS,
                    strokeColor = RgbColor.Gold,
                    fillColor = RgbColor.White,
                    lineWidth = 1.1f
                )
            )
            ops.add(IconOp(kind, ICON_CENTER_X, iconCenterY, ICON_SIZE, RgbColor.Gold))
            lines.forEachIndexed { index, line ->
                if (line.isNotEmpty()) {
                    ops.add(
                        TextOp(
                            text = line,
                            x = HEADING_LEFT,
                            baselineY = firstBaseline + index * HEADING_LINE_HEIGHT,
                            font = AnnouncementFont.CORMORANT_SEMIBOLD,
                            size = HEADING_FONT_SIZE,
                            color = RgbColor.Heading
                        )
                    )
                }
            }
            ops.add(
                LineOp(
                    HEADING_LEFT,
                    lastBaseline + HEADING_UNDERLINE_OFFSET,
                    HEADING_RIGHT,
                    lastBaseline + HEADING_UNDERLINE_OFFSET,
                    RgbColor.Gold,
                    0.75f
                )
            )
            return HeadingBuilt(ops, lastBaseline)
        }


        fun resetPageState(newPage: PageState) {
            page = newPage
            nextBaseline = NEXT_PAGE_BODY_BASELINE
            hasAnyElement = false
            justPlacedHeading = false
            pageHasBlock = false
        }

        fun newPage() {
            val fresh = PageState(isFirst = false)
            pages.add(fresh)
            resetPageState(fresh)
        }

        // --- Strona 1: tytuł, werset i wyliczenie początku treści ---
        val titleText = document.title.trim()
        val verseText = document.verse.trim()
        val verseRef = document.verseRef.trim()

        var lastTitleBaseline = TITLE_BASELINE
        if (titleText.isNotEmpty()) {
            val lines = wrap(
                titleText,
                AnnouncementFont.LATO_REGULAR,
                TITLE_FONT_SIZE,
                TITLE_MAX_WIDTH,
                TITLE_LETTER_SPACING
            )
            lines.forEachIndexed { index, line ->
                if (line.isNotEmpty()) {
                    val baseline = TITLE_BASELINE + index * TITLE_LINE_HEIGHT
                    val width = textWidth(AnnouncementFont.LATO_REGULAR, line, TITLE_FONT_SIZE, TITLE_LETTER_SPACING)
                    page.ops.add(
                        TextOp(
                            text = line,
                            x = PAGE_CENTER_X - width / 2f,
                            baselineY = baseline,
                            font = AnnouncementFont.LATO_REGULAR,
                            size = TITLE_FONT_SIZE,
                            color = RgbColor.Title,
                            letterSpacing = TITLE_LETTER_SPACING
                        )
                    )
                    lastTitleBaseline = baseline
                }
            }
        }

        var lastVerseBaseline = 0f
        if (verseText.isNotEmpty()) {
            val fullVerse = buildString {
                append('„')
                append(verseText)
                if (verseRef.isNotEmpty()) {
                    append(' ')
                    append(verseRef)
                }
                append('”')
            }
            val verseStart = if (titleText.isNotEmpty()) {
                lastTitleBaseline + (VERSE_BASELINE_WITH_TITLE - TITLE_BASELINE)
            } else {
                VERSE_BASELINE_ONLY
            }
            val lines = wrap(fullVerse, AnnouncementFont.LATO_ITALIC, VERSE_FONT_SIZE, VERSE_MAX_WIDTH)
            lines.forEachIndexed { index, line ->
                if (line.isNotEmpty()) {
                    val baseline = verseStart + index * VERSE_LINE_HEIGHT
                    val width = fonts.width(AnnouncementFont.LATO_ITALIC, line, VERSE_FONT_SIZE)
                    page.ops.add(
                        TextOp(
                            text = line,
                            x = PAGE_CENTER_X - width / 2f,
                            baselineY = baseline,
                            font = AnnouncementFont.LATO_ITALIC,
                            size = VERSE_FONT_SIZE,
                            color = RgbColor.Verse
                        )
                    )
                    lastVerseBaseline = baseline
                }
            }
        }

        nextBaseline = when {
            verseText.isNotEmpty() -> lastVerseBaseline + 46.465f
            titleText.isNotEmpty() -> maxOf(PAGE1_BODY_BASELINE, lastTitleBaseline + 31.893f)
            else -> PAGE1_BODY_BASELINE
        }

        fun placeHeading(heading: String, kind: AnnouncementSectionKind) {
            if (kind == AnnouncementSectionKind.INTENTIONS && hasAnyElement && !justPlacedHeading) {
                newPage()
            }
            val upper = heading.ifBlank { "Sekcja" }.trim().uppercase(Locale.forLanguageTag("pl-PL"))
            val lineCount = wrap(upper, AnnouncementFont.CORMORANT_SEMIBOLD, HEADING_FONT_SIZE, HEADING_WIDTH).size
            var guard = 0
            while (guard++ < 50) {
                val gap = if (!hasAnyElement || justPlacedHeading) 0f else HEADING_GAP
                val first = nextBaseline + gap
                val last = first + (lineCount - 1) * HEADING_LINE_HEIGHT
                val fitsHeading = last + HEADING_UNDERLINE_OFFSET <= BODY_MAX_BASELINE
                val fitsFirstLine = last + HEADING_AFTER <= BODY_MAX_BASELINE
                if ((fitsHeading && (fitsFirstLine || !pageHasBlock)) || !hasAnyElement) {
                    val built = buildHeadingOps(heading, kind, first)
                    page.ops.addAll(built.ops)
                    hasAnyElement = true
                    justPlacedHeading = true
                    pageHasBlock = false
                    nextBaseline = built.lastBaseline + HEADING_AFTER
                    return
                }
                newPage()
            }
        }

        // --- Bloki tekstowe (akapity i podpunkty) ---
        data class TextBlockSpec(
            val lines: List<String>,
            val firstMarker: String?,
            val markerX: Float,
            val markerSize: Float,
            val markerColor: RgbColor,
            val textX: Float,
            val intentionsBackground: Boolean
        )

        fun buildTextBlockOps(spec: TextBlockSpec, firstBaseline: Float): List<AnnouncementDrawOp> {
            val ops = mutableListOf<AnnouncementDrawOp>()
            val lastBaseline = firstBaseline + (spec.lines.size - 1) * BODY_LINE_HEIGHT
            if (spec.intentionsBackground) {
                val top = firstBaseline - 14.0f
                val bottom = lastBaseline + 5.5f
                ops.add(RectOp(39f, top, 512f, bottom - top, RgbColor.IntentionsBackground))
                ops.add(LineOp(39f, top, 39f, bottom, RgbColor.IntentionsBorder, 1.5f))
            }
            if (spec.firstMarker != null) {
                ops.add(
                    TextOp(
                        text = spec.firstMarker,
                        x = spec.markerX,
                        baselineY = firstBaseline,
                        font = AnnouncementFont.LATO_REGULAR,
                        size = spec.markerSize,
                        color = spec.markerColor
                    )
                )
            }
            spec.lines.forEachIndexed { index, line ->
                if (line.isNotEmpty()) {
                    ops.add(
                        TextOp(
                            text = line,
                            x = spec.textX,
                            baselineY = firstBaseline + index * BODY_LINE_HEIGHT,
                            font = AnnouncementFont.LATO_REGULAR,
                            size = BODY_FONT_SIZE,
                            color = RgbColor.Black
                        )
                    )
                }
            }
            return ops
        }

        fun placeTextBlock(initialGap: Float, spec: TextBlockSpec) {
            var remaining = spec.lines
            var gap = initialGap
            var marker = spec.firstMarker
            var guard = 0
            while (remaining.isNotEmpty() && guard++ < 200) {
                val gapUsed = if (!hasAnyElement || justPlacedHeading) 0f else gap
                val first = nextBaseline + gapUsed
                val maxLines = floor((BODY_MAX_BASELINE - first) / BODY_LINE_HEIGHT).toInt() + 1
                if (maxLines <= 0) {
                    newPage()
                    gap = 0f
                    continue
                }
                if (remaining.size <= maxLines) {
                    val chunkSpec = spec.copy(lines = remaining, firstMarker = marker)
                    page.ops.addAll(buildTextBlockOps(chunkSpec, first))
                    val last = first + (remaining.size - 1) * BODY_LINE_HEIGHT
                    hasAnyElement = true
                    justPlacedHeading = false
                    pageHasBlock = true
                    nextBaseline = last + BODY_LINE_HEIGHT
                    return
                }
                if (pageHasBlock) {
                    newPage()
                    gap = 0f
                    continue
                }
                // Blok dłuższy niż cała strona – dzielimy na linie.
                val take = maxLines
                val chunk = remaining.take(take)
                val chunkSpec = spec.copy(lines = chunk, firstMarker = marker)
                page.ops.addAll(buildTextBlockOps(chunkSpec, first))
                val last = first + (take - 1) * BODY_LINE_HEIGHT
                hasAnyElement = true
                justPlacedHeading = false
                pageHasBlock = true
                nextBaseline = last + BODY_LINE_HEIGHT
                remaining = remaining.drop(take)
                marker = null
                gap = 0f
                if (remaining.isNotEmpty()) newPage()
            }
        }

        // --- Iteracja po elementach dokumentu ---
        document.items.forEach { item ->
            if (item.type == AnnouncementItemType.SECTION) {
                val heading = item.heading.trim().ifBlank { "Sekcja" }
                currentKind = sectionKind(heading)
                counter = 0
                placeHeading(heading, currentKind)
                return@forEach
            }
            counter++
            val paragraphs = item.body
                .split(Regex("\\n\\s*\\n"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .ifEmpty { listOf("") }
            val kind = currentKind
            paragraphs.forEachIndexed { index, paragraph ->
                val lines = wrap(paragraph, AnnouncementFont.LATO_REGULAR, BODY_FONT_SIZE, TEXT_WIDTH)
                val marker = when {
                    index != 0 -> null
                    kind == AnnouncementSectionKind.GENERAL -> "$counter."
                    else -> "•"
                }
                val markerColor = if (kind == AnnouncementSectionKind.GENERAL) RgbColor.Black else RgbColor.Gold
                val markerSize = if (kind == AnnouncementSectionKind.GENERAL) BODY_FONT_SIZE else 14f
                val gap = if (index == 0) PARAGRAPH_GAP else CONTINUATION_PARAGRAPH_GAP
                placeTextBlock(
                    gap,
                    TextBlockSpec(
                        lines = lines,
                        firstMarker = marker,
                        markerX = MARKER_LEFT,
                        markerSize = markerSize,
                        markerColor = markerColor,
                        textX = TEXT_LEFT,
                        intentionsBackground = kind == AnnouncementSectionKind.INTENTIONS
                    )
                )
            }
            val subpoints = AnnouncementsTextProcessor.splitLines(item.subpoints)
                .filter { it.isNotBlank() }
            subpoints.forEach { subpoint ->
                val lines = wrap(subpoint, AnnouncementFont.LATO_REGULAR, BODY_FONT_SIZE, SUBPOINT_TEXT_WIDTH)
                placeTextBlock(
                    SUBPOINT_GAP,
                    TextBlockSpec(
                        lines = lines,
                        firstMarker = "•",
                        markerX = SUBPOINT_BULLET_LEFT,
                        markerSize = 14f,
                        markerColor = RgbColor.Gold,
                        textX = SUBPOINT_TEXT_LEFT,
                        intentionsBackground = kind == AnnouncementSectionKind.INTENTIONS
                    )
                )
            }
        }

        if (document.items.isEmpty()) {
            val message = "Dodaj pierwsze ogłoszenie."
            val width = fonts.width(AnnouncementFont.LATO_ITALIC, message, 14f)
            page.ops.add(
                TextOp(
                    text = message,
                    x = PAGE_CENTER_X - width / 2f,
                    baselineY = nextBaseline + 70f,
                    font = AnnouncementFont.LATO_ITALIC,
                    size = 14f,
                    color = RgbColor.Muted
                )
            )
        }

        // --- Nakładki wspólne: nazwa dokumentu, numery stron ---
        val docName = document.documentName.trim().ifBlank { AnnouncementDocument.DEFAULT_DOCUMENT_NAME }
        val docNameText = docName.uppercase(Locale.forLanguageTag("pl-PL"))
        var docNameSize = DOC_NAME_FONT_SIZE
        while (docNameSize > 18f &&
            fonts.width(AnnouncementFont.CORMORANT_BOLD, docNameText, docNameSize) > DOC_NAME_MAX_WIDTH
        ) {
            docNameSize -= 0.75f
        }

        val totalPages = pages.size
        pages.forEachIndexed { index, pg ->
            val overlay = mutableListOf<AnnouncementDrawOp>()
            overlay.add(RectOp(DOC_NAME_WHITE_X, DOC_NAME_WHITE_Y, DOC_NAME_WHITE_W, DOC_NAME_WHITE_H, RgbColor.White))
            val nameWidth = fonts.width(AnnouncementFont.CORMORANT_BOLD, docNameText, docNameSize)
            overlay.add(
                TextOp(
                    text = docNameText,
                    x = PAGE_CENTER_X - nameWidth / 2f,
                    baselineY = DOC_NAME_BASELINE,
                    font = AnnouncementFont.CORMORANT_BOLD,
                    size = docNameSize,
                    color = RgbColor.MainHeading
                )
            )
            overlay.add(
                RectOp(
                    PAGE_NUMBER_WHITE_X,
                    PAGE_NUMBER_WHITE_Y,
                    PAGE_NUMBER_WHITE_W,
                    PAGE_NUMBER_WHITE_H,
                    RgbColor.White
                )
            )
            val pageLabel = "Strona ${index + 1} z $totalPages"
            val pageLabelWidth = fonts.width(
                AnnouncementFont.LATO_BLACK,
                pageLabel,
                PAGE_NUMBER_FONT_SIZE
            )
            overlay.add(
                TextOp(
                    text = pageLabel,
                    x = PAGE_NUMBER_RIGHT - pageLabelWidth,
                    baselineY = PAGE_NUMBER_BASELINE,
                    font = AnnouncementFont.LATO_BLACK,
                    size = PAGE_NUMBER_FONT_SIZE,
                    color = RgbColor.FooterPage
                )
            )
            // Nakładki rysujemy na początku (przykrywają tło), treść pozostaje na wierzchu.
            pg.ops.addAll(0, overlay)
        }

        return pages.map { it.toLayout() }
    }

    private class PageState(val isFirst: Boolean) {
        val ops = mutableListOf<AnnouncementDrawOp>()
        fun toLayout(): AnnouncementPageLayout = AnnouncementPageLayout(isFirst, ops.toList())
    }
}
