package com.trinityutility.plan.pdf

import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.DocumentBlockEntity
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.PlanFontStyle
import com.trinityutility.plan.data.PlanWithDetails
import com.trinityutility.plan.data.TemplateGrid
import com.trinityutility.plan.domain.PolishCalendar
import org.apache.pdfbox.Loader
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.apache.pdfbox.util.Matrix
import java.io.File

data class PdfFitReport(
    val pageCount: Int,
    val fitsWithinMaxPages: Boolean,
    val usedCompactScale: Boolean,
    val droppedItemsCount: Int,
    val lastPageUsedRatio: Float
)

data class PdfGenerationResult(
    val file: File,
    val fitReport: PdfFitReport
)

/**
 * Generator planu miesiąca A4 w PDFBox – port androidowego PlanPdfGenerator
 * (Canvas + StaticLayout + PdfDocument) z zachowaniem układu, kolumn, rozmiarów
 * czcionek i skalowania kompaktowego.
 */
object PlanPdfGenerator {
    const val A4_WIDTH = 595
    const val A4_HEIGHT = 842
    const val MAX_PAGES = 4

    // Exact margins & column layout matching Template2.pdf (595 x 842 pts):
    // Date (82pt) keeps "poniedziałek" on one line across League Spartan, Lato & Futura PT,
    // while keeping Hours/Clergy at 171pt so full clergy names stay on one line.
    const val MARGIN_X = 57f
    const val CONTENT_WIDTH = 481f // 57..538
    const val CONTENT_TOP_PAGE_1 = 104f
    const val CONTENT_TOP_OTHER = 96f
    const val CONTENT_BOTTOM_REGULAR = 804f
    const val CONTENT_BOTTOM_PAGE_4 = 678f // above Template.pdf page 4 footer rule at y=688

    const val DATE_COL_WIDTH = 82f
    const val COL_GAP_1 = 8f
    const val TITLE_COL_X = MARGIN_X + DATE_COL_WIDTH + COL_GAP_1 // 147f
    const val TITLE_COL_WIDTH = 212f
    const val COL_GAP_2 = 8f
    const val SLOTS_COL_X = TITLE_COL_X + TITLE_COL_WIDTH + COL_GAP_2 // 367f
    const val SLOTS_COL_WIDTH = (MARGIN_X + CONTENT_WIDTH) - SLOTS_COL_X // 171f

    const val SLOT_TIME_COL_WIDTH = 39f
    const val SLOT_TIME_GAP = 5f
    const val SLOT_DETAILS_COL_WIDTH = SLOTS_COL_WIDTH - SLOT_TIME_COL_WIDTH - SLOT_TIME_GAP // 127f

    // Exact user-specified typography sizes (in A4 points)
    const val FONT_SIZE_MONTH_TITLE = 26f
    const val FONT_SIZE_SERVICE_DATE = 21f
    const val FONT_SIZE_HEADER = 18f
    const val FONT_SIZE_HEADER_SUBTITLE = 12f
    const val FONT_SIZE_CLERGY = 12f
    const val FONT_SIZE_NOTE = 12f
    const val FONT_SIZE_BODY = 14f

    private val COLOR_INK = PdfColor(24, 24, 24)
    private val COLOR_MUTED = PdfColor(85, 82, 78)
    private val COLOR_RULE_LIGHT = PdfColor(160, 160, 160)
    private val COLOR_WHITE = PdfColor(255, 255, 255)
    private val COLOR_TEMPLATE_BADGE = PdfColor(112, 83, 52) // #705334 from Template.pdf

    private class FontBundle(
        val medium: PdfFontFace,
        val bold: PdfFontFace
    )

    // ---------------------------------------------------------------------
    // Niskopoziomowy rysownik na stronie PDF (współrzędne Y liczone od góry).
    // ---------------------------------------------------------------------
    private class PdfCanvas(private val cs: PDPageContentStream) {

        fun save() = cs.saveGraphicsState()
        fun restore() = cs.restoreGraphicsState()

