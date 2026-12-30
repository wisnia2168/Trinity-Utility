package com.trinityutility.statistics.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trinityutility.core.theme.CarlitoFontFamily
import com.trinityutility.core.theme.ErrorCrimson
import com.trinityutility.statistics.data.StatisticsColumn
import com.trinityutility.statistics.data.StatisticsMonth
import com.trinityutility.statistics.domain.StatisticsCalendar
import com.trinityutility.statistics.pdf.StatisticsDocumentLayout

private const val MIN_FITTED_FONT_PT = 5f

/**
 * Interaktywny podgląd dokumentu „Statystyka” w aktualnym stanie: biała strona
 * w proporcjach `Statystyka.pdf`, tytuł z nazwą miesiąca, kolorowa tabela
 * z 21 wierszami danych i wierszem sumującym. Kliknięcie komórki danych
 * wywołuje [onCellClick]; rozmiar całej strony jest skalowany przez [scale].
 */
@Composable
fun StatisticsDocumentView(
    month: StatisticsMonth,
    scale: Float,
    highlightRow: Boolean = false,
    onCellClick: (rowIndex: Int, columnIndex: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val s = scale
    val pageW = (StatisticsDocumentLayout.PAGE_WIDTH * s).dp
    val pageH = (StatisticsDocumentLayout.PAGE_HEIGHT * s).dp
    val tableW = (StatisticsDocumentLayout.TABLE_WIDTH * s).dp
    val tableH = (StatisticsDocumentLayout.TABLE_HEIGHT * s).dp

    Box(modifier = modifier.size(pageW, pageH).background(Color.White)) {
        Text(
            text = "Frekwencja na nabożeństwach: ${StatisticsCalendar.monthYearTitle(month.year, month.month)}",
            modifier = Modifier
                .offset(
                    x = (StatisticsDocumentLayout.TITLE_X * s).dp,
                    y = (StatisticsDocumentLayout.TITLE_TOP_FROM_TOP * s).dp
                )
                .testTag("statistics_page_title"),
            color = Color.Black,
            fontFamily = CarlitoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (StatisticsDocumentLayout.TITLE_FONT_SIZE * s).sp,
            lineHeight = (StatisticsDocumentLayout.TITLE_FONT_SIZE * 1.15f * s).sp,
            maxLines = 1,
            softWrap = false
        )

        Box(
            modifier = Modifier
                .offset(
                    x = (StatisticsDocumentLayout.TABLE_LEFT * s).dp,
                    y = (StatisticsDocumentLayout.TABLE_TOP_FROM_TOP * s).dp
                )
                .size(tableW, tableH)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawTableBackgroundsAndGrid(month, s)
            }

            Column(modifier = Modifier.matchParentSize()) {
                // Wiersz nagłówków kolumn
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((StatisticsDocumentLayout.HEADER_HEIGHT * s).dp)
                ) {
                    StatisticsColumn.entries.forEach { column ->
                        Box(
                            modifier = Modifier
                                .width((column.widthPt * s).dp)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = column.title,
                                    color = Color.Black,
                                    fontFamily = CarlitoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = (StatisticsDocumentLayout.HEADER_FONT_SIZE * s).sp,
                                    lineHeight = (StatisticsDocumentLayout.HEADER_FONT_SIZE * 1.1f * s).sp,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                column.subtitle?.let { subtitle ->
                                    Text(
                                        text = subtitle,
                                        color = Color.Black,
                                        fontFamily = CarlitoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (StatisticsDocumentLayout.HEADER_SUBTITLE_FONT_SIZE * s).sp,
                                        lineHeight = (StatisticsDocumentLayout.HEADER_SUBTITLE_FONT_SIZE * 1.1f * s).sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }

                // 21 edytowalnych wierszy danych
                for (rowIndex in 0 until StatisticsMonth.DATA_ROW_COUNT) {
                    val entry = month.entry(rowIndex)
                    val rowHoverSource = remember(rowIndex, month.id) { MutableInteractionSource() }
                    val rowHovered by rowHoverSource.collectIsHoveredAsState()
                    val rowTint = if (highlightRow && rowHovered) {
                        ErrorCrimson.copy(alpha = 0.13f)
                    } else {
                        Color.Transparent
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((StatisticsDocumentLayout.ROW_HEIGHT * s).dp)
                            .hoverable(rowHoverSource)
                    ) {
                        StatisticsColumn.entries.forEach { column ->
                            val hoverSource = remember(rowIndex, column.index) { MutableInteractionSource() }
                            val hovered by hoverSource.collectIsHoveredAsState()
                            Box(
                                modifier = Modifier
                                    .width((column.widthPt * s).dp)
                                    .fillMaxHeight()
                                    .background(rowTint)
                                    .border(
                                        width = if (hovered) 2.dp else 0.dp,
                                        color = if (hovered) ErrorCrimson else Color.Transparent
                                    )
                                    .hoverable(hoverSource)
                                    .pointerHoverIcon(PointerIcon.Hand)
                                    .clickable { onCellClick(rowIndex, column.index) }
                                    .testTag("statistics_cell_${rowIndex}_${column.index}"),
                                contentAlignment = Alignment.Center
                            ) {
                                val text = column.displayText(entry)
                                if (text.isNotEmpty()) {
                                    Text(
                                        text = text,
                                        modifier = Modifier.padding(horizontal = (2f * s).dp),
                                        color = Color.Black,
                                        fontFamily = CarlitoFontFamily,
                                        fontSize = (StatisticsDocumentLayout.CELL_FONT_SIZE * s).sp,
                                        lineHeight = (StatisticsDocumentLayout.CELL_FONT_SIZE * 1.15f * s).sp,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center,
                                        autoSize = TextAutoSize.StepBased(
                                            minFontSize = (MIN_FITTED_FONT_PT * s).sp,
                                            maxFontSize = (StatisticsDocumentLayout.CELL_FONT_SIZE * s).sp,
                                            stepSize = (0.25f * s).sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                // Wiersz podsumowania: scalone pierwsze 3 kolumny + sumy kolumn kolorowych
                val mergedWidth = StatisticsColumn.DATA.widthPt +
                    StatisticsColumn.NAME.widthPt +
                    StatisticsColumn.TIME.widthPt
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((StatisticsDocumentLayout.ROW_HEIGHT * s).dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width((mergedWidth * s).dp)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = StatisticsDocumentLayout.SUMMARY_LABEL,
                            color = Color.Black,
                            fontFamily = CarlitoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = (StatisticsDocumentLayout.SUMMARY_FONT_SIZE * s).sp,
                            lineHeight = (StatisticsDocumentLayout.SUMMARY_FONT_SIZE * 1.15f * s).sp,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    StatisticsColumn.numericColumns.forEach { column ->
                        val hoverSource = remember(column.index) { MutableInteractionSource() }
                        val hovered by hoverSource.collectIsHoveredAsState()
                        Box(
                            modifier = Modifier
                                .width((column.widthPt * s).dp)
                                .fillMaxHeight()
                                .border(
                                    width = if (hovered) 2.dp else 0.dp,
                                    color = if (hovered) ErrorCrimson else Color.Transparent
                                )
                                .hoverable(hoverSource)
                                .testTag("statistics_sum_cell_${column.index}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = month.sum(column).toString(),
                                modifier = Modifier.testTag("statistics_sum_text_${column.index}"),
                                color = Color.Black,
                                fontFamily = CarlitoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = (StatisticsDocumentLayout.CELL_FONT_SIZE * s).sp,
                                lineHeight = (StatisticsDocumentLayout.CELL_FONT_SIZE * 1.15f * s).sp,
                                maxLines = 1,
                                softWrap = false,
                                autoSize = TextAutoSize.StepBased(
                                    minFontSize = (MIN_FITTED_FONT_PT * s).sp,
                                    maxFontSize = (StatisticsDocumentLayout.CELL_FONT_SIZE * s).sp,
                                    stepSize = (0.25f * s).sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawTableBackgroundsAndGrid(month: StatisticsMonth, scale: Float) {
    val sx = size.width / StatisticsDocumentLayout.TABLE_WIDTH
    val sy = size.height / StatisticsDocumentLayout.TABLE_HEIGHT
    val headerHeight = StatisticsDocumentLayout.HEADER_HEIGHT
    val rowHeight = StatisticsDocumentLayout.ROW_HEIGHT

    fun x(boundaryIndex: Int): Float =
        (StatisticsDocumentLayout.COLUMN_BOUNDARIES[boundaryIndex] - StatisticsDocumentLayout.TABLE_LEFT) * sx

    // Kolorowe tła nagłówków
    for (column in StatisticsColumn.entries) {
        val group = column.group ?: continue
        drawRect(
            color = Color(group.headerColorHex),
            topLeft = Offset(x(column.index), 0f),
            size = Size(column.widthPt * sx, headerHeight * sy)
        )
    }

    // Jasne tła kolumn kolorowych dla 21 wierszy danych i wiersza podsumowania
    for (row in 0..StatisticsMonth.DATA_ROW_COUNT) {
        val top = (headerHeight + row * rowHeight) * sy
        for (column in StatisticsColumn.numericColumns) {
            val group = column.group ?: continue
            drawRect(
                color = Color(group.cellColorHex),
                topLeft = Offset(x(column.index), top),
                size = Size(column.widthPt * sx, rowHeight * sy)
            )
        }
    }

    val lineColor = Color.Black
    val strokeWidth = (StatisticsDocumentLayout.BORDER_WIDTH * scale * density).coerceAtLeast(1f)

    // Linie poziome: góra tabeli + dół nagłówka + każdy wiersz (dane i podsumowanie)
    drawLine(lineColor, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = strokeWidth)
    for (row in 0..(StatisticsMonth.DATA_ROW_COUNT + 1)) {
        val y = (headerHeight + row * rowHeight) * sy
        drawLine(lineColor, Offset(0f, y), Offset(size.width, y), strokeWidth = strokeWidth)
    }

    // Linie pionowe: w wierszu podsumowania pierwsze trzy kolumny są scalone
    val summaryTopY = (headerHeight + StatisticsMonth.DATA_ROW_COUNT * rowHeight) * sy
    for (i in StatisticsDocumentLayout.COLUMN_BOUNDARIES.indices) {
        val endY = if (i == 1 || i == 2) summaryTopY else size.height
        drawLine(lineColor, Offset(x(i), 0f), Offset(x(i), endY), strokeWidth = strokeWidth)
    }
}
