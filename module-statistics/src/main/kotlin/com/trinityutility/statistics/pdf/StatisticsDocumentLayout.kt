package com.trinityutility.statistics.pdf

import com.trinityutility.statistics.data.StatisticsColumn
import com.trinityutility.statistics.data.StatisticsMonth
import com.trinityutility.statistics.domain.StatisticsCalendar
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import java.io.File

/**
 * Wymiary i położenia odwzorowujące wzór `Statystyka.pdf`
 * (strona Letter poziomo 791,95 × 611,95 pt, tabela 10 kolumn, 21 wierszy danych + podsumowanie).
 * Wartości wyrażone w punktach PDF; UI używa tych samych jednostek jako dp.
 */
object StatisticsDocumentLayout {
    const val PAGE_WIDTH = 791.95f
    const val PAGE_HEIGHT = 611.95f

    const val TABLE_LEFT = 36f
    const val TABLE_TOP_Y = 547.13f // współrzędna PDF liczona od dołu strony
    const val TABLE_TOP_FROM_TOP = PAGE_HEIGHT - TABLE_TOP_Y // 64,82 pt od górnej krawędzi
    const val HEADER_HEIGHT = 48.94f
    const val ROW_HEIGHT = 20.17f
    const val TABLE_WIDTH = 721.22f
    const val TABLE_HEIGHT = HEADER_HEIGHT + (StatisticsMonth.DATA_ROW_COUNT + 1) * ROW_HEIGHT

    const val TITLE_X = 36f
    const val TITLE_BASELINE_Y = 556.71f
    const val TITLE_TOP_FROM_TOP = 39.8f
    const val TITLE_FONT_SIZE = 20f

    const val HEADER_FONT_SIZE = 11f
    const val HEADER_SUBTITLE_FONT_SIZE = 7f
    const val HEADER_BASELINE_Y = 536.05f
    const val HEADER_SUBTITLE_BASELINE_Y = 526.57f

    const val SUMMARY_LABEL = "Razem w tym miesiącu"
    const val SUMMARY_FONT_SIZE = 12f
    const val SUMMARY_BASELINE_Y = 62.60f

    const val CELL_FONT_SIZE = 10f
    const val BORDER_WIDTH = 0.55f

    val COLUMN_BOUNDARIES: FloatArray = run {
        var x = TABLE_LEFT
        val result = mutableListOf(x)
        StatisticsColumn.entries.forEach { column ->
            x += column.widthPt
            result.add(x)
        }
        result.toFloatArray()
    }
}

/** Kolor RGB w skali 0..255 używany w generatorze PDF. */
internal data class PdfRgb(val r: Int, val g: Int, val b: Int) {
    val rf: Float get() = r / 255f
    val gf: Float get() = g / 255f
    val bf: Float get() = b / 255f
}

/**
 * Generator jednostronicowego PDF wzorowanego na `Statystyka.pdf`.
 * Rysuje nagłówek „Frekwencja na nabożeństwach: <Miesiąc Rok>”, kolorową tabelę
 * z 21 wierszami danych i wierszem „Razem w tym miesiącu” sumującym kolumny
 * „Trójca”, „Tabita” i „Włochy”. Czcionka: Carlito (osadzona podzbiorem).
 */
object StatisticsPdfGenerator {

    fun suggestedFileName(year: Int, month: Int): String =
        "Statystyka - ${StatisticsCalendar.monthYearTitle(year, month)}.pdf"

    /** Tytuł dokumentu umieszczany na stronie. */
    fun documentTitle(month: StatisticsMonth): String =
        "Frekwencja na nabożeństwach: ${StatisticsCalendar.monthYearTitle(month.year, month.month)}"

    /** Generuje kompletny plik PDF dla podanej tabeli miesiąca. */
    fun generate(month: StatisticsMonth, outputFile: File) {
        PDDocument().use { document ->
            val page = PDPage(PDRectangle(StatisticsDocumentLayout.PAGE_WIDTH, StatisticsDocumentLayout.PAGE_HEIGHT))
            document.addPage(page)
            val regular = loadFont(document, "fonts/Carlito-Regular.ttf")
            val bold = loadFont(document, "fonts/Carlito-Bold.ttf")
            document.documentInformation.apply {
                title = documentTitle(month)
                creator = "Trinity Utility"
                producer = "Trinity Utility (PDFBox)"
            }
            PDPageContentStream(document, page).use { contentStream ->
                val writer = PdfPageWriter(contentStream)
                drawBackgrounds(writer)
                drawBorders(writer)
                drawTitle(writer, month, bold)
                drawHeader(writer, bold)
                drawEntries(writer, month, regular)
                drawSummary(writer, month, bold)
            }
            outputFile.absoluteFile.parentFile?.mkdirs()
            document.save(outputFile)
        }
    }

