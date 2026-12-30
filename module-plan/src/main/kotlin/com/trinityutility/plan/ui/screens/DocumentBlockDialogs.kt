package com.trinityutility.plan.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Title
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.ChurchLocationEntity
import com.trinityutility.plan.data.DocumentBlockEntity
import com.trinityutility.plan.data.MonthlyPlanEntity
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.ServiceSlot
import com.trinityutility.plan.data.ServiceSlotCodec
import com.trinityutility.plan.domain.PolishCalendar
import com.trinityutility.plan.ui.QuoteUiState

@Composable
fun BlockActionsDialog(
    blockTitle: String,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = blockTitle.ifBlank { "Opcje bloczka" },
                maxLines = 2
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Wybierz akcję dla wybranego bloczka:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onEdit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("block_action_edit_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Edytuj")
                }

                FilledTonalButton(
                    onClick = onDuplicate,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("block_action_duplicate_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Duplikuj")
                }

                OutlinedButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("block_action_delete_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Usuń", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

@Composable
fun AddBlockChoiceDialog(
    nearestHeader: DocumentBlockEntity?,
    onAddService: () -> Unit,
    onChooseHeader: () -> Unit,
    onAddEvent: () -> Unit,
    onDismiss: () -> Unit
) {
    val contextHint = when (nearestHeader?.kind()) {
        BlockKind.HEADER_CHURCH -> "Pod nagłówkiem: ${nearestHeader.title}"
        BlockKind.HEADER_CONCERTS -> "Pod nagłówkiem: Koncerty"
        BlockKind.HEADER_MEETINGS -> "Pod nagłówkiem: Spotkania"
        else -> "Dodaj bloczek w wybrane pole dokumentu"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dodaj bloczek") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = contextHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onAddService,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("choice_add_service_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Church, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Nabożeństwo")
                }

                FilledTonalButton(
                    onClick = onChooseHeader,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("choice_add_header_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Title, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Nagłówek")
                }

                OutlinedButton(
                    onClick = onAddEvent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("choice_add_event_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Event, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Koncert / Spotkanie (wpis)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}

@Composable
fun HeaderChoiceDialog(
    year: Int,
    month: Int,
    churches: List<ChurchLocationEntity>,
    settings: ParishSettingsEntity,
    onSelectHeader: (kind: BlockKind, title: String, subtitle: String) -> Unit,
    onDismiss: () -> Unit
) {
    var showCustomChurchForm by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customAddress by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (showCustomChurchForm) "Własne miejsce nabożeństw" else "Wybierz rodzaj nagłówka")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (showCustomChurchForm) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Nazwa kościoła / kaplicy") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customAddress,
                        onValueChange = { customAddress = it },
                        label = { Text("Adres") },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Text(
                        text = "Miejsce odprawiania nabożeństw:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    churches.forEach { church ->
                        OutlinedButton(
                            onClick = {
                                onSelectHeader(BlockKind.HEADER_CHURCH, church.name, church.address)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.Start
                            ) {
                                Text(church.name, fontWeight = FontWeight.SemiBold)
                                if (church.address.isNotBlank()) {
                                    Text(
                                        text = church.address,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    TextButton(
                        onClick = { showCustomChurchForm = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Wpisz inne miejsce")
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Text(
                        text = "Sekcje wydarzeń:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )

                    FilledTonalButton(
                        onClick = {
                            onSelectHeader(
                                BlockKind.HEADER_CONCERTS,
                                "Koncerty ${PolishCalendar.monthLocativePhrase(month)} $year r.:",
                                settings.defaultConcertsVenueNote
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("header_concerts_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Koncerty")
                    }

                    FilledTonalButton(
                        onClick = {
                            onSelectHeader(
                                BlockKind.HEADER_MEETINGS,
                                "Spotkania ${PolishCalendar.monthLocativePhrase(month)} $year r.:",
                                settings.defaultMeetingsVenueNote
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("header_meetings_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.People, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Spotkania")
                    }
                }
            }
        },
        confirmButton = {
            if (showCustomChurchForm) {
                Button(
                    onClick = {
                        if (customName.isNotBlank()) {
                            onSelectHeader(BlockKind.HEADER_CHURCH, customName.trim(), customAddress.trim())
                        }
                    },
                    enabled = customName.isNotBlank()
                ) {
                    Text("Dodaj")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    if (showCustomChurchForm) showCustomChurchForm = false else onDismiss()
                }
            ) {
                Text(if (showCustomChurchForm) "Wstecz" else "Anuluj")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditBlockDialog(
    block: DocumentBlockEntity,
    year: Int,
    month: Int,
    savedPastors: List<String>,
    onSave: (DocumentBlockEntity) -> Unit,
    onDuplicate: (DocumentBlockEntity) -> Unit,
    onDelete: (DocumentBlockEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val maxDays = remember(year, month) { PolishCalendar.daysInMonth(year, month) }
    val kind = block.kind()

    var title by remember(block.id) { mutableStateOf(block.title) }
    var subtitle by remember(block.id) { mutableStateOf(block.subtitle) }
    var dayOfMonth by remember(block.id) { mutableIntStateOf(block.dayOfMonth.coerceIn(1, maxDays)) }
    var timeText by remember(block.id) { mutableStateOf(block.timeText) }
    val slots = remember(block.id) {
        mutableStateListOf<ServiceSlot>().apply {
            val existing = block.slots()
            if (existing.isNotEmpty()) addAll(existing) else add(ServiceSlot("10:30", ""))
        }
    }
    var dayMenuExpanded by remember { mutableStateOf(false) }

    fun buildUpdated(): DocumentBlockEntity {
        return when (kind) {
            BlockKind.SERVICE -> {
                val cleanSlots = slots
                    .filter { it.time.isNotBlank() || it.pastors.isNotBlank() }
                    .map { it.copy(time = it.time.trim(), pastors = it.pastors.trim(), note = it.note.trim()) }
                block.copy(
                    dayOfMonth = dayOfMonth,
                    title = title.trim().ifBlank { "Nabożeństwo" },
                    subtitle = subtitle.trim(),
                    slotsJson = ServiceSlotCodec.encode(cleanSlots)
                )
            }
            BlockKind.EVENT -> {
                block.copy(
                    dayOfMonth = dayOfMonth,
                    timeText = timeText.trim(),
                    title = title.trim(),
                    subtitle = subtitle.trim()
                )
            }
            else -> {
                block.copy(
                    title = title.trim(),
                    subtitle = subtitle.trim()
                )
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (kind) {
                        BlockKind.SERVICE -> "Edycja nabożeństwa"
                        BlockKind.EVENT -> "Edycja wydarzenia"
                        else -> "Edycja nagłówka"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onDelete(block) },
                    modifier = Modifier.testTag("delete_block_button")
                ) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Usuń bloczek",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Quick Duplicate Button
                FilledTonalButton(
                    onClick = { onDuplicate(buildUpdated()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("duplicate_block_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Duplikuj bloczek")
                }

                HorizontalDivider()

                if (kind == BlockKind.SERVICE || kind == BlockKind.EVENT) {
                    ExposedDropdownMenuBox(
                        expanded = dayMenuExpanded,
                        onExpandedChange = { dayMenuExpanded = it }
                    ) {
                        val dateLabel = "${PolishCalendar.formatShortDate(dayOfMonth, month)} (${PolishCalendar.dayOfWeekPolish(year, month, dayOfMonth)})"
                        OutlinedTextField(
                            value = dateLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Dzień miesiąca") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dayMenuExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = dayMenuExpanded,
                            onDismissRequest = { dayMenuExpanded = false }
                        ) {
                            (1..maxDays).forEach { d ->
                                val dow = PolishCalendar.dayOfWeekPolish(year, month, d)
                                DropdownMenuItem(
                                    text = { Text("${PolishCalendar.formatShortDate(d, month)} — $dow") },
                                    onClick = {
                                        dayOfMonth = d
                                        dayMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (kind == BlockKind.EVENT) {
                    OutlinedTextField(
                        value = timeText,
                        onValueChange = { timeText = it },
                        label = { Text("Godzina (np. 19:30)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            when (kind) {
                                BlockKind.SERVICE -> "Nazwa nabożeństwa / święta"
                                BlockKind.EVENT -> "Opis wydarzenia"
                                BlockKind.HEADER_CHURCH -> "Nazwa miejsca"
                                else -> "Tytuł nagłówka"
                            }
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_block_title_input")
                )

                if (kind == BlockKind.SERVICE) {
                    AssistChip(
                        onClick = { title = PolishCalendar.suggestLiturgicalTitle(year, month, dayOfMonth) },
                        label = { Text("Podpowiedź liturgiczna") },
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    )
                }

                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = {
                        Text(
                            when (kind) {
                                BlockKind.SERVICE -> "Uwaga pod tytułem (opcjonalnie)"
                                BlockKind.EVENT -> "Miejsce / sala (np. Sala nr 1, opcjonalnie)"
                                BlockKind.HEADER_CHURCH -> "Adres"
                                else -> "Podtytuł (opcjonalnie)"
                            }
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (kind == BlockKind.SERVICE) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Godziny i duchowni", style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = { slots.add(ServiceSlot("10:30", "")) }) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Godzina")
                        }
                    }

                    slots.forEachIndexed { idx, slot ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = slot.time,
                                        onValueChange = { slots[idx] = slot.copy(time = it) },
                                        label = { Text("Godz.") },
                                        singleLine = true,
                                        modifier = Modifier.width(92.dp)
                                    )
                                    OutlinedTextField(
                                        value = slot.pastors,
                                        onValueChange = { slots[idx] = slot.copy(pastors = it) },
                                        label = { Text("Duchowny") },
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (slots.size > 1) {
                                        IconButton(onClick = { slots.removeAt(idx) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Usuń godzinę",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }

                                if (savedPastors.isNotEmpty()) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        savedPastors.forEach { pastor ->
                                            val isSelected = slot.pastors.contains(pastor)
                                            FilterChip(
                                                selected = isSelected,
                                                onClick = {
                                                    val updated = if (isSelected) {
                                                        slot.pastors
                                                            .split(',', '\n', ';')
                                                            .map { it.trim() }
                                                            .filter { it.isNotEmpty() && it != pastor }
                                                            .joinToString(", ")
                                                    } else {
                                                        if (slot.pastors.isBlank()) pastor else "${slot.pastors.trim()}, $pastor"
                                                    }
                                                    slots[idx] = slot.copy(pastors = updated)
                                                },
                                                label = { Text(pastor, style = MaterialTheme.typography.labelSmall) }
                                            )
                                        }
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = slot.note,
                                        onValueChange = { slots[idx] = slot.copy(note = it) },
                                        label = { Text("Adnotacja") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    FilterChip(
                                        selected = slot.note.contains("Komunią", ignoreCase = true),
                                        onClick = {
                                            val newNote = if (slot.note.contains("Komunią", ignoreCase = true)) {
                                                ""
                                            } else {
                                                "(z Komunią Świętą)"
                                            }
                                            slots[idx] = slot.copy(note = newNote)
                                        },
                                        label = { Text("Komunia") }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(buildUpdated()) },
                modifier = Modifier.testTag("save_block_button")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HeroEditorDialog(
    plan: MonthlyPlanEntity,
    quoteUiState: QuoteUiState,
    onSave: (MonthlyPlanEntity) -> Unit,
    onFetchQuote: (MonthlyPlanEntity) -> Unit,
    onOpenWebsite: (MonthlyPlanEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMonth by remember(plan.id) { mutableIntStateOf(plan.month) }
    var selectedYear by remember(plan.id) { mutableIntStateOf(plan.year) }
    var quoteText by remember(plan.id, plan.quoteText) { mutableStateOf(plan.quoteText) }
    var quoteRef by remember(plan.id, plan.quoteReference) { mutableStateOf(plan.quoteReference) }
    var monthMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Miesiąc i biblijne hasło miesiąca") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ExposedDropdownMenuBox(
                    expanded = monthMenuExpanded,
                    onExpandedChange = { monthMenuExpanded = it }
                ) {
                    OutlinedTextField(
                        value = PolishCalendar.monthName(selectedMonth),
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
                                text = { Text(PolishCalendar.monthName(m)) },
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
                    Text("Rok:", style = MaterialTheme.typography.titleSmall)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { if (selectedYear > 2020) selectedYear-- }) { Text("-") }
                        Text(selectedYear.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { if (selectedYear < 2050) selectedYear++ }) { Text("+") }
                    }
                }

                HorizontalDivider()

                Text(
                    text = "Hasło z biblianacodzien.pl:",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            onFetchQuote(plan.copy(year = selectedYear, month = selectedMonth))
                        },
                        enabled = quoteUiState !is QuoteUiState.Loading,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (quoteUiState is QuoteUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(4.dp))
                        Text("Pobierz")
                    }
                    OutlinedButton(
                        onClick = {
                            onOpenWebsite(plan.copy(year = selectedYear, month = selectedMonth, quoteText = quoteText, quoteReference = quoteRef))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Strona")
                    }
                }

                if (quoteUiState is QuoteUiState.Error) {
                    Text(
                        text = quoteUiState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = quoteText,
                    onValueChange = { quoteText = it },
                    label = { Text("Treść biblijnego hasła miesiąca") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = quoteRef,
                    onValueChange = { quoteRef = it },
                    label = { Text("Siglum (np. Iz 2,4)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        plan.copy(
                            year = selectedYear,
                            month = selectedMonth,
                            quoteText = quoteText.trim(),
                            quoteReference = quoteRef.trim()
                        )
                    )
                },
                modifier = Modifier.testTag("save_hero_button")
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
