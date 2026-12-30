package com.trinityutility.app.plan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Church
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Church
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.trinityutility.core.module.UtilityModule
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.plan.data.ImportPlanOutcome
import com.trinityutility.plan.ui.MainViewModel
import com.trinityutility.plan.ui.components.StartupMenuDialog
import com.trinityutility.plan.ui.screens.CreatePlanDialog
import com.trinityutility.plan.ui.screens.DocumentCanvasEditorScreen
import com.trinityutility.plan.ui.screens.ParishSettingsScreen
import com.trinityutility.plan.ui.screens.PdfPreviewScreen
import com.trinityutility.plan.ui.screens.PlansListScreen
import kotlinx.coroutines.launch
import java.io.File

/** Wewnętrzna nawigacja modułu Plan miesiąca (zastępuje androidx.navigation z Androida). */
private sealed interface PlanRoute {
    data object Plans : PlanRoute
    data object Parish : PlanRoute
    data class Editor(val planId: Long) : PlanRoute
    data class Preview(val planId: Long) : PlanRoute
}

/**
 * Moduł „Plan miesiąca” – port funkcjonalności aplikacji Android na desktop.
 * Udostępnia listę planów, edytor bloków, ustawienia parafii, podgląd PDF,
 * import/eksport JSON oraz pobieranie hasła miesiąca z biblianacodzien.pl.
 */
class PlanModule : UtilityModule {
    override val id: String = "plan"
    override val title: String = "Plan miesiąca"
    override val description: String = "Kalendarz parafialny, nabożeństwa i wydarzenia miesiąca."
    override val icon = Icons.Outlined.CalendarMonth

    @Composable
    override fun Content(modifier: Modifier) {
        val viewModel = remember {
            val baseDir = DesktopPlatform.appDataDir()
            val dataDir = File(baseDir, "plan").apply { if (!exists()) mkdirs() }
            MainViewModel.create(dataDir, DesktopPlatform.cacheDir())
        }
        DisposableEffect(viewModel) {
            onDispose { viewModel.close() }
        }
        PlanModuleContent(viewModel, modifier)
    }
}

