package com.trinityutility.plan.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.PlanWithDetails
import com.trinityutility.plan.domain.PlanJsonExporter
import com.trinityutility.plan.domain.PolishCalendar
import com.trinityutility.plan.pdf.PlanPdfGenerator
import com.trinityutility.plan.ui.PdfPreviewState
import com.trinityutility.plan.ui.components.A4FitBadge
import com.trinityutility.plan.ui.theme.ErrorCrimson
import com.trinityutility.plan.ui.theme.ErrorCrimsonContainer
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfPreviewScreen(
    planWithDetails: PlanWithDetails?,
    parishSettings: ParishSettingsEntity,
    previewState: PdfPreviewState,
    onRenderPreview: (PlanWithDetails, ParishSettingsEntity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(planWithDetails, parishSettings) {
        if (planWithDetails != null) {
            onRenderPreview(planWithDetails, parishSettings)
        }
    }

    fun savePdf() {
        val ready = previewState as? PdfPreviewState.Ready ?: return
        val target = DesktopPlatform.saveFile(
            title = "Zapisz plan jako PDF",
            suggestedName = ready.file.name,
            extension = "pdf"
        ) ?: return
        try {
            ready.file.copyTo(target, overwrite = true)
            scope.launch { snackbarHostState.showSnackbar("Zapisano plik PDF.") }
        } catch (_: Exception) {
            scope.launch { snackbarHostState.showSnackbar("Nie udało się zapisać pliku PDF.") }
        }
    }

    fun saveJson() {
        val details = planWithDetails ?: return
        val target = DesktopPlatform.saveFile(
            title = "Zapisz plan jako JSON",
            suggestedName = PlanJsonExporter.suggestedFileName(details.plan.year, details.plan.month),
            extension = "json"
        ) ?: return
        try {
            val jsonText = PlanJsonExporter.exportToJson(details, parishSettings)
            target.writeText(jsonText, Charsets.UTF_8)
            scope.launch { snackbarHostState.showSnackbar("Zapisano plik .json.") }
        } catch (_: Exception) {
            scope.launch { snackbarHostState.showSnackbar("Nie udało się zapisać pliku .json.") }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = planWithDetails?.let {
                                "Podgląd PDF • ${PolishCalendar.monthYearTitle(it.plan.year, it.plan.month)}"
                            } ?: "Podgląd A4 PDF",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (previewState is PdfPreviewState.Ready) {
                            A4FitBadge(fitReport = previewState.fitReport)
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("preview_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
                    }
                }
            )
        },
        bottomBar = {
            if (previewState is PdfPreviewState.Ready) {
                Surface(
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { saveJson() },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("export_json_device_button")
                        ) {
                            Text(".json")
                        }
                        OutlinedButton(
                            onClick = { savePdf() },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_pdf_device_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Zapisz PDF")
                        }
                        Button(
                            onClick = {
                                val opened = DesktopPlatform.openFileExternally(previewState.file)
                                if (!opened) {
                                    scope.launch { snackbarHostState.showSnackbar("Nie udało się otworzyć pliku PDF.") }
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("share_pdf_button")
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Otwórz PDF")
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            when (previewState) {
                PdfPreviewState.Idle,
                PdfPreviewState.Generating -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text("Generowanie dokumentu A4 PDF...")
                        }
                    }
                }
                is PdfPreviewState.Error -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = previewState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(24.dp)
                        )
                    }
                }
                is PdfPreviewState.Ready -> {
                    LazyColumn(
                        modifier = Modifier
                            .widthIn(max = 680.dp)
                            .fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (!previewState.fitReport.fitsWithinMaxPages) {
                            item {
                                Surface(
                                    color = ErrorCrimsonContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = ErrorCrimson)
                                        Text(
                                            text = "Dokument przekroczył limit 4 stron A4 (${previewState.fitReport.pageCount} str.). Wyeksportowano pierwsze 4 strony (pominięto ${previewState.fitReport.droppedItemsCount} pozycji).",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = ErrorCrimson
                                        )
                                    }
                                }
                            }
                        }

                        itemsIndexed(previewState.pages) { index, bitmap ->
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Strona ${index + 1} z ${previewState.pages.size} • A4 (210 × 297 mm)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(PlanPdfGenerator.A4_WIDTH.toFloat() / PlanPdfGenerator.A4_HEIGHT.toFloat()),
                                    shape = RoundedCornerShape(8.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Image(
                                        bitmap = bitmap,
                                        contentDescription = "Podgląd strony ${index + 1} planu A4 PDF",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
