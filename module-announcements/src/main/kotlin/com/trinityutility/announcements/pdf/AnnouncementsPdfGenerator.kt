package com.trinityutility.announcements.pdf

import com.trinityutility.announcements.data.AnnouncementDocument
import com.trinityutility.announcements.layout.AnnouncementDrawOp
import com.trinityutility.announcements.layout.AnnouncementFont
import com.trinityutility.announcements.layout.AnnouncementFontContext
import com.trinityutility.announcements.layout.AnnouncementsLayout
import com.trinityutility.announcements.layout.CircleOp
import com.trinityutility.announcements.layout.IconOp
import com.trinityutility.announcements.layout.LineOp
import com.trinityutility.announcements.layout.RectOp
import com.trinityutility.announcements.layout.RgbColor
import com.trinityutility.announcements.layout.TextOp
import org.apache.pdfbox.Loader
import org.apache.pdfbox.multipdf.LayerUtility
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import java.io.ByteArrayOutputStream
import java.io.File

/** Ładowanie fontów i metryk PDFBox dla wspólnego układu stron. */
internal class PdfFonts private constructor(
    private val doc: PDDocument,
    private val fonts: Map<AnnouncementFont, PDType0Font>
) : AnnouncementFontContext {

    private val glyphCache = HashMap<Long, Boolean>()

    fun fontFor(font: AnnouncementFont): PDType0Font = fonts.getValue(font)

    override fun sanitize(font: AnnouncementFont, text: String): String {
        val pdFont = fonts.getValue(font)
        val builder = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            val len = Character.charCount(cp)
            when {
                cp == '\n'.code || cp == '\t'.code || cp == '\r'.code -> builder.append(' ')
                cp == 0x00AD -> {}
                cp < 0x20 -> {}
                supports(pdFont, font, cp) -> builder.appendCodePoint(cp)
                cp == 0x2011 -> builder.append('-')
                else -> builder.append('?')
            }
            i += len
        }
        return builder.toString()
    }

    private fun supports(pdFont: PDType0Font, font: AnnouncementFont, codePoint: Int): Boolean {
        val key = (font.ordinal.toLong() shl 32) or codePoint.toLong()
        return glyphCache.getOrPut(key) {
            runCatching { pdFont.cmapLookup.getGlyphId(codePoint) > 0 }.getOrDefault(false)
        }
    }

    override fun width(font: AnnouncementFont, text: String, size: Float): Float {
        if (text.isEmpty()) return 0f
        val pdFont = fonts.getValue(font)
        return runCatching { pdFont.getStringWidth(text) / 1000f * size }.getOrDefault(0f)
    }

    companion object {
        fun load(doc: PDDocument): PdfFonts {
            val files = mapOf(
                AnnouncementFont.CORMORANT_SEMIBOLD to "fonts/cormorant-semibold.ttf",
                AnnouncementFont.CORMORANT_BOLD to "fonts/cormorant-bold.ttf",
                AnnouncementFont.LATO_REGULAR to "fonts/lato-regular.ttf",
                AnnouncementFont.LATO_BOLD to "fonts/lato-bold.ttf",
                AnnouncementFont.LATO_ITALIC to "fonts/lato-italic.ttf",
                AnnouncementFont.LATO_BLACK to "fonts/lato-black.ttf"
            )
            val loaded = files.mapValues { (_, path) ->
                val bytes = readResource(path)
                PDType0Font.load(doc, bytes.inputStream(), true)
            }
            return PdfFonts(doc, loaded)
        }

        fun readResource(path: String): ByteArray {
            val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
                ?: ClassLoader.getSystemResourceAsStream(path)
                ?: error("Brak zasobu: $path")
            return stream.use { it.readBytes() }
        }
    }
}

/**
 * Generator PDF modułu „Ogłoszenia”.
 *
 * Tłem stron są oryginalne strony szablonu (`Template 2 pages.pdf`): strona 1
 * z pełnym zdjęciem kopuły, logo, nagłówkiem i stopką oraz strona 2 z napisem
 * „Ciąg dalszy”. Na tym tle rysowana jest dynamiczna treść (tytuł, werset,
 * sekcje, ogłoszenia, podpunkty) oraz aktualne numery stron. Dzięki temu plik
 * wygląda jak `Example.pdf`, a liczba stron rośnie automatycznie.
 */
