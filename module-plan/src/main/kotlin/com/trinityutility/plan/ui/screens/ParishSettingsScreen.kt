package com.trinityutility.plan.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.trinityutility.plan.data.ChurchLocationEntity
import com.trinityutility.plan.data.ParishSettingsEntity
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParishSettingsScreen(
    parishSettings: ParishSettingsEntity,
    churches: List<ChurchLocationEntity>,
    onSaveSettings: (ParishSettingsEntity) -> Unit,
    onSaveChurch: (ChurchLocationEntity) -> Unit,
    onDeleteChurch: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var line1 by remember(parishSettings) { mutableStateOf(parishSettings.parishNameLine1) }
    var line2 by remember(parishSettings) { mutableStateOf(parishSettings.parishNameLine2) }
    var line3 by remember(parishSettings) { mutableStateOf(parishSettings.parishNameLine3) }
    var headerBadge by remember(parishSettings) { mutableStateOf(parishSettings.headerBadgeText) }
    var addressPhone by remember(parishSettings) { mutableStateOf(parishSettings.addressPhone) }
    var websiteEmail by remember(parishSettings) { mutableStateOf(parishSettings.websiteEmail) }
    var youtubeNote by remember(parishSettings) { mutableStateOf(parishSettings.youtubeNote) }
    var socialLinks by remember(parishSettings) { mutableStateOf(parishSettings.socialLinks) }
    var concertsNote by remember(parishSettings) { mutableStateOf(parishSettings.defaultConcertsVenueNote) }
    var meetingsNote by remember(parishSettings) { mutableStateOf(parishSettings.defaultMeetingsVenueNote) }
    var pastorsList by remember(parishSettings) { mutableStateOf(parishSettings.pastorsList()) }

    var newPastorName by remember { mutableStateOf("") }
    var editingChurch by remember { mutableStateOf<ChurchLocationEntity?>(null) }
    var showChurchDialog by remember { mutableStateOf(false) }

    LaunchedEffect(parishSettings) {
        line1 = parishSettings.parishNameLine1
        line2 = parishSettings.parishNameLine2
        line3 = parishSettings.parishNameLine3
        headerBadge = parishSettings.headerBadgeText
        addressPhone = parishSettings.addressPhone
        websiteEmail = parishSettings.websiteEmail
        youtubeNote = parishSettings.youtubeNote
        socialLinks = parishSettings.socialLinks
        concertsNote = parishSettings.defaultConcertsVenueNote
        meetingsNote = parishSettings.defaultMeetingsVenueNote
        pastorsList = parishSettings.pastorsList()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = "Ustawienia parafii",
                        style = MaterialTheme.typography.headlineMedium
                    )
                    Text(
                        text = "Dane wyświetlane w nagłówkach, stopce PDF oraz domyślne szablony kościołów i duchownych.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Nagłówek i stopka PDF",
                                style = MaterialTheme.typography.titleMedium
                            )
                            OutlinedTextField(
                                value = line1,
                                onValueChange = { line1 = it },
                                label = { Text("Nazwa parafii — linia 1") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = line2,
                                onValueChange = { line2 = it },
                                label = { Text("Nazwa parafii — linia 2") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = line3,
                                onValueChange = { line3 = it },
                                label = { Text("Nazwa parafii — linia 3") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = headerBadge,
                                onValueChange = { headerBadge = it },
                                label = { Text("Etykieta na stronie 1") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = addressPhone,
                                onValueChange = { addressPhone = it },
                                label = { Text("Adres i telefon w stopce") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = websiteEmail,
                                onValueChange = { websiteEmail = it },
                                label = { Text("Strona WWW i e-mail") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = youtubeNote,
                                onValueChange = { youtubeNote = it },
                                label = { Text("Informacja o transmisji") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = socialLinks,
                                onValueChange = { socialLinks = it },
                                label = { Text("Media społecznościowe (dolny pasek)") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = concertsNote,
                                onValueChange = { concertsNote = it },
                                label = { Text("Domyślne miejsce koncertów") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = meetingsNote,
                                onValueChange = { meetingsNote = it },
                                label = { Text("Domyślne miejsce spotkań") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onSaveSettings(
                                        parishSettings.copy(
                                            parishNameLine1 = line1.trim(),
                                            parishNameLine2 = line2.trim(),
                                            parishNameLine3 = line3.trim(),
                                            headerBadgeText = headerBadge.trim(),
                                            addressPhone = addressPhone.trim(),
                                            websiteEmail = websiteEmail.trim(),
                                            youtubeNote = youtubeNote.trim(),
                                            socialLinks = socialLinks.trim(),
                                            defaultConcertsVenueNote = concertsNote.trim(),
                                            defaultMeetingsVenueNote = meetingsNote.trim(),
                                            savedPastorsCsv = pastorsList.joinToString(",")
                                        )
                                    )
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Zapisano ustawienia parafii.")
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_parish_settings_button")
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Zapisz dane parafii")
                            }
                        }
                    }
                }

                // Churches section
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Kościoły i kaplice",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                OutlinedButton(
                                    onClick = {
                                        editingChurch = ChurchLocationEntity(
                                            name = "",
                                            address = "",
                                            defaultTimesCsv = "10:00",
                                            sortOrder = churches.size
                                        )
                                        showChurchDialog = true
                                    },
                                    modifier = Modifier.testTag("add_church_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Dodaj")
                                }
                            }

                            churches.forEachIndexed { idx, church ->
                                if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = church.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (church.address.isNotBlank()) {
                                            Text(
                                                text = church.address,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "Domyślne godziny: ${church.defaultTimesCsv.ifBlank { "brak" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingChurch = church
                                            showChurchDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edytuj kościół")
                                    }
                                    IconButton(
                                        onClick = { onDeleteChurch(church.id) }
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Usuń kościół",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Pastors quick-pick section
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Lista duchownych (szybki wybór)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                pastorsList.forEach { pastor ->
                                    InputChip(
                                        selected = false,
                                        onClick = {},
                                        label = { Text(pastor) },
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    val updated = pastorsList.filterNot { it == pastor }
                                                    pastorsList = updated
                                                    onSaveSettings(
                                                        parishSettings.copy(savedPastorsCsv = updated.joinToString(","))
                                                    )
                                                },
                                                modifier = Modifier.size(18.dp)
                                            ) {
                                                Icon(
                                                    Icons.Default.Close,
                                                    contentDescription = "Usuń duchownego",
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = newPastorName,
                                    onValueChange = { newPastorName = it },
                                    label = { Text("np. ks. Jan Kowalski") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                Button(
                                    onClick = {
                                        val clean = newPastorName.trim()
                                        if (clean.isNotEmpty() && !pastorsList.contains(clean)) {
                                            val updated = pastorsList + clean
                                            pastorsList = updated
                                            newPastorName = ""
                                            onSaveSettings(
                                                parishSettings.copy(savedPastorsCsv = updated.joinToString(","))
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("add_pastor_button")
                                ) {
                                    Text("Dodaj")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showChurchDialog && editingChurch != null) {
        ChurchEditorDialog(
            initial = editingChurch!!,
            onDismiss = { showChurchDialog = false },
            onSave = { updated ->
                onSaveChurch(updated)
                showChurchDialog = false
            }
        )
    }
}

@Composable
private fun ChurchEditorDialog(
    initial: ChurchLocationEntity,
    onDismiss: () -> Unit,
    onSave: (ChurchLocationEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial.name) }
    var address by remember { mutableStateOf(initial.address) }
    var times by remember { mutableStateOf(initial.defaultTimesCsv) }
    var sortOrder by remember { mutableStateOf(initial.sortOrder.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.id == 0L) "Dodaj kościół lub kaplicę" else "Edytuj miejsce") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nazwa kościoła / kaplicy") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Adres") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = times,
                    onValueChange = { times = it },
                    label = { Text("Domyślne godziny (po przecinku, np. 10:30, 19:00)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { sortOrder = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Kolejność w planie (0, 1, 2...)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            initial.copy(
                                name = name.trim(),
                                address = address.trim(),
                                defaultTimesCsv = times.trim(),
                                sortOrder = sortOrder.toIntOrNull() ?: initial.sortOrder
                            )
                        )
                    }
                },
                enabled = name.isNotBlank()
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