@Composable
private fun PlanModuleContent(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val plans by viewModel.plans.collectAsState()
    val parishSettings by viewModel.parishSettings.collectAsState()
    val churches by viewModel.churchLocations.collectAsState()
    val quoteUiState by viewModel.quoteUiState.collectAsState()
    val pdfPreviewState by viewModel.pdfPreviewState.collectAsState()

    var route by remember { mutableStateOf<PlanRoute>(PlanRoute.Plans) }
    var showStartupMenu by remember { mutableStateOf(true) }
    var showStartupCreateDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun startImport() {
        val file = DesktopPlatform.openFile("Import planu z pliku JSON", listOf("json")) ?: return
        viewModel.importPlanFromFile(file) { outcome ->
            when (outcome) {
                is ImportPlanOutcome.Success -> {
                    showStartupMenu = false
                    route = PlanRoute.Editor(outcome.planId)
                    val msg = if (outcome.skippedCount > 0) {
                        "Zaimportowano: ${outcome.monthYearTitle} (pominięto ${outcome.skippedCount} wpisów ponad 42 pola)."
                    } else {
                        "Zaimportowano plan: ${outcome.monthYearTitle}"
                    }
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
                is ImportPlanOutcome.Error -> {
                    scope.launch { snackbarHostState.showSnackbar(outcome.message) }
                }
            }
        }
    }

    val showTopLevelNav = route == PlanRoute.Plans || route == PlanRoute.Parish

    Box(modifier = modifier.fillMaxSize()) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        NavigationRailItem(
                            selected = route == PlanRoute.Plans,
                            onClick = { route = PlanRoute.Plans },
                            icon = {
                                Icon(
                                    imageVector = if (route == PlanRoute.Plans) Icons.Filled.CalendarMonth else Icons.Outlined.CalendarMonth,
                                    contentDescription = "Plany"
                                )
                            },
                            label = { Text("Plany") },
                            modifier = Modifier.testTag("nav_plans_tab")
                        )
                        NavigationRailItem(
                            selected = route == PlanRoute.Parish,
                            onClick = { route = PlanRoute.Parish },
                            icon = {
                                Icon(
                                    imageVector = if (route == PlanRoute.Parish) Icons.Filled.Church else Icons.Outlined.Church,
                                    contentDescription = "Parafia"
                                )
                            },
                            label = { Text("Parafia") },
                            modifier = Modifier.testTag("nav_parish_tab")
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    when (val current = route) {
                        PlanRoute.Plans -> {
                            PlansListScreen(
                                plans = plans,
                                parishSettings = parishSettings,
                                analyzeFit = { plan -> viewModel.analyzePlanFit(plan, parishSettings) },
                                onCreatePlan = { year, month ->
                                    viewModel.createPlan(year, month) { id ->
                                        route = PlanRoute.Editor(id)
                                    }
                                },
                                onLoadExamplePlan = {
                                    viewModel.loadExampleListopad2026 { id ->
                                        route = PlanRoute.Editor(id)
                                    }
                                },
                                onImportJson = { startImport() },
                                onSelectFontStyle = { fontStyle ->
                                    viewModel.updatePlanFontStyle(fontStyle)
                                },
                                onOpenPlan = { id -> route = PlanRoute.Editor(id) },
                                onPreviewPdf = { id -> route = PlanRoute.Preview(id) },
                                onDeletePlan = { id -> viewModel.deletePlan(id) }
                            )
                        }

                        PlanRoute.Parish -> {
                            ParishSettingsScreen(
                                parishSettings = parishSettings,
                                churches = churches,
                                onSaveSettings = { viewModel.saveParishSettings(it) },
                                onSaveChurch = { viewModel.saveChurchLocation(it) },
                                onDeleteChurch = { viewModel.deleteChurchLocation(it) }
                            )
                        }

                        is PlanRoute.Editor -> {
                            val planId = current.planId
                            val planWithDetails by remember(planId) { viewModel.observePlan(planId) }
                                .collectAsState(initial = null)

                            DocumentCanvasEditorScreen(
                                planWithDetails = planWithDetails,
                                parishSettings = parishSettings,
                                churches = churches,
                                quoteUiState = quoteUiState,
                                analyzeFit = { plan -> viewModel.analyzePlanFit(plan, parishSettings) },
                                onBack = { route = PlanRoute.Plans },
                                onPreviewPdf = { id -> route = PlanRoute.Preview(id) },
                                onUpdatePlan = { viewModel.updatePlan(it) },
                                onFetchBibleQuote = { viewModel.fetchBibleQuote(it) },
                                onApplyCapturedQuote = { plan, text, ref ->
                                    viewModel.applyCapturedQuote(plan, text, ref)
                                },
                                onResetQuoteState = { viewModel.resetQuoteUiState() },
                                onAddDefaultService = { pId, pageIdx, slotIdx ->
                                    viewModel.addDefaultServiceAt(pId, pageIdx, slotIdx)
                                },
                                onAddHeader = { pId, pageIdx, slotIdx, kind, title, subtitle ->
                                    viewModel.addHeaderAt(pId, pageIdx, slotIdx, kind, title, subtitle)
                                },
                                onAddEvent = { pId, pageIdx, slotIdx, subSlotIdx ->
                                    viewModel.addEventAt(pId, pageIdx, slotIdx, subSlotIdx)
                                },
                                onSaveBlock = { viewModel.saveBlock(it) },
                                onDuplicateBlock = { block, onResult ->
                                    viewModel.duplicateBlock(block, onResult)
                                },
                                onMoveOrSwapBlock = { pId, blockId, toP, toS, toSub ->
                                    viewModel.moveOrSwapBlock(pId, blockId, toP, toS, toSub)
                                },
                                onDeleteBlock = { pId, bId ->
                                    viewModel.deleteBlock(pId, bId)
                                }
                            )
                        }

                        is PlanRoute.Preview -> {
                            val planId = current.planId
                            val planWithDetails by remember(planId) { viewModel.observePlan(planId) }
                                .collectAsState(initial = null)

                            PdfPreviewScreen(
                                planWithDetails = planWithDetails,
                                parishSettings = parishSettings,
                                previewState = pdfPreviewState,
                                onRenderPreview = { plan, settings ->
                                    viewModel.renderPdfPreview(plan, settings)
                                },
                                onBack = { route = PlanRoute.Editor(planId) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showStartupMenu) {
        StartupMenuDialog(
            lastPlan = plans.firstOrNull(),
            selectedFontStyle = parishSettings.resolvedFontStyle(),
            onSelectFontStyle = { fontStyle -> viewModel.updatePlanFontStyle(fontStyle) },
            onNewPlan = {
                showStartupMenu = false
                showStartupCreateDialog = true
            },
            onContinueLastPlan = {
                viewModel.continueLastPlan(
                    onFound = { id ->
                        showStartupMenu = false
                        route = PlanRoute.Editor(id)
                    },
                    onEmpty = { showStartupMenu = false }
                )
            },
            onLoadPlan = {
                showStartupMenu = false
                route = PlanRoute.Plans
            },
            onImportJson = {
                showStartupMenu = false
                startImport()
            },
            onDismiss = { showStartupMenu = false }
        )
    }

    if (showStartupCreateDialog) {
        CreatePlanDialog(
            onDismiss = { showStartupCreateDialog = false },
            onConfirm = { year, month ->
                showStartupCreateDialog = false
                viewModel.createPlan(year, month) { id -> route = PlanRoute.Editor(id) }
            }
        )
    }
}