        fun beginYScaled(anchorTop: Float, scaleY: Float) {
            save()
            if (scaleY != 1f) {
                val anchor = anchorTop * (1f - scaleY)
                val pageHeight = A4_HEIGHT.toFloat()
                cs.transform(Matrix.getTranslateInstance(0f, pageHeight - anchor - scaleY * pageHeight))
                cs.transform(Matrix.getScaleInstance(1f, scaleY))
            }
        }

        fun fillRect(x: Float, top: Float, w: Float, h: Float, color: PdfColor) {
            cs.setNonStrokingColor(color.r / 255f, color.g / 255f, color.b / 255f)
            cs.addRect(x, A4_HEIGHT - top - h, w, h)
            cs.fill()
        }

        fun line(x1: Float, y1Top: Float, x2: Float, y2Top: Float, color: PdfColor, width: Float) {
            cs.setStrokingColor(color.r / 255f, color.g / 255f, color.b / 255f)
            cs.setLineWidth(width)
            cs.moveTo(x1, A4_HEIGHT - y1Top)
            cs.lineTo(x2, A4_HEIGHT - y2Top)
            cs.stroke()
        }

        fun drawLayout(layout: PdfTextLayout, x: Float, topY: Float) {
            for (line in layout.lines) {
                for (seg in line.segments) {
                    if (seg.text.isEmpty()) continue
                    drawTextLineRaw(
                        text = seg.text,
                        face = seg.face,
                        size = seg.size,
                        color = seg.color,
                        x = x + line.xOffset + seg.xOffset,
                        baselineTopY = topY + line.baselineY,
                        letterSpacing = 0f
                    )
                }
            }
        }

        fun drawTextLine(
            text: String,
            face: PdfFontFace,
            size: Float,
            color: PdfColor,
            x: Float,
            baselineTopY: Float,
            letterSpacing: Float = 0f
        ) {
            drawTextLineRaw(text, face, size, color, x, baselineTopY, letterSpacing)
        }

        private fun drawTextLineRaw(
            text: String,
            face: PdfFontFace,
            size: Float,
            color: PdfColor,
            x: Float,
            baselineTopY: Float,
            letterSpacing: Float
        ) {
            if (text.isEmpty()) return
            cs.setNonStrokingColor(color.r / 255f, color.g / 255f, color.b / 255f)
            cs.beginText()
            if (letterSpacing != 0f) cs.setCharacterSpacing(letterSpacing)
            cs.setFont(face.font, size)
            cs.newLineAtOffset(x, A4_HEIGHT - baselineTopY)
            cs.showText(text)
            cs.endText()
            if (letterSpacing != 0f) cs.setCharacterSpacing(0f)
        }
    }

    // ---------------------------------------------------------------------
    // Czcionki
    // ---------------------------------------------------------------------
    private fun openResource(path: String): java.io.InputStream {
        return Thread.currentThread().contextClassLoader?.getResourceAsStream(path)
            ?: PlanPdfGenerator::class.java.classLoader?.getResourceAsStream(path)
            ?: error("Brak zasobu czcionki: $path")
    }

    private fun loadFonts(document: PDDocument, fontStyle: PlanFontStyle): FontBundle {
        val (regularRes, boldRes) = when (fontStyle) {
            PlanFontStyle.LEAGUE_SPARTAN -> "fonts/league_spartan_medium.ttf" to "fonts/league_spartan_bold.ttf"
            PlanFontStyle.LATO -> "fonts/lato.ttf" to "fonts/lato_black.ttf"
            PlanFontStyle.FUTURA_PT -> "fonts/futura_pt_medium.ttf" to "fonts/futura_pt_bold.ttf"
        }
        val medium = openResource(regularRes).use { PDType0Font.load(document, it, true) }
        val bold = openResource(boldRes).use { PDType0Font.load(document, it, true) }
        return FontBundle(medium = PdfFontFace(medium), bold = PdfFontFace(bold))
    }

