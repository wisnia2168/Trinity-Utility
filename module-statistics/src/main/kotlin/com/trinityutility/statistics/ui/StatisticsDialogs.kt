package com.trinityutility.statistics.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.trinityutility.core.theme.ErrorCrimson
import com.trinityutility.statistics.data.StatisticsColumn
import com.trinityutility.statistics.data.StatisticsMonth
import com.trinityutility.statistics.domain.StatisticsCalendar
import java.util.Calendar

val QUICK_WORSHIP_TIMES: List<String> = listOf("Poranne", "10:00", "10:30", "11:00", "19:00")

/** Dialog dodawania nowej tabeli miesięcznej z wyborem miesiąca i roku. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStatisticsMonthDialog(
    months: List<StatisticsMonth>,
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int) -> Unit
) {
    val latest = months.maxWithOrNull(compareBy<StatisticsMonth>({ it.year }, { it.month }))
    val defaults = remember {
        if (latest != null) {
            if (latest.month == 12) (latest.year + 1) to 1 else latest.year to (latest.month + 1)
        } else {
            val now = Calendar.getInstance()
            val currentMonth = now.get(Calendar.MONTH) + 1
            if (currentMonth == 12) {
                (now.get(Calendar.YEAR) + 1) to 1
            } else {
                now.get(Calendar.YEAR) to (currentMonth + 1)
            }
        }
    }
    var selectedYear by remember { mutableIntStateOf(defaults.first) }
    var selectedMonth by remember { mutableIntStateOf(defaults.second) }
    var monthMenuExpanded by remember { mutableStateOf(false) }

    val duplicate = months.any { it.year == selectedYear && it.month == selectedMonth }
    val existingInYear = months.filter { it.year == selectedYear }.map { it.month }.toSet()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nowy miesiąc") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Wybierz miesiąc i rok dla nowej tabeli statystycznej:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ExposedDropdownMenuBox(
                    expanded = monthMenuExpanded,
                    onExpandedChange = { monthMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = StatisticsCalendar.monthName(selectedMonth),
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Miesiąc") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthMenuExpanded) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = monthMenuExpanded,
                        onDismissRequest = { monthMenuExpanded = false }
                    ) {
                        (1..12).forEach { m ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (m in existingInYear) {
                                            "${StatisticsCalendar.monthName(m)} (istnieje)"
                                        } else {
                                            StatisticsCalendar.monthName(m)
                                        }
                                    )
                                },
                                onClick = {
                                    selectedMonth = m
                                    monthMenuExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Rok:", style = MaterialTheme.typography.titleMedium)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { if (selectedYear > 2020) selectedYear-- }) {
                            Text("-")
                        }
                        Text(
                            text = selectedYear.toString(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(onClick = { if (selectedYear < 2050) selectedYear++ }) {
                            Text("+")
                        }
                    }
                }

                if (duplicate) {
                    Text(
                        text = "Tabela dla tego miesiąca już istnieje. Wybierz inny miesiąc lub rok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedYear, selectedMonth) },
                enabled = !duplicate,
                modifier = Modifier.testTag("statistics_new_month_confirm_button")
            ) {
                Text("Dodaj tabelę")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

/** Dialog potwierdzenia usunięcia tabeli miesiąca („Tak” / „Nie”). */
@Composable
fun DeleteStatisticsMonthDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Usunąć tabelę miesiąca?") },
        text = {
            Text("Czy na pewno chcesz usunąć tabelę tego miesiąca? Tej operacji nie da się odwrócić.")
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = ErrorCrimson,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("statistics_delete_confirm_button")
            ) {
                Text("Tak")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("statistics_delete_cancel_button")
            ) {
                Text("Nie")
            }
        }
    )
}

/** Miniaturowy kalendarz (pierwszy dzień tygodnia = poniedziałek) wybierający datę DD/MM. */
@Composable
fun StatisticsDateDialog(
    year: Int,
    month: Int,
    initialDate: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    val initialDay = StatisticsCalendar.parseDayOfMonth(initialDate, year, month)
    var selectedDay by remember(year, month, initialDate) { mutableIntStateOf(initialDay ?: -1) }
    val daysInMonth = StatisticsCalendar.daysInMonth(year, month)
    val firstOffset = StatisticsCalendar.mondayFirstOffset(year, month)
    val weekLabels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    val cellSize = 30.dp
    val cellSpacing = 2.dp
    val weeks = (firstOffset + daysInMonth + 6) / 7

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Data") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = StatisticsCalendar.monthYearTitle(year, month),
                    style = MaterialTheme.typography.titleMedium
                )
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
                                    val selected = day == selectedDay
                                    Box(
                                        modifier = Modifier
                                            .size(cellSize)
                                            .background(
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                                shape = RoundedCornerShape(6.dp)
                                            )
                                            .clickable { selectedDay = day }
                                            .testTag("statistics_calendar_day_$day"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = day.toString().padStart(2, '0'),
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                            color = if (selected) {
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
                    text = if (selectedDay > 0) {
                        "Wybrano: ${StatisticsCalendar.formatDayMonth(selectedDay, month)}"
                    } else {
                        "Kliknij dzień w kalendarzu"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedDay > 0) {
                        onSave(StatisticsCalendar.formatDayMonth(selectedDay, month))
                    }
                },
                enabled = selectedDay > 0,
                modifier = Modifier.testTag("statistics_date_confirm_button")
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = { onSave("") },
                    modifier = Modifier.testTag("statistics_date_clear_button")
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

/** Dialog edycji pola „Nazwa”. */
@Composable
fun StatisticsNameDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nazwa") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nazwa nabożeństwa") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("statistics_name_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim()) },
                modifier = Modifier.testTag("statistics_name_save_button")
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

/** Dialog edycji godziny z podpowiedziami „Poranne”, 10:00, 10:30, 11:00, 19:00 (chip w stylu imion duchownych). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatisticsTimeDialog(
    initialTime: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var time by remember(initialTime) { mutableStateOf(initialTime) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Godzina") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Godzina (np. 10:30)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("statistics_time_input")
                )
                Text(
                    text = "Szybki wybór",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    QUICK_WORSHIP_TIMES.forEach { suggestion ->
                        FilterChip(
                            selected = time.trim() == suggestion,
                            onClick = { time = suggestion },
                            label = { Text(suggestion) },
                            modifier = Modifier.testTag("statistics_time_chip_$suggestion")
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(time.trim()) },
                modifier = Modifier.testTag("statistics_time_save_button")
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

/** Dialog edycji wartości liczbowej w kolumnie kolorowej. */
@Composable
fun StatisticsNumberDialog(
    column: StatisticsColumn,
    rowIndex: Int,
    initialValue: Int?,
    onDismiss: () -> Unit,
    onSave: (Int?) -> Unit
) {
    var text by remember(initialValue) { mutableStateOf(initialValue?.toString().orEmpty()) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focusRequester.requestFocus() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(column.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${column.fullTitle} • wiersz ${rowIndex + 1}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        if (input.length <= 7 && input.all { it.isDigit() }) {
                            text = input
                        }
                    },
                    label = { Text("Wartość liczbowa") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("statistics_number_input")
                )
                Text(
                    text = "Puste pole oznacza brak wpisu (0 w podsumowaniu).",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.toIntOrNull()) },
                modifier = Modifier.testTag("statistics_number_save_button")
            ) {
                Text("Zapisz")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}