object AnnouncementsPdfGenerator {

    private const val TEMPLATE_RESOURCE = "templates/announcements-bg.pdf"
    private val PAGE_RECTANGLE = PDRectangle(AnnouncementsLayout.PAGE_WIDTH, AnnouncementsLayout.PAGE_HEIGHT)

    fun suggestedFileName(document: AnnouncementDocument): String {
        val base = document.documentName.trim().ifBlank { AnnouncementDocument.DEFAULT_DOCUMENT_NAME }
        val withDate = if (document.date.isNotBlank()) "$base - ${document.date}" else base
        val sanitized = withDate
            .replace(Regex("[\\\\/:*?\"<>|\\r\\n]+"), "-")
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim('.')
        return (sanitized.ifBlank { "Ogloszenia parafialne" }) + ".pdf"
    }

    fun generate(document: AnnouncementDocument, target: File) {
        target.absoluteFile.parentFile?.mkdirs()
        target.writeBytes(generateBytes(document))
    }

    fun generateBytes(document: AnnouncementDocument): ByteArray {
        val templateBytes = PdfFonts.readResource(TEMPLATE_RESOURCE)
        Loader.loadPDF(templateBytes).use { templateDoc ->
            PDDocument().use { out ->
                val layer = LayerUtility(out)
                val firstForm = layer.importPageAsForm(templateDoc, 0)
                val secondForm = layer.importPageAsForm(templateDoc, 1)
                val fonts = PdfFonts.load(out)
                val layout = AnnouncementsLayout(fonts)
                val pages = layout.layout(document)

                pages.forEach { pageLayout ->
                    val page = PDPage(PAGE_RECTANGLE)
                    out.addPage(page)
                    PDPageContentStream(out, page, PDPageContentStream.AppendMode.OVERWRITE, true, true).use { cs ->
                        cs.saveGraphicsState()
                        cs.drawForm(if (pageLayout.isFirstPage) firstForm else secondForm)
                        cs.restoreGraphicsState()
                        drawOps(cs, pageLayout.ops, fonts)
                    }
                }

                val output = ByteArrayOutputStream()
                out.save(output)
                return output.toByteArray()
            }
        }
    }

    private fun drawOps(cs: PDPageContentStream, ops: List<AnnouncementDrawOp>, fonts: PdfFonts) {
        ops.forEach { op ->
            when (op) {
                is RectOp -> drawRect(cs, op)
                is LineOp -> drawLine(cs, op)
                is CircleOp -> drawCircle(cs, op)
                is IconOp -> drawIcon(cs, op)
                is TextOp -> drawText(cs, op, fonts)
            }
        }
    }

    private fun pdfY(yFromTop: Float): Float = AnnouncementsLayout.PAGE_HEIGHT - yFromTop

    private fun setFill(cs: PDPageContentStream, color: RgbColor) {
        cs.setNonStrokingColor(color.r, color.g, color.b)
    }

    private fun setStroke(cs: PDPageContentStream, color: RgbColor) {
        cs.setStrokingColor(color.r, color.g, color.b)
    }

    private fun drawRect(cs: PDPageContentStream, op: RectOp) {
        setFill(cs, op.color)
        cs.addRect(op.x, pdfY(op.yTop + op.height), op.width, op.height)
        cs.fill()
    }

    private fun drawLine(cs: PDPageContentStream, op: LineOp) {
        setStroke(cs, op.color)
        cs.setLineWidth(op.lineWidth)
        cs.moveTo(op.x1, pdfY(op.y1))
        cs.lineTo(op.x2, pdfY(op.y2))
        cs.stroke()
    }