    fun analyzeFit(
        planWithDetails: PlanWithDetails,
        settings: ParishSettingsEntity
    ): PdfFitReport {
        val lastPageIndex = (planWithDetails.blocks.maxOfOrNull { it.pageIndex } ?: 0).coerceIn(0, MAX_PAGES - 1)
        val pageCount = lastPageIndex + 1
        val lastPageSlots = TemplateGrid.slotCountForPage(lastPageIndex)
        val lastPageFilled = planWithDetails.blocks
            .filter { it.pageIndex == lastPageIndex }
            .map { it.slotIndex }
            .distinct()
            .size
        return PdfFitReport(
            pageCount = pageCount,
            fitsWithinMaxPages = true,
            usedCompactScale = planWithDetails.plan.compactMode,
            droppedItemsCount = 0,
            lastPageUsedRatio = (lastPageFilled.toFloat() / lastPageSlots.toFloat()).coerceIn(0f, 1f)
        )
    }

    fun generatePdf(
        planWithDetails: PlanWithDetails,
        settings: ParishSettingsEntity,
        outputFile: File
    ): PdfGenerationResult {
        val document = PDDocument()
        val templateDocument = Loader.loadPDF(TemplateAssetLoader.templateBytes())
        try {
            val fonts = loadFonts(document, settings.resolvedFontStyle())
            val lastPopulatedPage = (planWithDetails.blocks.maxOfOrNull { it.pageIndex } ?: 0).coerceIn(0, MAX_PAGES - 1)
            val totalPages = lastPopulatedPage + 1

            // Import vectorowych stron szablonu Template2.pdf.
            for (pageIndex in 0 until totalPages) {
                document.importPage(templateDocument.getPage(pageIndex))
            }

            for (pageIndex in 0 until totalPages) {
                val page = document.getPage(pageIndex)
                PDPageContentStream(
                    document,
                    page,
                    PDPageContentStream.AppendMode.APPEND,
                    true,
                    true
                ).use { cs ->
                    val canvas = PdfCanvas(cs)

                    // 1. Strony szablonu są już w dokumencie (import). 2. Na stronach 2..4
                    //    podmieniamy plakietkę miesiąca w prawym górnym narożniku.
                    if (pageIndex > 0) {
                        drawDynamicHeaderMonthBadge(
                            canvas = canvas,
                            year = planWithDetails.plan.year,
                            month = planWithDetails.plan.month,
                            fonts = fonts
                        )
                    }

                    // 3. Treść użytkownika z zachowaniem oryginalnych rozmiarów czcionek.
                    var cursorY = if (pageIndex == 0) CONTENT_TOP_PAGE_1 else CONTENT_TOP_OTHER
                    if (pageIndex == 0) {
                        cursorY += drawHero(canvas, planWithDetails, fonts, cursorY)
                    }

                    val maxY = if (pageIndex == 3) CONTENT_BOTTOM_PAGE_4 else CONTENT_BOTTOM_REGULAR
                    val pageBlocks = planWithDetails.blocks
                        .filter { it.pageIndex == pageIndex }
                        .sortedWith(
                            compareBy<DocumentBlockEntity> { it.slotIndex }
                                .thenBy { it.subSlotIndex }
                                .thenBy { it.id }
                        )

                    val availableHeight = (maxY - cursorY).coerceAtLeast(100f)
                    val compact = planWithDetails.plan.compactMode ||
                        estimatePageBlocksHeight(pageBlocks, planWithDetails, fonts, compact = false) > availableHeight

                    val totalEstimated = estimatePageBlocksHeight(pageBlocks, planWithDetails, fonts, compact)
                    val scaleY = if (totalEstimated > availableHeight && totalEstimated > 0f) {
                        (availableHeight / totalEstimated).coerceAtLeast(0.60f)
                    } else {
                        1f
                    }

                    canvas.beginYScaled(cursorY, scaleY)

                    var prevSlot = -1
                    pageBlocks.forEachIndexed { idx, block ->
                        if (prevSlot >= 0 && block.slotIndex - prevSlot > 1) {
                            val skipped = (block.slotIndex - prevSlot - 1).coerceAtMost(2)
                            cursorY += skipped * (if (compact) 5f else 9f)
                        }

                        val nextBlock = pageBlocks.getOrNull(idx + 1)
                        val isLastServiceInGroup = block.kind() == BlockKind.SERVICE &&
                            (nextBlock == null || nextBlock.kind() != BlockKind.SERVICE || nextBlock.slotIndex != block.slotIndex + 1)

                        cursorY += drawDocumentBlock(
                            canvas = canvas,
                            block = block,
                            year = planWithDetails.plan.year,
                            month = planWithDetails.plan.month,
                            isLastServiceInGroup = isLastServiceInGroup,
                            fonts = fonts,
                            compact = compact,
                            topY = cursorY
                        )
                        prevSlot = block.slotIndex
                    }
                    canvas.restore()
                }
            }

            outputFile.parentFile?.mkdirs()
            document.save(outputFile)
        } finally {
            runCatching { templateDocument.close() }
            runCatching { document.close() }
        }

        val report = analyzeFit(planWithDetails, settings)
        return PdfGenerationResult(file = outputFile, fitReport = report)
    }

