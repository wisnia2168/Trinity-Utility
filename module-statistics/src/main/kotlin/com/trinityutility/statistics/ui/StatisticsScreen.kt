package com.trinityutility.statistics.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.core.theme.ErrorCrimson
import com.trinityutility.statistics.data.StatisticsColumn
import com.trinityutility.statistics.data.StatisticsEntry
import com.trinityutility.statistics.domain.StatisticsCalendar
import com.trinityutility.statistics.pdf.StatisticsDocumentLayout
import com.trinityutility.statistics.pdf.StatisticsPdfGenerator
import kotlinx.coroutines.launch

private data class CellEditorTarget(
    val monthId: Long,
    val year: Int,
    val month: Int,
    val rowIndex: Int,
    val column: StatisticsColumn
)

/**
 * Główny ekran modułu „Statystyka”: pasek z przyciskami „Nowy miesiąc” i „Eksportuj”,
 * interaktywny podgląd tabeli wybranego miesiąca (z czerwonym „X” w prawym górnym rogu),
 * strzałki nawigacji między miesiącami oraz dialogi edycji pól.
 */
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel,
    modifier: Modifier = Modifier
) {
    val months by viewModel.months.collectAsState()
    val selectedId by viewModel.selectedMonthId.collectAsState()
    val selectedMonth = months.firstOrNull { it.id == selectedId }
    val selectedIndex = months.indexOfFirst { it.id == selectedId }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showAddDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var editorTarget by remember { mutableStateOf<CellEditorTarget?>(null) }
    var highlightRow by remember { mutableStateOf(false) }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun exportSelectedMonth() {
        val month = selectedMonth ?: return
        val target = DesktopPlatform.saveFile(
            title = "Eksportuj statystykę do PDF",
            suggestedName = StatisticsPdfGenerator.suggestedFileName(month.year, month.month),
            extension = "pdf"
        ) ?: return
        try {
            StatisticsPdfGenerator.generate(month, target)
            showMessage("Wyeksportowano tabelę do pliku PDF: ${target.name}")
        } catch (_: Exception) {
            showMessage("Nie udało się wyeksportować pliku PDF.")
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Górny pasek modułu: „Nowy miesiąc” i „Eksportuj”
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                shadowElevation = 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = { showAddDialog = true },
                            modifier = Modifier.testTag("statistics_new_month_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Nowy miesiąc")
                        }
                        OutlinedButton(
                            onClick = { exportSelectedMonth() },
                            enabled = selectedMonth != null,
                            modifier = Modifier.testTag("statistics_export_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Eksportuj")
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp)
                    ) {
                        if (selectedMonth != null) {
                            Text(
                                text = "Tabela ${selectedIndex + 1} z ${months.size} • " +
                                    StatisticsCalendar.monthYearTitle(selectedMonth.year, selectedMonth.month),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("statistics_current_month_label")
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Podświetlenie rzędu",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("statistics_row_highlight_label")
                            )
                            Spacer(Modifier.width(8.dp))
                            Switch(
                                checked = highlightRow,
                                onCheckedChange = { highlightRow = it },
                                modifier = Modifier.testTag("statistics_row_highlight_switch")
                            )
                        }
                    }
                }
            }
            HorizontalDivider()

            if (selectedMonth == null) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .padding(32.dp)
                            .widthIn(max = 480.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Box(modifier = Modifier.padding(18.dp)) {
                                Icon(
                                    imageVector = Icons.Outlined.TableChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }
                        Text(
                            text = "Brak tabel statystycznych",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Kliknij „Nowy miesiąc”, aby dodać pierwszą tabelę. " +
                                "Klikaj pola tabeli, aby wpisać datę, nazwę, godzinę i liczby uczestników — " +
                                "ostatni wiersz automatycznie sumuje kolumny Trójca, Tabita i Włochy.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // Podgląd dokumentu w aktualnym stanie (skalowany do dostępnego obszaru)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val availableWidth = maxWidth.value
                    val availableHeight = maxHeight.value
                    val scale = minOf(
                        availableWidth / StatisticsDocumentLayout.PAGE_WIDTH,
                        availableHeight / StatisticsDocumentLayout.PAGE_HEIGHT
                    ).coerceAtLeast(0.05f)
                    val pageWidth = (StatisticsDocumentLayout.PAGE_WIDTH * scale).dp
                    val pageHeight = (StatisticsDocumentLayout.PAGE_HEIGHT * scale).dp

                    Box(
                        modifier = Modifier
                            .size(pageWidth, pageHeight)
                            .shadow(elevation = 10.dp, shape = RoundedCornerShape(3.dp), clip = false)
                            .background(Color.White, RoundedCornerShape(3.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(3.dp))
                    ) {
                        StatisticsDocumentView(
                            month = selectedMonth,
                            scale = scale,
                            highlightRow = highlightRow,
                            onCellClick = { rowIndex, columnIndex ->
                                editorTarget = CellEditorTarget(
                                    monthId = selectedMonth.id,
                                    year = selectedMonth.year,
                                    month = selectedMonth.month,
                                    rowIndex = rowIndex,
                                    column = StatisticsColumn.entries[columnIndex]
                                )
                            }
                        )

                        // Mały czerwony przycisk „X” w kwadracie z zaokrąglonymi rogami
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(8.dp)
                                .size(34.dp)
                                .clip(RoundedCornerShape(7.dp))
                                .background(ErrorCrimson)
                                .clickable { showDeleteDialog = true }
                                .testTag("statistics_delete_month_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Usuń tabelę miesiąca",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Strzałki lewo/prawo pod podglądem dokumentu
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { viewModel.selectPrevious() },
                                enabled = selectedIndex > 0,
                                modifier = Modifier.testTag("statistics_prev_month_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Poprzednia tabela miesiąca"
                                )
                            }
                            Text(
                                text = "${selectedIndex + 1} z ${months.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .widthIn(min = 64.dp)
                                    .testTag("statistics_month_position_label")
                            )
                            IconButton(
                                onClick = { viewModel.selectNext() },
                                enabled = selectedIndex in 0 until months.lastIndex,
                                modifier = Modifier.testTag("statistics_next_month_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Następna tabela miesiąca"
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddStatisticsMonthDialog(
            months = months,
            onDismiss = { showAddDialog = false },
            onConfirm = { year, month ->
                when (val result = viewModel.addMonth(year, month)) {
                    is AddMonthResult.Created -> {
                        showAddDialog = false
                        showMessage("Dodano tabelę: ${StatisticsCalendar.monthYearTitle(year, month)}")
                    }
                    AddMonthResult.Duplicate -> {
                        showMessage("Tabela dla tego miesiąca już istnieje.")
                    }
                    is AddMonthResult.Error -> showMessage(result.message)
                }
            }
        )
    }

    if (showDeleteDialog && selectedMonth != null) {
        val monthToDelete = selectedMonth
        DeleteStatisticsMonthDialog(
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                val title = StatisticsCalendar.monthYearTitle(monthToDelete.year, monthToDelete.month)
                if (viewModel.deleteMonth(monthToDelete.id)) {
                    showMessage("Usunięto tabelę: $title")
                } else {
                    showMessage("Nie udało się usunąć tabeli miesiąca.")
                }
            }
        )
    }

    editorTarget?.let { target ->
        val month = months.firstOrNull { it.id == target.monthId }
        if (month != null) {
            val entry = month.entry(target.rowIndex)
            fun save(updated: StatisticsEntry) {
                editorTarget = null
                if (!viewModel.updateEntry(target.monthId, updated)) {
                    showMessage("Nie udało się zapisać wpisu.")
                }
            }
            when (target.column) {
                StatisticsColumn.DATA -> StatisticsDateDialog(
                    year = target.year,
                    month = target.month,
                    initialDate = entry.dateText,
                    onDismiss = { editorTarget = null },
                    onSave = { value -> save(entry.copy(dateText = value)) }
                )
                StatisticsColumn.NAME -> StatisticsNameDialog(
                    initialName = entry.nameText,
                    onDismiss = { editorTarget = null },
                    onSave = { value -> save(entry.copy(nameText = value)) }
                )
                StatisticsColumn.TIME -> StatisticsTimeDialog(
                    initialTime = entry.timeText,
                    onDismiss = { editorTarget = null },
                    onSave = { value -> save(entry.copy(timeText = value)) }
                )
                else -> StatisticsNumberDialog(
                    column = target.column,
                    rowIndex = target.rowIndex,
                    initialValue = target.column.numericValue(entry),
                    onDismiss = { editorTarget = null },
                    onSave = { value -> save(target.column.withNumericValue(entry, value)) }
                )
            }
        }
    }
}