    private fun loadFont(document: PDDocument, resource: String): PDType0Font {
        val stream = StatisticsPdfGenerator::class.java.classLoader?.getResourceAsStream(resource)
            ?: error("Brak zasobu czcionki: $resource")
        return stream.use { PDType0Font.load(document, it, true) }
    }

    private fun rgb(hex: Long): PdfRgb = PdfRgb(
        r = ((hex shr 16) and 0xFF).toInt(),
        g = ((hex shr 8) and 0xFF).toInt(),
        b = (hex and 0xFF).toInt()
    )

    private fun drawBackgrounds(writer: PdfPageWriter) {
        val boundaries = StatisticsDocumentLayout.COLUMN_BOUNDARIES
        val headerBottom = StatisticsDocumentLayout.TABLE_TOP_Y - StatisticsDocumentLayout.HEADER_HEIGHT

        for (column in StatisticsColumn.entries) {
            val group = column.group ?: continue
            writer.fillRect(
                x = boundaries[column.index],
                y = headerBottom,
                width = column.widthPt,
                height = StatisticsDocumentLayout.HEADER_HEIGHT,
                color = rgb(group.headerColorHex)
            )
        }

        // Wiersze danych oraz wiersz podsumowania (razem 22 wiersze pod nagłówkiem).
        for (row in 0..StatisticsMonth.DATA_ROW_COUNT) {
            val rowBottom = headerBottom - (row + 1) * StatisticsDocumentLayout.ROW_HEIGHT
            for (column in StatisticsColumn.numericColumns) {
                val group = column.group ?: continue
                writer.fillRect(
                    x = boundaries[column.index],
                    y = rowBottom,
                    width = column.widthPt,
                    height = StatisticsDocumentLayout.ROW_HEIGHT,
                    color = rgb(group.cellColorHex)
                )
            }
        }
    }

    private fun drawBorders(writer: PdfPageWriter) {
        val boundaries = StatisticsDocumentLayout.COLUMN_BOUNDARIES
        val left = boundaries.first()
        val right = boundaries.last()
        val headerBottom = StatisticsDocumentLayout.TABLE_TOP_Y - StatisticsDocumentLayout.HEADER_HEIGHT
        val summaryTop = headerBottom - StatisticsMonth.DATA_ROW_COUNT * StatisticsDocumentLayout.ROW_HEIGHT
        val tableBottom = summaryTop - StatisticsDocumentLayout.ROW_HEIGHT

        // Poziome linie: góra tabeli, dół nagłówka, każdy wiersz danych i dół podsumowania.
        writer.strokeLine(left, StatisticsDocumentLayout.TABLE_TOP_Y, right, StatisticsDocumentLayout.TABLE_TOP_Y)
        for (row in 0..(StatisticsMonth.DATA_ROW_COUNT + 1)) {
            val y = headerBottom - row * StatisticsDocumentLayout.ROW_HEIGHT
            writer.strokeLine(left, y, right, y)
        }

        // Pionowe linie. W wierszu „Razem w tym miesiącu” pierwsze trzy kolumny są scalone,
        // więc wewnętrzne linie x1 i x2 kończą się na górze wiersza podsumowania.
        for (i in boundaries.indices) {
            val endY = if (i == 1 || i == 2) summaryTop else tableBottom
            writer.strokeLine(boundaries[i], StatisticsDocumentLayout.TABLE_TOP_Y, boundaries[i], endY)
        }
    }

    private fun drawTitle(writer: PdfPageWriter, month: StatisticsMonth, bold: PDType0Font) {
        val (text, size) = fitText(
            font = bold,
            rawText = documentTitle(month),
            maxWidth = StatisticsDocumentLayout.PAGE_WIDTH - 2 * StatisticsDocumentLayout.TABLE_LEFT,
            preferredSize = StatisticsDocumentLayout.TITLE_FONT_SIZE
        )
        writer.drawText(text, bold, size, StatisticsDocumentLayout.TITLE_X, StatisticsDocumentLayout.TITLE_BASELINE_Y)
    }