    private fun drawDynamicHeaderMonthBadge(
        canvas: PdfCanvas,
        year: Int,
        month: Int,
        fonts: FontBundle
    ) {
        canvas.fillRect(
            TemplateAssetLoader.BADGE_PATCH_LEFT_PT,
            TemplateAssetLoader.BADGE_PATCH_TOP_PT,
            TemplateAssetLoader.BADGE_PATCH_RIGHT_PT - TemplateAssetLoader.BADGE_PATCH_LEFT_PT,
            TemplateAssetLoader.BADGE_PATCH_BOTTOM_PT - TemplateAssetLoader.BADGE_PATCH_TOP_PT,
            COLOR_WHITE
        )

        val text = PolishCalendar.monthYearHeaderUpper(year, month)
        val size = 10.2f
        val letterSpacing = 0.08f * size
        val width = fonts.medium.width(text, size) +
            letterSpacing * (text.length - 1).coerceAtLeast(0)
        canvas.drawTextLine(
            text = text,
            face = fonts.medium,
            size = size,
            color = COLOR_TEMPLATE_BADGE,
            x = TemplateAssetLoader.BADGE_RIGHT_X_PT - width,
            baselineTopY = TemplateAssetLoader.BADGE_BASELINE_Y_PT,
            letterSpacing = letterSpacing
        )
    }

    private fun drawHero(
        canvas: PdfCanvas?,
        planWithDetails: PlanWithDetails,
        fonts: FontBundle,
        topY: Float
    ): Float {
        val plan = planWithDetails.plan
        val monthTitle = PolishCalendar.monthYearTitle(plan.year, plan.month)
        val titleWidth = A4_WIDTH - MARGIN_X - TITLE_COL_X
        val titleLayout = StyledText()
            .append(monthTitle, fonts.bold, FONT_SIZE_MONTH_TITLE, COLOR_INK)
            .build(titleWidth, PdfAlign.LEFT)

        if (canvas != null) {
            canvas.drawLayout(titleLayout, TITLE_COL_X, topY)
        }
        var used = titleLayout.height + 8f

        if (plan.quoteText.isNotBlank()) {
            val quoteWidth = A4_WIDTH - MARGIN_X - TITLE_COL_X
            val quoteText = plan.quoteText.trim()
            val quoteLayout = StyledText()
                .append(quoteText, fonts.medium, FONT_SIZE_BODY, COLOR_INK)
                .build(
                    maxWidth = quoteWidth,
                    align = PdfAlign.RIGHT,
                    lineSpacingAdd = 1.5f,
                    lineSpacingMult = 1.03f
                )
            if (canvas != null) {
                canvas.drawLayout(quoteLayout, A4_WIDTH - MARGIN_X - quoteWidth, topY + used)
            }
            used += quoteLayout.height + 4f

            if (plan.quoteReference.isNotBlank()) {
                val ref = plan.quoteReference.trim()
                val refLayout = StyledText()
                    .append(ref, fonts.medium, FONT_SIZE_BODY, COLOR_INK)
                    .build(quoteWidth, PdfAlign.RIGHT)
                if (canvas != null) {
                    canvas.drawLayout(refLayout, A4_WIDTH - MARGIN_X - quoteWidth, topY + used)
                }
                used += refLayout.height + 10f
            } else {
                used += 6f
            }
        } else {
            used += 6f
        }

        return used
    }

