package com.trinityutility.plan.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.LibraryBooks
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.PlanFontStyle
import com.trinityutility.plan.data.PlanWithDetails
import com.trinityutility.plan.domain.PolishCalendar
import com.trinityutility.plan.pdf.PdfFitReport
import com.trinityutility.plan.ui.components.A4FitBadge
import com.trinityutility.plan.ui.components.ParishCrossEmblem
import com.trinityutility.plan.ui.theme.toComposeFontFamily
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlansListScreen(
    plans: List<PlanWithDetails>,
    parishSettings: ParishSettingsEntity,
    analyzeFit: (PlanWithDetails) -> PdfFitReport,
    onCreatePlan: (year: Int, month: Int) -> Unit,
    onLoadExamplePlan: () -> Unit,
    onImportJson: () -> Unit,
    onSelectFontStyle: (PlanFontStyle) -> Unit,
    onOpenPlan: (Long) -> Unit,
    onPreviewPdf: (Long) -> Unit,
    onDeletePlan: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var planToDelete by remember { mutableStateOf<PlanWithDetails?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Nowy plan") },
                modifier = Modifier.testTag("new_plan_fab")
            )
        }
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
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    ParishBannerHeader(parishSettings = parishSettings)
                }

                item {
                    PlanFontSelectorCard(
                        selectedFontStyle = parishSettings.resolvedFontStyle(),
                        onSelectFontStyle = onSelectFontStyle
                    )
                }

                if (plans.isEmpty()) {
                    item {
                        EmptyPlansCard(
                            onCreateClick = { showCreateDialog = true },
                            onLoadExampleClick = onLoadExamplePlan,
                            onImportJsonClick = onImportJson
                        )
                    }
                } else {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Zapisane plany miesięczne",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TextButton(
                                    onClick = onImportJson,
                                    modifier = Modifier.testTag("plans_import_json_button")
                                ) {
                                    Icon(
                                        Icons.Default.UploadFile,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Importuj .json")
                                }
                                TextButton(
                                    onClick = onLoadExamplePlan,
                                    modifier = Modifier.testTag("load_example_plan_text_button")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.LibraryBooks,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Wzór (XI 2026)")
                                }
                            }
                        }
                    }

                    items(plans, key = { it.plan.id }) { item ->
                        val fitReport = remember(item, parishSettings) { analyzeFit(item) }
                        PlanCard(
                            item = item,
                            fitReport = fitReport,
                            onClick = { onOpenPlan(item.plan.id) },
                            onPreviewPdf = { onPreviewPdf(item.plan.id) },
                            onDeleteClick = { planToDelete = item }
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        CreatePlanDialog(
            onDismiss = { showCreateDialog = false },
            onConfirm = { year, month ->
                showCreateDialog = false
                onCreatePlan(year, month)
            }
        )
    }

    planToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { planToDelete = null },
            title = { Text("Usunąć plan miesiąca?") },
            text = {
                Text(
                    "Plan „${PolishCalendar.monthYearTitle(target.plan.year, target.plan.month)}” wraz ze wszystkimi bloczkami zostanie trwale usunięty."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeletePlan(target.plan.id)
                        planToDelete = null
                    },
                    modifier = Modifier.testTag("confirm_delete_plan_button")
                ) {
                    Text("Usuń")
                }
            },
            dismissButton = {
                TextButton(onClick = { planToDelete = null }) {
                    Text("Anuluj")
                }
            }
        )
    }
}