    private fun drawHeader(writer: PdfPageWriter, bold: PDType0Font) {
        val boundaries = StatisticsDocumentLayout.COLUMN_BOUNDARIES
        for (column in StatisticsColumn.entries) {
            val left = boundaries[column.index]
            drawCenteredText(
                writer = writer,
                rawText = column.title,
                font = bold,
                preferredSize = StatisticsDocumentLayout.HEADER_FONT_SIZE,
                left = left,
                width = column.widthPt,
                baselineY = StatisticsDocumentLayout.HEADER_BASELINE_Y,
                horizontalPadding = 2f
            )
            column.subtitle?.let { subtitle ->
                drawCenteredText(
                    writer = writer,
                    rawText = subtitle,
                    font = bold,
                    preferredSize = StatisticsDocumentLayout.HEADER_SUBTITLE_FONT_SIZE,
                    left = left,
                    width = column.widthPt,
                    baselineY = StatisticsDocumentLayout.HEADER_SUBTITLE_BASELINE_Y,
                    horizontalPadding = 1.5f
                )
            }
        }
    }

    private fun drawEntries(writer: PdfPageWriter, month: StatisticsMonth, regular: PDType0Font) {
        val boundaries = StatisticsDocumentLayout.COLUMN_BOUNDARIES
        val headerBottom = StatisticsDocumentLayout.TABLE_TOP_Y - StatisticsDocumentLayout.HEADER_HEIGHT
        for (row in 0 until StatisticsMonth.DATA_ROW_COUNT) {
            val entry = month.entry(row)
            val rowBottom = headerBottom - (row + 1) * StatisticsDocumentLayout.ROW_HEIGHT
            val baseline = cellBaseline(
                font = regular,
                fontSize = StatisticsDocumentLayout.CELL_FONT_SIZE,
                rowBottom = rowBottom,
                rowHeight = StatisticsDocumentLayout.ROW_HEIGHT
            )
            for (column in StatisticsColumn.entries) {
                val text = column.displayText(entry)
                if (text.isBlank()) continue
                drawCenteredText(
                    writer = writer,
                    rawText = text,
                    font = regular,
                    preferredSize = StatisticsDocumentLayout.CELL_FONT_SIZE,
                    left = boundaries[column.index],
                    width = column.widthPt,
                    baselineY = baseline,
                    horizontalPadding = 2.5f
                )
            }
        }
    }

    private fun drawSummary(writer: PdfPageWriter, month: StatisticsMonth, bold: PDType0Font) {
        val boundaries = StatisticsDocumentLayout.COLUMN_BOUNDARIES
        val headerBottom = StatisticsDocumentLayout.TABLE_TOP_Y - StatisticsDocumentLayout.HEADER_HEIGHT
        val summaryBottom = headerBottom - (StatisticsMonth.DATA_ROW_COUNT + 1) * StatisticsDocumentLayout.ROW_HEIGHT
        val mergedWidth = boundaries[3] - boundaries[0]

        drawCenteredText(
            writer = writer,
            rawText = StatisticsDocumentLayout.SUMMARY_LABEL,
            font = bold,
            preferredSize = StatisticsDocumentLayout.SUMMARY_FONT_SIZE,
            left = boundaries[0],
            width = mergedWidth,
            baselineY = StatisticsDocumentLayout.SUMMARY_BASELINE_Y,
            horizontalPadding = 2f
        )

        val sumBaseline = cellBaseline(
            font = bold,
            fontSize = StatisticsDocumentLayout.CELL_FONT_SIZE,
            rowBottom = summaryBottom,
            rowHeight = StatisticsDocumentLayout.ROW_HEIGHT
        )
        for (column in StatisticsColumn.numericColumns) {
            drawCenteredText(
                writer = writer,
                rawText = month.sum(column).toString(),
                font = bold,
                preferredSize = StatisticsDocumentLayout.CELL_FONT_SIZE,
                left = boundaries[column.index],
                width = column.widthPt,
                baselineY = sumBaseline,
                horizontalPadding = 2.5f
            )
        }
    }