    private fun estimatePageBlocksHeight(
        blocks: List<DocumentBlockEntity>,
        planWithDetails: PlanWithDetails,
        fonts: FontBundle,
        compact: Boolean
    ): Float {
        var total = 0f
        var prevSlot = -1
        blocks.forEachIndexed { idx, block ->
            if (prevSlot >= 0 && block.slotIndex - prevSlot > 1) {
                val skipped = (block.slotIndex - prevSlot - 1).coerceAtMost(2)
                total += skipped * (if (compact) 5f else 9f)
            }
            val nextBlock = blocks.getOrNull(idx + 1)
            val isLastService = block.kind() == BlockKind.SERVICE &&
                (nextBlock == null || nextBlock.kind() != BlockKind.SERVICE || nextBlock.slotIndex != block.slotIndex + 1)
            total += measureBlockHeight(
                block = block,
                year = planWithDetails.plan.year,
                month = planWithDetails.plan.month,
                isLastServiceInGroup = isLastService,
                fonts = fonts,
                compact = compact
            )
            prevSlot = block.slotIndex
        }
        return total
    }

    private fun measureBlockHeight(
        block: DocumentBlockEntity,
        year: Int,
        month: Int,
        isLastServiceInGroup: Boolean,
        fonts: FontBundle,
        compact: Boolean
    ): Float {
        return drawDocumentBlock(
            canvas = null,
            block = block,
            year = year,
            month = month,
            isLastServiceInGroup = isLastServiceInGroup,
            fonts = fonts,
            compact = compact,
            topY = 0f
        )
    }

