package com.trinityutility.announcements.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.trinityutility.announcements.domain.AnnouncementsImporter
import com.trinityutility.announcements.domain.AnnouncementsTextProcessor
import com.trinityutility.announcements.domain.ImportAnalysis
import com.trinityutility.core.platform.DesktopPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

private val MONTHS_NOMINATIVE = listOf(
    "styczeń", "luty", "marzec", "kwiecień", "maj", "czerwiec",
    "lipiec", "sierpień", "wrzesień", "październik", "listopad", "grudzień"
)

/** Kalendarz wyboru pełnej daty (pierwszy dzień tygodnia = poniedziałek). */
@Composable
fun AnnouncementsDatePickerDialog(
    initialIsoDate: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    onClear: () -> Unit
) {
    val initialDate = remember(initialIsoDate) {
        runCatching { LocalDate.parse(initialIsoDate) }.getOrNull()
    }
    val today = remember { LocalDate.now() }
    var visibleMonth by remember(initialIsoDate) {
        mutableStateOf(YearMonth.from(initialDate ?: today))
    }
    var selected by remember(initialIsoDate) { mutableStateOf(initialDate) }
    val weekLabels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    val cellSize = 34.dp
    val cellSpacing = 2.dp

    val yearMonth = visibleMonth
    val daysInMonth = yearMonth.lengthOfMonth()
    val firstOffset = yearMonth.atDay(1).dayOfWeek.value - 1
    val weeks = (firstOffset + daysInMonth + 6) / 7

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Data ogłoszeń") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { visibleMonth = yearMonth.minusYears(1) },
                        modifier = Modifier.testTag("announcements_calendar_prev_year")
                    ) {
                        Text("«", style = MaterialTheme.typography.titleLarge)
                    }
                    IconButton(
                        onClick = { visibleMonth = yearMonth.minusMonths(1) },
                        modifier = Modifier.testTag("announcements_calendar_prev_month")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Poprzedni miesiąc")
                    }
                    Text(
                        text = "${MONTHS_NOMINATIVE[yearMonth.monthValue - 1]} ${yearMonth.year}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.testTag("announcements_calendar_title")
                    )
                    IconButton(
                        onClick = { visibleMonth = yearMonth.plusMonths(1) },
                        modifier = Modifier.testTag("announcements_calendar_next_month")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Następny miesiąc")
                    }
                    IconButton(
                        onClick = { visibleMonth = yearMonth.plusYears(1) },
                        modifier = Modifier.testTag("announcements_calendar_next_year")
                    ) {
                        Text("»", style = MaterialTheme.typography.titleLarge)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(cellSpacing)) {
                    weekLabels.forEach { label ->
                        Text(
                            text = label,
                            modifier = Modifier.width(cellSize),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(cellSpacing)) {
                    for (week in 0 until weeks) {
                        Row(horizontalArrangement = Arrangement.spacedBy(cellSpacing)) {
                            for (dayOfWeek in 0..6) {
                                val day = week * 7 + dayOfWeek - firstOffset + 1
                                if (day in 1..daysInMonth) {
                                    val date = yearMonth.atDay(day)
                                    val isSelected = date == selected
                                    val isToday = date == today
                                    Box(
                                        modifier = Modifier
                                            .size(cellSize)
                                            .background(
                                                color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(7.dp)
                                            )
                                            .then(
                                                if (isToday && !isSelected) {
                                                    Modifier.border(
                                                        1.dp,
                                                        MaterialTheme.colorScheme.secondary,
                                                        RoundedCornerShape(7.dp)
                                                    )
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .clickable { selected = date }
                                            .testTag("announcements_calendar_day_$day"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = day.toString().padStart(2, '0'),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.size(cellSize))
                                }
                            }
                        }
                    }
                }

                Text(
                    text = selected?.let { "Wybrano: ${AnnouncementsTextProcessor.formatLongDate(it.toString())}" }
                        ?: "Kliknij dzień w kalendarzu",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { selected?.let { onSelect(it.toString()) } },
                enabled = selected != null,
                modifier = Modifier.testTag("announcements_date_confirm_button")
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("announcements_date_clear_button")
                ) {
                    Text("Wyczyść")
                }
                TextButton(onClick = onDismiss) {
                    Text("Anuluj")
                }
            }
        }
    )
}

/** Dialog potwierdzenia wyczyszczenia całego dokumentu. */
@Composable
fun ClearAnnouncementsDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Wyczyść dokument") },
        text = {
            Text("Usunąć wszystkie ogłoszenia oraz metadane dokumentu? Tej operacji nie można cofnąć.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("announcements_clear_confirm")
            ) {
                Text("Wyczyść")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

/** Dialog importu ogłoszeń z PDF/TXT/CSV albo wklejonego tekstu. */
@Composable
fun ImportAnnouncementsDialog(
    initialYear: Int,
    onDismiss: () -> Unit,
    onApply: (analysis: ImportAnalysis, useMetadata: Boolean, replaceContent: Boolean) -> Unit
) {
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var fileName by remember { mutableStateOf<String?>(null) }
    var status by remember {
        mutableStateOf("Możesz wczytać plik PDF, TXT lub CSV albo wkleić treść ogłoszeń poniżej.")
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var loadingFile by remember { mutableStateOf(false) }
    var analysis by remember { mutableStateOf<ImportAnalysis?>(null) }
    var useMetadata by remember { mutableStateOf(true) }
    var replaceContent by remember { mutableStateOf(false) }
    var showCleaned by remember { mutableStateOf(false) }

    fun pickFile() {
        val file = DesktopPlatform.openFile(
            title = "Wczytaj ogłoszenia",
            extensions = listOf("pdf", "txt", "csv")
        ) ?: return
        fileName = file.name
        errorMessage = null
        loadingFile = true
        status = "Odczytywanie pliku…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { AnnouncementsImporter.readFile(file) }
            }
            loadingFile = false
            result.onSuccess { content ->
                text = content
                analysis = null
                status = if (content.isBlank()) {
                    "Plik nie zawiera tekstu do analizy."
                } else {
                    "Wczytano plik: ${file.name}. Kliknij „Przeanalizuj”."
                }
            }.onFailure { error ->
                status = "Nie udało się odczytać pliku."
                errorMessage = error.message ?: "Nieznany błąd."
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.width(760.dp),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 14.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Import ogłoszeń parafialnych", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Wczytaj PDF z ogłoszeniami albo wklej jego treść. Generator usuwa nagłówki " +
                        "i stopki, scala miękkie podziały wierszy oraz osobno rozpoznaje tytuł, datę i werset.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(
                    modifier = Modifier
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pickFile() },
                            enabled = !loadingFile,
                            modifier = Modifier.testTag("announcements_import_file_button")
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Wczytaj plik (PDF, TXT, CSV)")
                        }
                        if (loadingFile) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                        Text(
                            text = status,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (errorMessage != null) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.testTag("announcements_import_status")
                        )
                    }

                    OutlinedTextField(
                        value = text,
                        onValueChange = {
                            text = it
                            analysis = null
                            errorMessage = null
                        },
                        label = { Text("Treść ogłoszeń do analizy") },
                        placeholder = {
                            Text("Wklej tutaj cały tekst ogłoszeń. Możesz pozostawić podziały wierszy z PDF.")
                        },
                        minLines = 7,
                        maxLines = 12,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_import_text")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                val raw = text
                                if (raw.isBlank()) {
                                    errorMessage = "Wklej najpierw treść do przeanalizowania."
                                    analysis = null
                                } else {
                                    errorMessage = null
                                    analysis = AnnouncementsTextProcessor.analyzeImportedText(raw, initialYear)
                                }
                            },
                            enabled = text.isNotBlank() && !loadingFile,
                            modifier = Modifier.testTag("announcements_import_analyze_button")
                        ) {
                            Text("Przeanalizuj")
                        }
                        Text(
                            text = "Rok dla dat bez roku: $initialYear",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    errorMessage?.let { message ->
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    analysis?.let { result ->
                        HorizontalDivider()
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Wynik analizy",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Ogłoszenia: ${result.announcementCount}  •  Sekcje: ${result.sectionCount}  •  " +
                                        "Podpunkty: ${result.subpointCount}  •  Usunięte linie: ${result.cleaned.removedLines.size}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.testTag("announcements_import_summary")
                                )
                                val metadata = result.cleaned.metadata
                                val metadataLines = buildList {
                                    if (metadata.title.isNotBlank()) add("Tytuł: ${metadata.title}")
                                    if (metadata.date.isNotBlank()) {
                                        add("Data: ${metadata.date}" +
                                            if (metadata.dateLabel.isNotBlank()) " (${metadata.dateLabel})" else "")
                                    }
                                    if (metadata.verse.isNotBlank()) {
                                        add("Werset: ${metadata.verse}" +
                                            if (metadata.verseRef.isNotBlank()) " (${metadata.verseRef})" else "")
                                    }
                                }
                                if (metadataLines.isEmpty()) {
                                    Text(
                                        text = "Nie wykryto metadanych (tytuł, data, werset).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    metadataLines.forEach { line ->
                                        Text(
                                            text = line,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { useMetadata = !useMetadata }
                        ) {
                            Checkbox(
                                checked = useMetadata,
                                onCheckedChange = { useMetadata = it },
                                modifier = Modifier.testTag("announcements_import_use_metadata")
                            )
                            Text(
                                text = "Uzupełnij tytuł, datę i werset z PDF",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { replaceContent = !replaceContent }
                        ) {
                            Checkbox(
                                checked = replaceContent,
                                onCheckedChange = { replaceContent = it },
                                modifier = Modifier.testTag("announcements_import_replace")
                            )
                            Text(
                                text = "Zastąp obecną treść",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showCleaned = !showCleaned }
                        ) {
                            Checkbox(
                                checked = showCleaned,
                                onCheckedChange = { showCleaned = it },
                                modifier = Modifier.testTag("announcements_import_show_cleaned")
                            )
                            Text(
                                text = "Pokaż oczyszczony tekst",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        if (showCleaned) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 200.dp)
                            ) {
                                Text(
                                    text = result.cleaned.content.ifBlank { "(brak treści po oczyszczeniu)" },
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(10.dp)
                                        .testTag("announcements_import_cleaned_text")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("announcements_import_cancel_button")
                    ) {
                        Text("Anuluj")
                    }
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            analysis?.let { onApply(it, useMetadata, replaceContent) }
                        },
                        enabled = analysis?.items?.isNotEmpty() == true,
                        modifier = Modifier.testTag("announcements_import_apply_button")
                    ) {
                        Text("Zastosuj import")
                    }
                }
            }
        }
    }
}