    private fun drawCircle(cs: PDPageContentStream, op: CircleOp) {
        val cx = op.cx
        val cy = pdfY(op.cy)
        val r = op.radius
        val k = 0.5522848f * r
        cs.moveTo(cx + r, cy)
        cs.curveTo(cx + r, cy + k, cx + k, cy + r, cx, cy + r)
        cs.curveTo(cx - k, cy + r, cx - r, cy + k, cx - r, cy)
        cs.curveTo(cx - r, cy - k, cx - k, cy - r, cx, cy - r)
        cs.curveTo(cx + k, cy - r, cx + r, cy - k, cx + r, cy)
        cs.closePath()
        setStroke(cs, op.strokeColor)
        cs.setLineWidth(op.lineWidth)
        if (op.fillColor != null) {
            setFill(cs, op.fillColor)
            cs.fillAndStroke()
        } else {
            cs.stroke()
        }
    }

    private fun drawText(cs: PDPageContentStream, op: TextOp, fonts: PdfFonts) {
        if (op.text.isEmpty()) return
        val text = fonts.sanitize(op.font, op.text)
        if (text.isEmpty()) return
        setFill(cs, op.color)
        cs.beginText()
        cs.setFont(fonts.fontFor(op.font), op.size)
        if (op.letterSpacing != 0f) cs.setCharacterSpacing(op.letterSpacing)
        cs.newLineAtOffset(op.x, pdfY(op.baselineY))
        cs.showText(text)
        cs.endText()
        if (op.letterSpacing != 0f) cs.setCharacterSpacing(0f)
    }

    private fun drawIcon(cs: PDPageContentStream, op: IconOp) {
        val scale = op.size / 32f
        val cx = op.cx
        val cy = op.cy
        fun px(x: Float) = cx + (x - 16f) * scale
        fun py(y: Float) = pdfY(cy + (y - 16f) * scale)

        setStroke(cs, op.color)
        cs.setLineWidth(1.7f * scale)
        cs.setLineCapStyle(1) // round
        cs.setLineJoinStyle(1) // round

        fun polyline(vararg points: Pair<Float, Float>, close: Boolean = false) {
            if (points.isEmpty()) return
            cs.moveTo(px(points[0].first), py(points[0].second))
            for (i in 1 until points.size) cs.lineTo(px(points[i].first), py(points[i].second))
            if (close) cs.closePath()
            cs.stroke()
        }

        when (op.kind) {
            com.trinityutility.announcements.layout.AnnouncementSectionKind.GENERAL -> {
                // Kościół: dach, wieża, drzwi, krzyż.
                polyline(8f to 27f, 24f to 27f)
                polyline(10f to 27f, 10f to 15f, 16f to 9f, 22f to 15f, 22f to 27f)
                polyline(7f to 15f, 16f to 5f, 25f to 15f)
                polyline(14f to 27f, 14f to 20f, 18f to 20f, 18f to 27f)
                polyline(16f to 5f, 16f to 2f)
                polyline(13f to 2f, 19f to 2f)
            }
            com.trinityutility.announcements.layout.AnnouncementSectionKind.EVENTS -> {
                // Kalendarz.
                polyline(7f to 7f, 25f to 7f, 27f to 9f, 27f to 25f, 25f to 27f, 7f to 27f, 5f to 25f, 5f to 9f, close = true)
                polyline(10f to 4f, 10f to 10f)
                polyline(22f to 4f, 22f to 10f)
                polyline(5f to 13f, 27f to 13f)
                polyline(10f to 18f, 14f to 18f)
                polyline(18f to 18f, 22f to 18f)
                polyline(10f to 23f, 14f to 23f)
                polyline(18f to 23f, 22f to 23f)
            }
            com.trinityutility.announcements.layout.AnnouncementSectionKind.INTENTIONS -> {
                // Świeca.
                polyline(16f to 3f, 16f to 11f)
                polyline(12f to 7f, 20f to 7f)
                polyline(9f to 13f, 23f to 13f, 21f to 21f, 11f to 21f, close = true)
                polyline(16f to 21f, 16f to 25f)
                polyline(11f to 29f, 21f to 29f)
            }
        }
    }
}