@Composable
private fun ParishBannerHeader(parishSettings: ParishSettingsEntity) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = androidx.compose.ui.graphics.Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    ParishCrossEmblem(size = 46.dp)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = parishSettings.headerBadgeText.ifBlank { "KALENDARZ PARAFIALNY" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Plan Miesiąca",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = listOf(
                        parishSettings.parishNameLine1,
                        parishSettings.parishNameLine2,
                        parishSettings.parishNameLine3
                    ).filter { it.isNotBlank() }.joinToString(" "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanFontSelectorCard(
    selectedFontStyle: PlanFontStyle,
    onSelectFontStyle: (PlanFontStyle) -> Unit
) {
    val previewFamily = selectedFontStyle.toComposeFontFamily()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.TextFields,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Czcionka planu",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = selectedFontStyle.description,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                PlanFontStyle.entries.forEach { style ->
                    val selected = style == selectedFontStyle
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFontStyle(style) },
                        label = { Text(style.displayName) },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("plans_font_${style.name.lowercase()}")
                    )
                }
            }

            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontFamily = previewFamily, fontWeight = FontWeight.Bold)) {
                        append("Podgląd: Kościół Świętej Trójcy ")
                    }
                    withStyle(SpanStyle(fontFamily = previewFamily, fontWeight = FontWeight.Medium)) {
                        append("— zażółć gęślą jaźń (10:30)")
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyPlansCard(
    onCreateClick: () -> Unit,
    onLoadExampleClick: () -> Unit,
    onImportJsonClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.size(64.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
            Text(
                text = "Utwórz swój pierwszy plan miesiąca",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Układaj nabożeństwa, nagłówki i wydarzenia bezpośrednio na 4-stronicowym arkuszu dokumentu A4, pobierz hasło z biblianacodzien.pl i wyeksportuj PDF.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = onCreateClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_create_plan_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Nowy plan miesiąca")
            }
            OutlinedButton(
                onClick = onLoadExampleClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_load_example_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.LibraryBooks, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Wczytaj przykład: Listopad 2026")
            }
            OutlinedButton(
                onClick = onImportJsonClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("empty_import_json_button")
            ) {
                Icon(Icons.Default.UploadFile, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Importuj plan z pliku .json")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanCard(
    item: PlanWithDetails,
    fitReport: PdfFitReport,
    onClick: () -> Unit,
    onPreviewPdf: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val plan = item.plan
    val servicesCount = item.blocks.count { it.kind() == BlockKind.SERVICE }
    val eventsCount = item.blocks.count { it.kind() == BlockKind.EVENT }
    val headersCount = item.blocks.count { it.kind().isHeader() }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("plan_card_${plan.id}"),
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = PolishCalendar.monthYearTitle(plan.year, plan.month),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                A4FitBadge(fitReport = fitReport)
            }

            if (plan.quoteText.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "„${plan.quoteText}”",
                            style = MaterialTheme.typography.bodySmall,
                            fontStyle = FontStyle.Italic,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (plan.quoteReference.isNotBlank()) {
                            Text(
                                text = plan.quoteReference,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.align(Alignment.End)
                            )
                        }
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AssistChip(
                    onClick = onClick,
                    label = { Text("Nabożeństwa: $servicesCount") },
                    leadingIcon = {
                        Icon(Icons.Outlined.Church, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
                AssistChip(
                    onClick = onClick,
                    label = { Text("Nagłówki: $headersCount • Wydarzenia: $eventsCount") },
                    leadingIcon = {
                        Icon(Icons.Outlined.EventNote, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onClick,
                        modifier = Modifier.testTag("edit_plan_btn_${plan.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edytuj dokument")
                    }
                    TextButton(
                        onClick = onPreviewPdf,
                        modifier = Modifier.testTag("preview_pdf_btn_${plan.id}")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Podgląd PDF")
                    }
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.testTag("delete_plan_btn_${plan.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Usuń plan",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatePlanDialog(
    onDismiss: () -> Unit,
    onConfirm: (year: Int, month: Int) -> Unit
) {
    val now = remember { Calendar.getInstance() }
    val defaultMonth = (now.get(Calendar.MONTH) + 1).let { if (it == 12) 1 else it + 1 }
    val defaultYear = if (now.get(Calendar.MONTH) + 1 == 12) now.get(Calendar.YEAR) + 1 else now.get(Calendar.YEAR)

    var selectedMonth by remember { mutableIntStateOf(defaultMonth) }
    var selectedYear by remember { mutableIntStateOf(defaultYear) }
    var monthMenuExpanded by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nowy plan miesiąca") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Wybierz miesiąc i rok dla nowego szablonu dokumentu A4:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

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
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedYear, selectedMonth) },
                modifier = Modifier.testTag("confirm_create_plan_button")
            ) {
                Text("Otwórz szablon")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj")
            }
        }
    )
}