    private fun cellBaseline(font: PDType0Font, fontSize: Float, rowBottom: Float, rowHeight: Float): Float {
        val descriptor = font.fontDescriptor
        val rawAscent = descriptor?.ascent ?: 0f
        val ascent = (if (rawAscent > 0f) rawAscent else 750f) / 1000f * fontSize
        val rawDescent = descriptor?.descent ?: 0f
        val descent = when {
            rawDescent < 0f -> -rawDescent
            rawDescent > 0f -> rawDescent
            else -> 250f
        } / 1000f * fontSize
        return rowBottom + (rowHeight - (ascent + descent)) / 2f + descent
    }

    private fun drawCenteredText(
        writer: PdfPageWriter,
        rawText: String,
        font: PDType0Font,
        preferredSize: Float,
        left: Float,
        width: Float,
        baselineY: Float,
        horizontalPadding: Float
    ) {
        if (rawText.isBlank()) return
        val (text, size) = fitText(font, rawText, width - horizontalPadding * 2f, preferredSize)
        if (text.isEmpty()) return
        val textWidth = font.getStringWidth(text) / 1000f * size
        writer.drawText(text, font, size, left + (width - textWidth) / 2f, baselineY)
    }

    /**
     * Usuwa znaki, których nie obsługuje czcionka (i znaki sterujące), a następnie
     * dopasowuje rozmiar tekstu do szerokości komórki; w ostateczności skraca tekst.
     */
    private fun fitText(
        font: PDType0Font,
        rawText: String,
        maxWidth: Float,
        preferredSize: Float
    ): Pair<String, Float> {
        val text = sanitize(font, rawText)
        if (text.isEmpty() || maxWidth <= 0f) return "" to preferredSize
        fun width(value: String, size: Float): Float = font.getStringWidth(value) / 1000f * size

        val preferredWidth = width(text, preferredSize)
        if (preferredWidth <= maxWidth) return text to preferredSize
        val scaled = preferredSize * (maxWidth / preferredWidth)
        if (scaled >= 5f) return text to scaled

        val minSize = 5f
        var candidate = text
        while (candidate.isNotEmpty() && width(candidate, minSize) > maxWidth) {
            candidate = candidate.dropLast(1)
        }
        if (candidate.isEmpty()) return "" to minSize
        var shortened = candidate.trimEnd()
        while (shortened.isNotEmpty() && width("$shortened...", minSize) > maxWidth) {
            shortened = shortened.dropLast(1)
        }
        return (if (shortened.isEmpty()) "" else "$shortened...") to minSize
    }

    private fun sanitize(font: PDType0Font, rawText: String): String {
        if (rawText.isEmpty()) return ""
        val result = StringBuilder(rawText.length)
        var i = 0
        while (i < rawText.length) {
            val codePoint = rawText.codePointAt(i)
            i += Character.charCount(codePoint)
            if (codePoint == '\n'.code || codePoint == '\r'.code || codePoint == '\t'.code) {
                result.append(' ')
                continue
            }
            val piece = String(Character.toChars(codePoint))
            val supported = runCatching { font.getStringWidth(piece) }.isSuccess
            if (supported) result.append(piece)
        }
        return result.toString().trim()
    }

    private class PdfPageWriter(private val contentStream: PDPageContentStream) {

        fun fillRect(x: Float, y: Float, width: Float, height: Float, color: PdfRgb) {
            contentStream.setNonStrokingColor(color.rf, color.gf, color.bf)
            contentStream.addRect(x, y, width, height)
            contentStream.fill()
        }

        fun strokeLine(x1: Float, y1: Float, x2: Float, y2: Float) {
            contentStream.setStrokingColor(0f, 0f, 0f)
            contentStream.setLineWidth(StatisticsDocumentLayout.BORDER_WIDTH)
            contentStream.moveTo(x1, y1)
            contentStream.lineTo(x2, y2)
            contentStream.stroke()
        }

        fun drawText(text: String, font: PDType0Font, size: Float, x: Float, baselineY: Float) {
            if (text.isEmpty()) return
            contentStream.setNonStrokingColor(0f, 0f, 0f)
            contentStream.beginText()
            contentStream.setFont(font, size)
            contentStream.newLineAtOffset(x, baselineY)
            contentStream.showText(text)
            contentStream.endText()
        }
    }
}