    private fun drawDocumentBlock(
        canvas: PdfCanvas?,
        block: DocumentBlockEntity,
        year: Int,
        month: Int,
        isLastServiceInGroup: Boolean,
        fonts: FontBundle,
        compact: Boolean,
        topY: Float
    ): Float {
        return when (block.kind()) {
            BlockKind.HEADER_CHURCH -> {
                val tLayout = StyledText()
                    .append(block.title, fonts.bold, FONT_SIZE_HEADER, COLOR_INK)
                    .build(CONTENT_WIDTH, PdfAlign.CENTER)
                val aLayout = if (block.subtitle.isNotBlank()) {
                    StyledText()
                        .append(block.subtitle, fonts.medium, FONT_SIZE_HEADER_SUBTITLE, COLOR_MUTED)
                        .build(CONTENT_WIDTH, PdfAlign.CENTER)
                } else null

                if (canvas != null) {
                    canvas.drawLayout(tLayout, MARGIN_X, topY)
                    aLayout?.let { canvas.drawLayout(it, MARGIN_X, topY + tLayout.height + 1f) }
                }
                tLayout.height + (aLayout?.height?.plus(1f) ?: 0f) + (if (compact) 4f else 6f)
            }

            BlockKind.HEADER_CONCERTS, BlockKind.HEADER_MEETINGS -> {
                val hLayout = StyledText()
                    .append(block.title, fonts.bold, FONT_SIZE_HEADER, COLOR_INK)
                    .build(CONTENT_WIDTH, PdfAlign.LEFT)
                val sLayout = if (block.subtitle.isNotBlank()) {
                    StyledText()
                        .append(block.subtitle, fonts.medium, FONT_SIZE_HEADER_SUBTITLE, COLOR_MUTED)
                        .build(CONTENT_WIDTH, PdfAlign.LEFT)
                } else null

                if (canvas != null) {
                    canvas.drawLayout(hLayout, MARGIN_X, topY)
                    sLayout?.let { canvas.drawLayout(it, MARGIN_X, topY + hLayout.height + 1f) }
                }
                hLayout.height + (sLayout?.height?.plus(1f) ?: 0f) + (if (compact) 4f else 6f)
            }

            BlockKind.SERVICE -> {
                val dateStr = PolishCalendar.formatShortDate(block.dayOfMonth, month)
                val dowStr = PolishCalendar.dayOfWeekPolish(year, month, block.dayOfMonth)
                val dLayout = StyledText()
                    .append(dateStr, fonts.bold, FONT_SIZE_SERVICE_DATE, COLOR_INK)
                    .build(DATE_COL_WIDTH, PdfAlign.LEFT)
                val wLayout = StyledText()
                    .append(dowStr, fonts.medium, FONT_SIZE_BODY, COLOR_MUTED)
                    .build(DATE_COL_WIDTH, PdfAlign.LEFT)

                val titleFull = buildString {
                    append(block.title.trim())
                    if (block.subtitle.isNotBlank()) {
                        append("\n")
                        append(block.subtitle.trim())
                    }
                }
                val tLayout = StyledText()
                    .append(titleFull, fonts.medium, FONT_SIZE_BODY, COLOR_INK)
                    .build(
                        maxWidth = TITLE_COL_WIDTH,
                        align = PdfAlign.LEFT,
                        lineSpacingAdd = 1.2f,
                        lineSpacingMult = 1.02f
                    )

                val emptySlotsLayout = if (block.slots().isEmpty()) {
                    StyledText()
                        .append("—", fonts.medium, FONT_SIZE_BODY, COLOR_INK)
                        .build(SLOTS_COL_WIDTH, PdfAlign.LEFT)
                } else null

                data class SlotRowLayout(
                    val timeLayout: PdfTextLayout?,
                    val detailsLayout: PdfTextLayout?,
                    val detailsOffsetY: Float,
                    val rowHeight: Float
                )

                val slotRowGap = if (compact) 1.5f else 2.5f
                val slotRows = block.slots().map { slot ->
                    val timeText = slot.time.trim()
                    val tSlotLayout = if (timeText.isNotEmpty()) {
                        StyledText()
                            .append(timeText, fonts.bold, FONT_SIZE_BODY, COLOR_INK)
                            .build(SLOT_TIME_COL_WIDTH, PdfAlign.LEFT)
                    } else null

                    val detailsBuilder = StyledText()
                    val pastorLines = slot.pastorsLines()
                    pastorLines.forEachIndexed { pIdx, pastor ->
                        if (pIdx > 0) detailsBuilder.appendNewline(fonts.medium, FONT_SIZE_CLERGY, COLOR_INK)
                        detailsBuilder.append(pastor, fonts.medium, FONT_SIZE_CLERGY, COLOR_INK)
                    }
                    if (slot.note.isNotBlank()) {
                        if (detailsBuilder.isNotEmpty()) {
                            detailsBuilder.appendNewline(fonts.medium, FONT_SIZE_CLERGY, COLOR_INK)
                        }
                        detailsBuilder.append(slot.note.trim(), fonts.medium, FONT_SIZE_NOTE, COLOR_INK)
                    }

                    val dSlotLayout = if (detailsBuilder.isNotEmpty()) {
                        detailsBuilder.build(
                            maxWidth = SLOT_DETAILS_COL_WIDTH,
                            align = PdfAlign.LEFT,
                            lineSpacingAdd = 1.0f,
                            lineSpacingMult = 1.02f,
                            default = StyledChunk("", fonts.medium, FONT_SIZE_BODY, COLOR_INK)
                        )
                    } else null

                    val offset = if (tSlotLayout != null && dSlotLayout != null) 1.2f else 0f
                    val rowH = maxOf(
                        tSlotLayout?.height ?: 0f,
                        (dSlotLayout?.height ?: 0f) + offset
                    )
                    SlotRowLayout(tSlotLayout, dSlotLayout, offset, rowH)
                }

                val slotsTotalHeight = if (emptySlotsLayout != null) {
                    emptySlotsLayout.height
                } else {
                    slotRows.sumOf { it.rowHeight.toDouble() }.toFloat() +
                        ((slotRows.size - 1).coerceAtLeast(0) * slotRowGap)
                }

                val padTop = if (compact) 2.5f else 4f
                val padBottom = if (compact) 2.5f else 4.5f
                val dateColH = dLayout.height + wLayout.height + 1f
                val contentH = maxOf(dateColH, tLayout.height, slotsTotalHeight)
                val extraAfterGroup = if (isLastServiceInGroup) (if (compact) 5f else 8f) else 0f

                if (canvas != null) {
                    canvas.line(MARGIN_X, topY + 1.5f, MARGIN_X + DATE_COL_WIDTH, topY + 1.5f, COLOR_INK, 3.5f)
                    canvas.line(TITLE_COL_X, topY + 1.5f, MARGIN_X + CONTENT_WIDTH, topY + 1.5f, COLOR_RULE_LIGHT, 0.8f)

                    val contentY = topY + padTop
                    canvas.drawLayout(dLayout, MARGIN_X, contentY)
                    canvas.drawLayout(wLayout, MARGIN_X, contentY + dLayout.height + 1f)

                    canvas.drawLayout(tLayout, TITLE_COL_X, contentY)

                    if (emptySlotsLayout != null) {
                        canvas.drawLayout(emptySlotsLayout, SLOTS_COL_X, contentY)
                    } else {
                        var slotY = contentY
                        slotRows.forEachIndexed { idx, row ->
                            row.timeLayout?.let { canvas.drawLayout(it, SLOTS_COL_X, slotY) }
                            row.detailsLayout?.let {
                                canvas.drawLayout(
                                    it,
                                    SLOTS_COL_X + SLOT_TIME_COL_WIDTH + SLOT_TIME_GAP,
                                    slotY + row.detailsOffsetY
                                )
                            }
                            slotY += row.rowHeight + if (idx < slotRows.lastIndex) slotRowGap else 0f
                        }
                    }

                    if (isLastServiceInGroup) {
                        val bottomY = contentY + contentH + padBottom
                        canvas.line(MARGIN_X, bottomY, MARGIN_X + DATE_COL_WIDTH, bottomY, COLOR_INK, 3.5f)
                        canvas.line(TITLE_COL_X, bottomY, MARGIN_X + CONTENT_WIDTH, bottomY, COLOR_RULE_LIGHT, 0.8f)
                    }
                }

                padTop + contentH + padBottom + extraAfterGroup
            }

            BlockKind.EVENT -> {
                val prefix = PolishCalendar.formatEventDatePrefix(year, month, block.dayOfMonth, block.timeText)
                val sb = StyledText().append(prefix, fonts.bold, FONT_SIZE_BODY, COLOR_INK)
                if (block.title.isNotBlank()) {
                    sb.append(" — " + block.title.trim(), fonts.medium, FONT_SIZE_BODY, COLOR_INK)
                }
                val mainLayout = sb.build(
                    maxWidth = CONTENT_WIDTH,
                    align = PdfAlign.LEFT,
                    lineSpacingAdd = 0.8f,
                    lineSpacingMult = 1.0f
                )
                val venueLayout = if (block.subtitle.isNotBlank()) {
                    StyledText()
                        .append(block.subtitle.trim(), fonts.medium, FONT_SIZE_BODY, COLOR_MUTED)
                        .build(
                            maxWidth = CONTENT_WIDTH,
                            align = PdfAlign.LEFT,
                            lineSpacingAdd = 0.6f,
                            lineSpacingMult = 1.0f
                        )
                } else null

                if (canvas != null) {
                    canvas.drawLayout(mainLayout, MARGIN_X, topY)
                    venueLayout?.let { canvas.drawLayout(it, MARGIN_X, topY + mainLayout.height + 1f) }
                }

                mainLayout.height + (venueLayout?.height?.plus(0.5f) ?: 0f) + (if (compact) 1.5f else 2.5f)
            }
        }
    }
}
