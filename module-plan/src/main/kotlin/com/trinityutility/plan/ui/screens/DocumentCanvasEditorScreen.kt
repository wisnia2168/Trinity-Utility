package com.trinityutility.plan.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.trinityutility.core.platform.DesktopPlatform
import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.ChurchLocationEntity
import com.trinityutility.plan.data.DocumentBlockEntity
import com.trinityutility.plan.data.MonthlyPlanEntity
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.PlanWithDetails
import com.trinityutility.plan.data.TemplateGrid
import com.trinityutility.plan.domain.PlanJsonExporter
import com.trinityutility.plan.domain.PolishCalendar
import com.trinityutility.plan.pdf.PdfFitReport
import com.trinityutility.plan.pdf.PlanPdfGenerator
import com.trinityutility.plan.pdf.TemplateAssetLoader
import com.trinityutility.plan.ui.QuoteUiState
import com.trinityutility.plan.ui.components.A4FitBadge
import com.trinityutility.plan.ui.components.BibleQuoteWebSheet
import com.trinityutility.plan.ui.theme.AlabasterSurface
import com.trinityutility.plan.ui.theme.CharcoalInk
import com.trinityutility.plan.ui.theme.ErrorCrimson
import com.trinityutility.plan.ui.theme.LeagueSpartanFontFamily
import com.trinityutility.plan.ui.theme.LiturgicalBrass
import com.trinityutility.plan.ui.theme.LiturgicalNavy
import com.trinityutility.plan.ui.theme.LiturgicalNavySoft
import com.trinityutility.plan.ui.theme.MutedStoneInk
import com.trinityutility.plan.ui.theme.StoneOutline
import com.trinityutility.plan.ui.theme.toComposeFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private data class DragSession(
    val block: DocumentBlockEntity,
    val pointerInRoot: Offset
)

private data class DropTarget(
    val pageIndex: Int,
    val slotIndex: Int,
    val subSlotIndex: Int,
    val isHalfSlot: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentCanvasEditorScreen(
    planWithDetails: PlanWithDetails?,
    parishSettings: ParishSettingsEntity,
    churches: List<ChurchLocationEntity>,
    quoteUiState: QuoteUiState,
    analyzeFit: (PlanWithDetails) -> PdfFitReport,
    onBack: () -> Unit,
    onPreviewPdf: (Long) -> Unit,
    onUpdatePlan: (MonthlyPlanEntity) -> Unit,
    onFetchBibleQuote: (MonthlyPlanEntity) -> Unit,
    onApplyCapturedQuote: (MonthlyPlanEntity, String, String) -> Unit,
    onResetQuoteState: () -> Unit,
    onAddDefaultService: (planId: Long, pageIndex: Int, slotIndex: Int) -> Unit,
    onAddHeader: (planId: Long, pageIndex: Int, slotIndex: Int, kind: BlockKind, title: String, subtitle: String) -> Unit,
    onAddEvent: (planId: Long, pageIndex: Int, slotIndex: Int, subSlotIndex: Int) -> Unit,
    onSaveBlock: (DocumentBlockEntity) -> Unit,
    onDuplicateBlock: (DocumentBlockEntity, (Boolean) -> Unit) -> Unit,
    onMoveOrSwapBlock: (planId: Long, blockId: Long, toPage: Int, toSlot: Int, toSubSlot: Int) -> Unit,
    onDeleteBlock: (planId: Long, blockId: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (planWithDetails == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val plan = planWithDetails.plan
    val planFontFamily = remember(parishSettings.planFontStyle) {
        parishSettings.resolvedFontStyle().toComposeFontFamily()
    }
    val fitReport = remember(planWithDetails, parishSettings) { analyzeFit(planWithDetails) }
    val scrollState = rememberScrollState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun exportJson() {
        val target = DesktopPlatform.saveFile(
            title = "Zapisz plan jako JSON",
            suggestedName = PlanJsonExporter.suggestedFileName(plan.year, plan.month),
            extension = "json"
        ) ?: return
        try {
            val jsonText = PlanJsonExporter.exportToJson(planWithDetails, parishSettings)
            target.writeText(jsonText, Charsets.UTF_8)
            scope.launch { snackbarHostState.showSnackbar("Zapisano plik .json.") }
        } catch (_: Exception) {
            scope.launch { snackbarHostState.showSnackbar("Nie udało się zapisać pliku .json.") }
        }
    }

    var addTargetSlot by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var headerTargetSlot by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var editingBlock by remember { mutableStateOf<DocumentBlockEntity?>(null) }
    var showHeroDialog by remember { mutableStateOf(false) }
    var showWebQuoteSheet by remember { mutableStateOf(false) }

    val slotBoundsInRoot = remember { mutableStateMapOf<Pair<Int, Int>, Rect>() }
    val subSlotBoundsInRoot = remember { mutableStateMapOf<Triple<Int, Int, Int>, Rect>() }
    var containerBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    var dragSession by remember { mutableStateOf<DragSession?>(null) }
    var hoveredDropTarget by remember { mutableStateOf<DropTarget?>(null) }

    fun findDropTarget(draggedBlock: DocumentBlockEntity, pointerInRoot: Offset): DropTarget? {
        val isDraggingEvent = draggedBlock.kind().isHalfSlot()
        if (isDraggingEvent) {
            val hitHalf = subSlotBoundsInRoot.entries.firstOrNull { (key, rect) ->
                val (p, s, _) = key
                val atSlot = planWithDetails.blocksAt(p, s)
                atSlot.any { it.kind().isHalfSlot() } && rect.contains(pointerInRoot)
            }?.key
            if (hitHalf != null) {
                return DropTarget(hitHalf.first, hitHalf.second, hitHalf.third, isHalfSlot = true)
            }

            val hitSlot = slotBoundsInRoot.entries.firstOrNull { (_, rect) ->
                rect.contains(pointerInRoot)
            } ?: return null
            val (p, s) = hitSlot.key
            val rect = hitSlot.value
            val atSlot = planWithDetails.blocksAt(p, s)
            return when {
                atSlot.isEmpty() || atSlot.any { it.kind().isHalfSlot() } -> {
                    val sub = if (pointerInRoot.y < rect.center.y) 0 else 1
                    DropTarget(p, s, sub, isHalfSlot = true)
                }
                else -> {
                    val sourceSiblings = planWithDetails.blocksAt(draggedBlock.pageIndex, draggedBlock.slotIndex)
                    if (sourceSiblings.size <= 1) {
                        DropTarget(p, s, 0, isHalfSlot = false)
                    } else {
                        null
                    }
                }
            }
        } else {
            val hitSlot = slotBoundsInRoot.entries.firstOrNull { (_, rect) ->
                rect.contains(pointerInRoot)
            }?.key ?: return null
            val atSlot = planWithDetails.blocksAt(hitSlot.first, hitSlot.second)
            return if (atSlot.size <= 1) {
                DropTarget(hitSlot.first, hitSlot.second, 0, isHalfSlot = false)
            } else {
                null
            }
        }
    }

    fun triggerDuplicate(block: DocumentBlockEntity) {
        onDuplicateBlock(block) { ok ->
            scope.launch {
                if (!ok) {
                    snackbarHostState.showSnackbar("Wszystkie pola na 4 stronach są już zajęte.")
                } else {
                    snackbarHostState.showSnackbar("Zduplikowano bloczek na kolejne wolne pole.")
                }
            }
        }
    }

    LaunchedEffect(dragSession != null, dragSession?.pointerInRoot) {
        if (dragSession == null) return@LaunchedEffect
        val container = containerBoundsInRoot ?: return@LaunchedEffect
        val edgeZone = 110f
        while (dragSession != null) {
            val pointerY = dragSession?.pointerInRoot?.y ?: break
            val delta = when {
                pointerY < container.top + edgeZone -> -22f
                pointerY > container.bottom - edgeZone -> 22f
                else -> 0f
            }
            if (delta != 0f) {
                scrollState.scrollBy(delta)
                dragSession?.let { active ->
                    hoveredDropTarget = findDropTarget(active.block, active.pointerInRoot)
                }
            }
            delay(16L)
        }
    }

    LaunchedEffect(quoteUiState) {
        if (quoteUiState is QuoteUiState.NeedsWebSelection) {
            showWebQuoteSheet = true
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
                            text = PolishCalendar.monthYearTitle(plan.year, plan.month),
                            style = MaterialTheme.typography.titleLarge,
                            fontFamily = LeagueSpartanFontFamily,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            A4FitBadge(fitReport = fitReport)
                            Text(
                                text = "Przytrzymaj bloczek, aby przenieść",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("editor_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wstecz")
                    }
                },
                actions = {
                    Row(
                        modifier = Modifier.padding(end = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedButton(
                            onClick = { exportJson() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("editor_export_json_button")
                        ) {
                            Text(".json")
                        }
                        Button(
                            onClick = { onPreviewPdf(plan.id) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("editor_preview_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(innerPadding)
                .onGloballyPositioned { containerBoundsInRoot = it.boundsInRoot() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 8.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                for (pageIndex in 0 until TemplateGrid.PAGE_COUNT) {
                    val slotCount = TemplateGrid.slotCountForPage(pageIndex)
                    val isLastTemplatePage = pageIndex == TemplateGrid.PAGE_COUNT - 1

                    Column(
                        modifier = Modifier.widthIn(max = 680.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "Strona ${pageIndex + 1} / 4",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = LeagueSpartanFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 4.dp)
                        )

                        A4TemplatePageCard(
                            pageIndex = pageIndex,
                            slotCount = slotCount,
                            isLastTemplatePage = isLastTemplatePage,
                            planWithDetails = planWithDetails,
                            planFontFamily = planFontFamily,
                            draggedBlock = dragSession?.block,
                            hoveredTarget = hoveredDropTarget,
                            onHeroClick = { showHeroDialog = true },
                            onEmptySlotClick = { pIdx, sIdx ->
                                addTargetSlot = pIdx to sIdx
                            },
                            onEmptyHalfEventClick = { pIdx, sIdx, subIdx ->
                                onAddEvent(plan.id, pIdx, sIdx, subIdx)
                            },
                            onFilledBlockClick = { block ->
                                editingBlock = block
                            },
                            onQuickDuplicateBlock = { block ->
                                triggerDuplicate(block)
                            },
                            onQuickDeleteBlock = { block ->
                                onDeleteBlock(plan.id, block.id)
                            },
                            onRegisterSlotBounds = { pIdx, sIdx, rect ->
                                slotBoundsInRoot[pIdx to sIdx] = rect
                            },
                            onRegisterSubSlotBounds = { pIdx, sIdx, subIdx, rect ->
                                subSlotBoundsInRoot[Triple(pIdx, sIdx, subIdx)] = rect
                            },
                            onStartDrag = { block, rootPtr ->
                                dragSession = DragSession(block, rootPtr)
                                hoveredDropTarget = DropTarget(
                                    pageIndex = block.pageIndex,
                                    slotIndex = block.slotIndex,
                                    subSlotIndex = block.subSlotIndex,
                                    isHalfSlot = block.kind().isHalfSlot()
                                )
                            },
                            onUpdateDrag = { rootPtr ->
                                val active = dragSession
                                if (active != null) {
                                    val target = findDropTarget(active.block, rootPtr)
                                    dragSession = active.copy(pointerInRoot = rootPtr)
                                    hoveredDropTarget = target
                                }
                            },
                            onEndDrag = {
                                val active = dragSession
                                val target = hoveredDropTarget
                                dragSession = null
                                hoveredDropTarget = null
                                if (active != null && target != null) {
                                    val samePos = active.block.pageIndex == target.pageIndex &&
                                        active.block.slotIndex == target.slotIndex &&
                                        active.block.subSlotIndex == target.subSlotIndex
                                    if (!samePos) {
                                        onMoveOrSwapBlock(
                                            plan.id,
                                            active.block.id,
                                            target.pageIndex,
                                            target.slotIndex,
                                            target.subSlotIndex
                                        )
                                    }
                                }
                            },
                            onCancelDrag = {
                                dragSession = null
                                hoveredDropTarget = null
                            }
                        )
                    }
                }

                Spacer(Modifier.height(32.dp))
            }

            val activeDrag = dragSession
            val containerTopLeft = containerBoundsInRoot?.topLeft ?: Offset.Zero
            if (activeDrag != null) {
                val rel = activeDrag.pointerInRoot - containerTopLeft
                Surface(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (rel.x - 140f).roundToInt().coerceAtLeast(8),
                                y = (rel.y - 44f).roundToInt().coerceAtLeast(8)
                            )
                        }
                        .widthIn(max = 320.dp)
                        .alpha(0.94f),
                    shape = RoundedCornerShape(10.dp),
                    color = AlabasterSurface,
                    shadowElevation = 10.dp,
                    border = BorderStroke(2.dp, LiturgicalNavy)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.DragIndicator,
                            contentDescription = null,
                            tint = LiturgicalNavy,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = when (activeDrag.block.kind()) {
                                    BlockKind.SERVICE -> "${PolishCalendar.formatShortDate(activeDrag.block.dayOfMonth, plan.month)} • ${activeDrag.block.title}"
                                    BlockKind.EVENT -> "${PolishCalendar.formatEventDatePrefix(plan.year, plan.month, activeDrag.block.dayOfMonth, activeDrag.block.timeText)} — ${activeDrag.block.title}"
                                    else -> activeDrag.block.title
                                },
                                fontFamily = planFontFamily,
                                fontWeight = FontWeight.Medium,
                                style = MaterialTheme.typography.labelLarge,
                                color = CharcoalInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = hoveredDropTarget?.let { target ->
                                    if (target.isHalfSlot) {
                                        val halfLabel = if (target.subSlotIndex == 0) "górna połowa" else "dolna połowa"
                                        "Upuść: Str. ${target.pageIndex + 1}, Pole ${target.slotIndex + 1} ($halfLabel)"
                                    } else {
                                        "Upuść na Stronę ${target.pageIndex + 1}, Pole ${target.slotIndex + 1}"
                                    }
                                } ?: "Przeciągnij nad wybrane pole",
                                fontFamily = LeagueSpartanFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = LiturgicalNavy
                            )
                        }
                    }
                }
            }
        }
    }

    addTargetSlot?.let { (pIdx, sIdx) ->
        val nearestHeader = remember(planWithDetails, pIdx, sIdx) {
            planWithDetails.findNearestHeaderAbove(pIdx, sIdx)
        }
        AddBlockChoiceDialog(
            nearestHeader = nearestHeader,
            onAddService = {
                addTargetSlot = null
                onAddDefaultService(plan.id, pIdx, sIdx)
            },
            onChooseHeader = {
                addTargetSlot = null
                headerTargetSlot = pIdx to sIdx
            },
            onAddEvent = {
                addTargetSlot = null
                onAddEvent(plan.id, pIdx, sIdx, 0)
            },
            onDismiss = { addTargetSlot = null }
        )
    }

    headerTargetSlot?.let { (pIdx, sIdx) ->
        HeaderChoiceDialog(
            year = plan.year,
            month = plan.month,
            churches = churches,
            settings = parishSettings,
            onSelectHeader = { kind, title, subtitle ->
                headerTargetSlot = null
                onAddHeader(plan.id, pIdx, sIdx, kind, title, subtitle)
            },
            onDismiss = { headerTargetSlot = null }
        )
    }

    editingBlock?.let { block ->
        EditBlockDialog(
            block = block,
            year = plan.year,
            month = plan.month,
            savedPastors = parishSettings.pastorsList(),
            onSave = { updated ->
                onSaveBlock(updated)
                editingBlock = null
            },
            onDuplicate = { updated ->
                onSaveBlock(updated)
                editingBlock = null
                triggerDuplicate(updated)
            },
            onDelete = { target ->
                onDeleteBlock(plan.id, target.id)
                editingBlock = null
            },
            onDismiss = { editingBlock = null }
        )
    }

    if (showHeroDialog) {
        HeroEditorDialog(
            plan = plan,
            quoteUiState = quoteUiState,
            onSave = { updated ->
                onUpdatePlan(updated)
                showHeroDialog = false
            },
            onFetchQuote = { targetPlan ->
                onFetchBibleQuote(targetPlan)
            },
            onOpenWebsite = { updatedDraft ->
                onUpdatePlan(updatedDraft)
                showHeroDialog = false
                showWebQuoteSheet = true
            },
            onDismiss = {
                showHeroDialog = false
                onResetQuoteState()
            }
        )
    }

    if (showWebQuoteSheet) {
        BibleQuoteWebSheet(
            year = plan.year,
            month = plan.month,
            onQuoteCaptured = { text, ref ->
                onApplyCapturedQuote(plan, text, ref)
                showWebQuoteSheet = false
                onResetQuoteState()
            },
            onDismiss = {
                showWebQuoteSheet = false
                onResetQuoteState()
            }
        )
    }
}

@Composable
private fun A4TemplatePageCard(
    pageIndex: Int,
    slotCount: Int,
    isLastTemplatePage: Boolean,
    planWithDetails: PlanWithDetails,
    planFontFamily: FontFamily,
    draggedBlock: DocumentBlockEntity?,
    hoveredTarget: DropTarget?,
    onHeroClick: () -> Unit,
    onEmptySlotClick: (Int, Int) -> Unit,
    onEmptyHalfEventClick: (Int, Int, Int) -> Unit,
    onFilledBlockClick: (DocumentBlockEntity) -> Unit,
    onQuickDuplicateBlock: (DocumentBlockEntity) -> Unit,
    onQuickDeleteBlock: (DocumentBlockEntity) -> Unit,
    onRegisterSlotBounds: (Int, Int, Rect) -> Unit,
    onRegisterSubSlotBounds: (Int, Int, Int, Rect) -> Unit,
    onStartDrag: (DocumentBlockEntity, Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit
) {
    val plan = planWithDetails.plan

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("template_page_${pageIndex + 1}"),
        shape = RoundedCornerShape(2.dp),
        color = Color.White,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, StoneOutline)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val cardWidth = maxWidth
            // Proportional scale matching exact A4 PDF coordinates (595 pts width)
            val pdfScale = cardWidth.value / PlanPdfGenerator.A4_WIDTH.toFloat()
            val sideMargin = cardWidth * (PlanPdfGenerator.MARGIN_X / PlanPdfGenerator.A4_WIDTH.toFloat())
            val titleColOffset = cardWidth * ((PlanPdfGenerator.DATE_COL_WIDTH + PlanPdfGenerator.COL_GAP_1) / PlanPdfGenerator.A4_WIDTH.toFloat())
            val pageBlocks = remember(planWithDetails.blocks, pageIndex) {
                planWithDetails.blocks.filter { it.pageIndex == pageIndex }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy((2f * pdfScale).dp)
            ) {
                TemplatePdfHeaderStrip(
                    pageIndex = pageIndex,
                    year = plan.year,
                    month = plan.month,
                    planFontFamily = planFontFamily
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy((1.5f * pdfScale).dp)
                ) {
                    if (pageIndex == 0) {
                        Box(modifier = Modifier.padding(horizontal = sideMargin)) {
                            TemplateHeroSection(
                                plan = plan,
                                planFontFamily = planFontFamily,
                                pdfScale = pdfScale,
                                titleColOffset = titleColOffset,
                                onClick = onHeroClick
                            )
                        }
                    }

                    for (slotIndex in 0 until slotCount) {
                        val blocksInSlot = pageBlocks
                            .filter { it.slotIndex == slotIndex }
                            .sortedWith(compareBy<DocumentBlockEntity> { it.subSlotIndex }.thenBy { it.id })
                        val isEventHalfSlotMode = blocksInSlot.any { it.kind().isHalfSlot() }
                        val nextBlocks = pageBlocks.filter { it.slotIndex == slotIndex + 1 }

                        if (isEventHalfSlotMode) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { coords ->
                                        onRegisterSlotBounds(pageIndex, slotIndex, coords.boundsInRoot())
                                    },
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                for (subSlot in 0..1) {
                                    val subBlock = blocksInSlot.firstOrNull { it.subSlotIndex == subSlot }
                                    val isHalfHovered = hoveredTarget?.pageIndex == pageIndex &&
                                        hoveredTarget.slotIndex == slotIndex &&
                                        hoveredTarget.subSlotIndex == subSlot
                                    val isBeingDragged = subBlock != null && subBlock.id == draggedBlock?.id

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Left free margin space: Duplicate button inline with half-entry
                                        Box(
                                            modifier = Modifier.width(sideMargin),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (subBlock != null) {
                                                InlineDuplicateButton(
                                                    sizeDp = 17.dp,
                                                    tapSizeDp = 22.dp,
                                                    iconSizeDp = 10.dp,
                                                    testTag = "quick_duplicate_p${pageIndex + 1}_s${slotIndex + 1}_h${subSlot + 1}",
                                                    onClick = { onQuickDuplicateBlock(subBlock) }
                                                )
                                            }
                                        }

                                        Box(modifier = Modifier.weight(1f)) {
                                            HalfEventSlotContainer(
                                                pageIndex = pageIndex,
                                                slotIndex = slotIndex,
                                                subSlotIndex = subSlot,
                                                block = subBlock,
                                                year = plan.year,
                                                month = plan.month,
                                                planFontFamily = planFontFamily,
                                                pdfScale = pdfScale,
                                                isHovered = isHalfHovered,
                                                isBeingDragged = isBeingDragged,
                                                onRegisterBounds = { rect ->
                                                    onRegisterSubSlotBounds(pageIndex, slotIndex, subSlot, rect)
                                                },
                                                onEmptyClick = { onEmptyHalfEventClick(pageIndex, slotIndex, subSlot) },
                                                onBlockClick = { if (subBlock != null) onFilledBlockClick(subBlock) },
                                                onStartDrag = { ptr -> if (subBlock != null) onStartDrag(subBlock, ptr) },
                                                onUpdateDrag = onUpdateDrag,
                                                onEndDrag = onEndDrag,
                                                onCancelDrag = onCancelDrag
                                            )
                                        }

                                        // Right free margin space: Red X in circle inline with half-entry
                                        Box(
                                            modifier = Modifier.width(sideMargin),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (subBlock != null) {
                                                InlineDeleteButton(
                                                    sizeDp = 17.dp,
                                                    tapSizeDp = 22.dp,
                                                    iconSizeDp = 10.dp,
                                                    testTag = "quick_delete_p${pageIndex + 1}_s${slotIndex + 1}_h${subSlot + 1}",
                                                    onClick = { onQuickDeleteBlock(subBlock) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            val block = blocksInSlot.firstOrNull()
                            val isLastServiceInGroup = block?.kind() == BlockKind.SERVICE &&
                                nextBlocks.none { it.kind() == BlockKind.SERVICE }
                            val matchingTarget = hoveredTarget?.takeIf {
                                it.pageIndex == pageIndex && it.slotIndex == slotIndex
                            }
                            val isBeingDragged = block != null && block.id == draggedBlock?.id

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.width(sideMargin),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (block != null) {
                                        InlineDuplicateButton(
                                            sizeDp = 20.dp,
                                            tapSizeDp = 30.dp,
                                            iconSizeDp = 11.dp,
                                            testTag = "quick_duplicate_p${pageIndex + 1}_s${slotIndex + 1}",
                                            onClick = { onQuickDuplicateBlock(block) }
                                        )
                                    }
                                }

                                Box(modifier = Modifier.weight(1f)) {
                                    TemplateSlotContainer(
                                        pageIndex = pageIndex,
                                        slotIndex = slotIndex,
                                        block = block,
                                        year = plan.year,
                                        month = plan.month,
                                        planFontFamily = planFontFamily,
                                        pdfScale = pdfScale,
                                        isLastServiceInGroup = isLastServiceInGroup,
                                        hoveredTarget = matchingTarget,
                                        isBeingDragged = isBeingDragged,
                                        onRegisterBounds = { rect ->
                                            onRegisterSlotBounds(pageIndex, slotIndex, rect)
                                        },
                                        onEmptyClick = { onEmptySlotClick(pageIndex, slotIndex) },
                                        onBlockClick = { if (block != null) onFilledBlockClick(block) },
                                        onStartDrag = { ptr -> if (block != null) onStartDrag(block, ptr) },
                                        onUpdateDrag = onUpdateDrag,
                                        onEndDrag = onEndDrag,
                                        onCancelDrag = onCancelDrag
                                    )
                                }

                                Box(
                                    modifier = Modifier.width(sideMargin),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (block != null) {
                                        InlineDeleteButton(
                                            sizeDp = 20.dp,
                                            tapSizeDp = 30.dp,
                                            iconSizeDp = 12.dp,
                                            testTag = "quick_delete_p${pageIndex + 1}_s${slotIndex + 1}",
                                            onClick = { onQuickDeleteBlock(block) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (!isLastTemplatePage) {
                        Spacer(Modifier.height((8f * pdfScale).dp))
                    }
                }

                if (isLastTemplatePage) {
                    TemplatePdfFooterStrip()
                }
            }
        }
    }
}

@Composable
private fun InlineDuplicateButton(
    sizeDp: Dp,
    tapSizeDp: Dp,
    iconSizeDp: Dp,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(tapSizeDp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(Color.White)
                .border(1.dp, LiturgicalNavy.copy(alpha = 0.75f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ContentCopy,
                contentDescription = "Duplikuj bloczek",
                tint = LiturgicalNavy,
                modifier = Modifier.size(iconSizeDp)
            )
        }
    }
}

@Composable
private fun InlineDeleteButton(
    sizeDp: Dp,
    tapSizeDp: Dp,
    iconSizeDp: Dp,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(tapSizeDp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(sizeDp)
                .clip(CircleShape)
                .background(ErrorCrimson),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Usuń bloczek",
                tint = Color.White,
                modifier = Modifier.size(iconSizeDp)
            )
        }
    }
}

@Composable
private fun TemplatePdfHeaderStrip(
    pageIndex: Int,
    year: Int,
    month: Int,
    planFontFamily: FontFamily
) {
    val headerBitmap by produceState<ImageBitmap?>(initialValue = null, pageIndex) {
        value = TemplateAssetLoader.loadHeaderStrip(pageIndex, scale = 2f)
    }
    val headerPts = if (pageIndex == 0) {
        TemplateAssetLoader.HEADER_HEIGHT_PAGE_1_PT
    } else {
        TemplateAssetLoader.HEADER_HEIGHT_OTHER_PT
    }
    val aspect = PlanPdfGenerator.A4_WIDTH.toFloat() / headerPts

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .background(Color.White)
    ) {
        val cardWidth = maxWidth
        val stripHeight = maxHeight

        headerBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = "Nagłówek szablonu strony ${pageIndex + 1}",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }

        if (pageIndex > 0) {
            val patchLeft = cardWidth * (TemplateAssetLoader.BADGE_PATCH_LEFT_PT / PlanPdfGenerator.A4_WIDTH)
            val patchTop = stripHeight * (TemplateAssetLoader.BADGE_PATCH_TOP_PT / headerPts)
            val patchWidth = cardWidth * ((TemplateAssetLoader.BADGE_PATCH_RIGHT_PT - TemplateAssetLoader.BADGE_PATCH_LEFT_PT) / PlanPdfGenerator.A4_WIDTH)
            val patchHeight = stripHeight * ((TemplateAssetLoader.BADGE_PATCH_BOTTOM_PT - TemplateAssetLoader.BADGE_PATCH_TOP_PT) / headerPts)
            val rightInset = cardWidth * ((TemplateAssetLoader.BADGE_PATCH_RIGHT_PT - TemplateAssetLoader.BADGE_RIGHT_X_PT) / PlanPdfGenerator.A4_WIDTH)
            val scaledFontSp = (cardWidth.value * (10.2f / PlanPdfGenerator.A4_WIDTH)).sp

            Box(
                modifier = Modifier
                    .offset(x = patchLeft, y = patchTop)
                    .size(width = patchWidth, height = patchHeight)
                    .background(Color.White)
                    .padding(end = rightInset),
                contentAlignment = Alignment.CenterEnd
            ) {
                Text(
                    text = PolishCalendar.monthYearHeaderUpper(year, month),
                    fontFamily = planFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = scaledFontSp,
                    letterSpacing = 0.8.sp,
                    color = Color(0xFF705334),
                    maxLines = 1,
                    textAlign = TextAlign.End
                )
            }
        }
    }
}

@Composable
private fun TemplatePdfFooterStrip() {
    val footerBitmap by produceState<ImageBitmap?>(initialValue = null) {
        value = TemplateAssetLoader.loadPage4FooterStrip(scale = 2f)
    }
    val footerPts = PlanPdfGenerator.A4_HEIGHT - TemplateAssetLoader.FOOTER_TOP_PAGE_4_PT
    val aspect = PlanPdfGenerator.A4_WIDTH.toFloat() / footerPts

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspect)
            .background(Color.White)
    ) {
        footerBitmap?.let { bmp ->
            Image(
                bitmap = bmp,
                contentDescription = "Stopka parafialna szablonu",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun TemplateHeroSection(
    plan: MonthlyPlanEntity,
    planFontFamily: FontFamily,
    pdfScale: Float,
    titleColOffset: Dp,
    onClick: () -> Unit
) {
    // Matches exact PDF drawHero layout: Month name (26pt Bold) at TITLE_COL_X, right-aligned quote (14pt Medium)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 40.dp)
            .clickable(onClick = onClick)
            .testTag("template_hero_box")
            .padding(top = (2f * pdfScale).dp, bottom = (4f * pdfScale).dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = titleColOffset),
            verticalArrangement = Arrangement.spacedBy((4f * pdfScale).dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = PolishCalendar.monthYearTitle(plan.year, plan.month),
                    fontFamily = planFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = (PlanPdfGenerator.FONT_SIZE_MONTH_TITLE * pdfScale).sp,
                    lineHeight = ((PlanPdfGenerator.FONT_SIZE_MONTH_TITLE + 4f) * pdfScale).sp,
                    color = Color(0xFF181818),
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = "Edytuj miesiąc i biblijne hasło miesiąca",
                    tint = LiturgicalBrass.copy(alpha = 0.7f),
                    modifier = Modifier.size(15.dp)
                )
            }

            if (plan.quoteText.isNotBlank()) {
                Text(
                    text = plan.quoteText.trim(),
                    fontFamily = planFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                    lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 3f) * pdfScale).sp,
                    color = Color(0xFF181818),
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
                if (plan.quoteReference.isNotBlank()) {
                    Text(
                        text = plan.quoteReference.trim(),
                        fontFamily = planFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                        lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 2f) * pdfScale).sp,
                        color = Color(0xFF181818),
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            } else {
                Text(
                    text = "Dotknij, aby ustawić miesiąc i biblijne hasło miesiąca (biblianacodzien.pl)",
                    fontFamily = planFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                    color = MutedStoneInk,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun HalfEventSlotContainer(
    pageIndex: Int,
    slotIndex: Int,
    subSlotIndex: Int,
    block: DocumentBlockEntity?,
    year: Int,
    month: Int,
    planFontFamily: FontFamily,
    pdfScale: Float,
    isHovered: Boolean,
    isBeingDragged: Boolean,
    onRegisterBounds: (Rect) -> Unit,
    onEmptyClick: () -> Unit,
    onBlockClick: () -> Unit,
    onStartDrag: (Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit
) {
    var slotBounds by remember { mutableStateOf<Rect?>(null) }
    var slotCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // localToRoot działa także wtedy, gdy slot przewinął się poza widoczny obszar
    // (boundsInRoot jest wtedy przycinane do zera i nie nadaje się do wyznaczania pozycji kursora).
    fun toRootOffset(local: Offset): Offset =
        runCatching { slotCoordinates?.takeIf { it.isAttached }?.localToRoot(local) }.getOrNull()
            ?: ((slotBounds?.topLeft ?: Offset.Zero) + local)

    val highlightBg by animateColorAsState(
        targetValue = when {
            isHovered -> LiturgicalNavySoft.copy(alpha = 0.72f)
            block == null -> Color(0xFFFAF9F5)
            else -> Color.White
        },
        label = "half_slot_bg"
    )
    val borderColor = if (isHovered) LiturgicalNavy else StoneOutline

    val dragModifier = if (block != null) {
        Modifier.pointerInput(block.id, pageIndex, slotIndex, subSlotIndex) {
            detectDragGesturesAfterLongPress(
                onDragStart = { localOffset ->
                    onStartDrag(toRootOffset(localOffset))
                },
                onDrag = { change, _ ->
                    change.consume()
                    onUpdateDrag(toRootOffset(change.position))
                },
                onDragEnd = { onEndDrag() },
                onDragCancel = { onCancelDrag() }
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 20.dp)
            .onGloballyPositioned { coords ->
                slotCoordinates = coords
                val rect = coords.boundsInRoot()
                slotBounds = rect
                onRegisterBounds(rect)
            }
            .then(dragModifier)
            .background(highlightBg, RoundedCornerShape(5.dp))
            .drawBehind {
                val stroke = if (block == null || isHovered) {
                    Stroke(
                        width = if (isHovered) 2.dp.toPx() else 0.9.dp.toPx(),
                        pathEffect = if (isHovered) null else PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f)
                    )
                } else {
                    Stroke(width = 0.85.dp.toPx())
                }
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                    style = stroke
                )
            }
            .clickable(onClick = if (block == null) onEmptyClick else onBlockClick)
            .alpha(if (isBeingDragged) 0.32f else 1f)
            .testTag("slot_p${pageIndex + 1}_s${slotIndex + 1}_h${subSlotIndex + 1}")
            .padding(horizontal = if (block != null) 4.dp else 6.dp, vertical = 0.5.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        if (block == null) {
            val halfLabel = if (subSlotIndex == 0) "górna połowa" else "dolna połowa"
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 1.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    tint = if (isHovered) LiturgicalNavy else MutedStoneInk,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = if (isHovered) {
                        "Upuść wpis tutaj ($halfLabel)"
                    } else {
                        "Dodaj wpis ($halfLabel pola ${slotIndex + 1})"
                    },
                    fontFamily = LeagueSpartanFontFamily,
                    fontWeight = if (isHovered) FontWeight.SemiBold else FontWeight.Medium,
                    fontSize = 9.5.sp,
                    color = if (isHovered) LiturgicalNavy else MutedStoneInk
                )
            }
        } else {
            RenderedBlockPdfPreview(
                block = block,
                year = year,
                month = month,
                planFontFamily = planFontFamily,
                pdfScale = pdfScale,
                isLastServiceInGroup = false
            )
        }
    }
}

@Composable
private fun TemplateSlotContainer(
    pageIndex: Int,
    slotIndex: Int,
    block: DocumentBlockEntity?,
    year: Int,
    month: Int,
    planFontFamily: FontFamily,
    pdfScale: Float,
    isLastServiceInGroup: Boolean,
    hoveredTarget: DropTarget?,
    isBeingDragged: Boolean,
    onRegisterBounds: (Rect) -> Unit,
    onEmptyClick: () -> Unit,
    onBlockClick: () -> Unit,
    onStartDrag: (Offset) -> Unit,
    onUpdateDrag: (Offset) -> Unit,
    onEndDrag: () -> Unit,
    onCancelDrag: () -> Unit
) {
    var slotBounds by remember { mutableStateOf<Rect?>(null) }
    var slotCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // localToRoot działa także wtedy, gdy slot przewinął się poza widoczny obszar
    // (boundsInRoot jest wtedy przycinane do zera i nie nadaje się do wyznaczania pozycji kursora).
    fun toRootOffset(local: Offset): Offset =
        runCatching { slotCoordinates?.takeIf { it.isAttached }?.localToRoot(local) }.getOrNull()
            ?: ((slotBounds?.topLeft ?: Offset.Zero) + local)
    val isFullHovered = hoveredTarget != null && !hoveredTarget.isHalfSlot
    val isHalfSplitHovered = block == null && hoveredTarget != null && hoveredTarget.isHalfSlot

    val highlightBg by animateColorAsState(
        targetValue = when {
            isFullHovered -> LiturgicalNavySoft.copy(alpha = 0.65f)
            block == null -> Color(0xFFFAF9F5)
            else -> Color.White
        },
        label = "slot_bg"
    )
    val borderColor = if (isFullHovered) LiturgicalNavy else StoneOutline

    val dragModifier = if (block != null) {
        Modifier.pointerInput(block.id, pageIndex, slotIndex) {
            detectDragGesturesAfterLongPress(
                onDragStart = { localOffset ->
                    onStartDrag(toRootOffset(localOffset))
                },
                onDrag = { change, _ ->
                    change.consume()
                    onUpdateDrag(toRootOffset(change.position))
                },
                onDragEnd = { onEndDrag() },
                onDragCancel = { onCancelDrag() }
            )
        }
    } else {
        Modifier
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 38.dp)
            .onGloballyPositioned { coords ->
                slotCoordinates = coords
                val rect = coords.boundsInRoot()
                slotBounds = rect
                onRegisterBounds(rect)
            }
            .then(dragModifier)
            .background(highlightBg, RoundedCornerShape(6.dp))
            .drawBehind {
                // Dashed outline on empty/hovered fields, solid outline on filled blocks (editor only)
                val stroke = if (block == null || isFullHovered) {
                    Stroke(
                        width = if (isFullHovered) 2.2.dp.toPx() else 1.dp.toPx(),
                        pathEffect = if (isFullHovered || isHalfSplitHovered) null else PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                } else {
                    Stroke(width = 0.85.dp.toPx())
                }
                drawRoundRect(
                    color = borderColor,
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                    style = stroke
                )
            }
            .clickable(onClick = if (block == null) onEmptyClick else onBlockClick)
            .alpha(if (isBeingDragged) 0.32f else 1f)
            .testTag("slot_p${pageIndex + 1}_s${slotIndex + 1}")
            .padding(
                horizontal = if (block != null || isHalfSplitHovered) 4.dp else 8.dp,
                vertical = 1.dp
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        if (block == null) {
            if (isHalfSplitHovered && hoveredTarget != null) {
                val targetSub = hoveredTarget.subSlotIndex
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    for (sub in 0..1) {
                        val activeHalf = sub == targetSub
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(18.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(
                                    if (activeHalf) LiturgicalNavySoft.copy(alpha = 0.85f)
                                    else Color(0xFFF3F1EC)
                                )
                                .border(
                                    width = if (activeHalf) 1.8.dp else 0.7.dp,
                                    color = if (activeHalf) LiturgicalNavy else StoneOutline.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(4.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (activeHalf) {
                                    if (sub == 0) "Górna połowa — upuść tutaj" else "Dolna połowa — upuść tutaj"
                                } else {
                                    if (sub == 0) "Górna połowa" else "Dolna połowa"
                                },
                                fontFamily = LeagueSpartanFontFamily,
                                fontWeight = if (activeHalf) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 9.5.sp,
                                color = if (activeHalf) LiturgicalNavy else MutedStoneInk
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        tint = if (isFullHovered) LiturgicalNavy else MutedStoneInk,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isFullHovered) {
                            "Upuść bloczek tutaj (Pole ${slotIndex + 1})"
                        } else {
                            "Pole ${slotIndex + 1} — dotknij, aby dodać bloczek"
                        },
                        fontFamily = LeagueSpartanFontFamily,
                        fontWeight = if (isFullHovered) FontWeight.SemiBold else FontWeight.Medium,
                        fontSize = 11.sp,
                        color = if (isFullHovered) LiturgicalNavy else MutedStoneInk
                    )
                }
            }
        } else {
            RenderedBlockPdfPreview(
                block = block,
                year = year,
                month = month,
                planFontFamily = planFontFamily,
                pdfScale = pdfScale,
                isLastServiceInGroup = isLastServiceInGroup
            )
        }
    }
}

@Composable
private fun RenderedBlockPdfPreview(
    block: DocumentBlockEntity,
    year: Int,
    month: Int,
    planFontFamily: FontFamily,
    pdfScale: Float,
    isLastServiceInGroup: Boolean
) {
    val ink = Color(0xFF181818)
    val muted = Color(0xFF55524E)
    val ruleLight = Color(0xFFA0A0A0)

    when (block.kind()) {
        BlockKind.HEADER_CHURCH -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = (2f * pdfScale).dp, bottom = (3f * pdfScale).dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = block.title,
                    fontFamily = planFontFamily,
                    fontSize = (PlanPdfGenerator.FONT_SIZE_HEADER * pdfScale).sp,
                    lineHeight = ((PlanPdfGenerator.FONT_SIZE_HEADER + 1.5f) * pdfScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                    textAlign = TextAlign.Center
                )
                if (block.subtitle.isNotBlank()) {
                    Text(
                        text = block.subtitle,
                        fontFamily = planFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = (PlanPdfGenerator.FONT_SIZE_HEADER_SUBTITLE * pdfScale).sp,
                        lineHeight = ((PlanPdfGenerator.FONT_SIZE_HEADER_SUBTITLE + 1f) * pdfScale).sp,
                        color = muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        BlockKind.HEADER_CONCERTS, BlockKind.HEADER_MEETINGS -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = (2f * pdfScale).dp, bottom = (3f * pdfScale).dp)
            ) {
                Text(
                    text = block.title,
                    fontFamily = planFontFamily,
                    fontSize = (PlanPdfGenerator.FONT_SIZE_HEADER * pdfScale).sp,
                    lineHeight = ((PlanPdfGenerator.FONT_SIZE_HEADER + 1.5f) * pdfScale).sp,
                    fontWeight = FontWeight.Bold,
                    color = ink
                )
                if (block.subtitle.isNotBlank()) {
                    Text(
                        text = block.subtitle,
                        fontFamily = planFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = (PlanPdfGenerator.FONT_SIZE_HEADER_SUBTITLE * pdfScale).sp,
                        lineHeight = ((PlanPdfGenerator.FONT_SIZE_HEADER_SUBTITLE + 1f) * pdfScale).sp,
                        color = muted
                    )
                }
            }
        }

        BlockKind.SERVICE -> {
            // Exact proportional widths matching PlanPdfGenerator
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = if (isLastServiceInGroup) (3f * pdfScale).dp else 0.dp)
            ) {
                // Top bars matching PDF
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .weight(PlanPdfGenerator.DATE_COL_WIDTH)
                            .height((3.0f * pdfScale).dp.coerceAtLeast(1.8.dp))
                            .background(ink)
                    )
                    Spacer(Modifier.weight(PlanPdfGenerator.COL_GAP_1))
                    Box(
                        modifier = Modifier
                            .weight(PlanPdfGenerator.TITLE_COL_WIDTH + PlanPdfGenerator.COL_GAP_2 + PlanPdfGenerator.SLOTS_COL_WIDTH)
                            .height((0.8f * pdfScale).dp.coerceAtLeast(0.6.dp))
                            .background(ruleLight)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = (2.5f * pdfScale).dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Column 1: Date (21pt Bold) + Weekday (14pt Medium)
                    Column(modifier = Modifier.weight(PlanPdfGenerator.DATE_COL_WIDTH)) {
                        Text(
                            text = PolishCalendar.formatShortDate(block.dayOfMonth, month),
                            fontFamily = planFontFamily,
                            fontSize = (PlanPdfGenerator.FONT_SIZE_SERVICE_DATE * pdfScale).sp,
                            lineHeight = ((PlanPdfGenerator.FONT_SIZE_SERVICE_DATE + 0.5f) * pdfScale).sp,
                            fontWeight = FontWeight.Bold,
                            color = ink
                        )
                        Text(
                            text = PolishCalendar.dayOfWeekPolish(year, month, block.dayOfMonth),
                            fontFamily = planFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                            lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 1f) * pdfScale).sp,
                            color = muted
                        )
                    }

                    Spacer(Modifier.weight(PlanPdfGenerator.COL_GAP_1))

                    // Column 2 (widened): Service Title & Subtitle (14pt Medium)
                    Column(modifier = Modifier.weight(PlanPdfGenerator.TITLE_COL_WIDTH)) {
                        Text(
                            text = block.title.ifBlank { "Nabożeństwo" },
                            fontFamily = planFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                            lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 1.5f) * pdfScale).sp,
                            color = ink
                        )
                        if (block.subtitle.isNotBlank()) {
                            Text(
                                text = block.subtitle,
                                fontFamily = planFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                                lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 1.5f) * pdfScale).sp,
                                color = muted
                            )
                        }
                    }

                    Spacer(Modifier.weight(PlanPdfGenerator.COL_GAP_2))

                    // Column 3: Time subcolumn + vertically aligned Pastors & Note subcolumn
                    Column(
                        modifier = Modifier.weight(PlanPdfGenerator.SLOTS_COL_WIDTH),
                        verticalArrangement = Arrangement.spacedBy((1.5f * pdfScale).dp)
                    ) {
                        val slots = block.slots()
                        if (slots.isEmpty()) {
                            Text(
                                text = "—",
                                fontFamily = planFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                                color = muted
                            )
                        } else {
                            slots.forEach { slot ->
                                val pastorLines = slot.pastorsLines()
                                val hasNote = slot.note.isNotBlank()
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = slot.time.trim(),
                                        fontFamily = planFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                                        lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 1f) * pdfScale).sp,
                                        color = ink,
                                        maxLines = 1,
                                        modifier = Modifier.weight(PlanPdfGenerator.SLOT_TIME_COL_WIDTH)
                                    )
                                    Spacer(Modifier.weight(PlanPdfGenerator.SLOT_TIME_GAP))
                                    Column(
                                        modifier = Modifier
                                            .weight(PlanPdfGenerator.SLOT_DETAILS_COL_WIDTH)
                                            .padding(top = (0.8f * pdfScale).dp)
                                    ) {
                                        pastorLines.forEach { pastor ->
                                            Text(
                                                text = pastor,
                                                fontFamily = planFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = (PlanPdfGenerator.FONT_SIZE_CLERGY * pdfScale).sp,
                                                lineHeight = ((PlanPdfGenerator.FONT_SIZE_CLERGY + 1.5f) * pdfScale).sp,
                                                color = ink
                                            )
                                        }
                                        if (hasNote) {
                                            Text(
                                                text = slot.note.trim(),
                                                fontFamily = planFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = (PlanPdfGenerator.FONT_SIZE_NOTE * pdfScale).sp,
                                                lineHeight = ((PlanPdfGenerator.FONT_SIZE_NOTE + 1.5f) * pdfScale).sp,
                                                color = ink
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (isLastServiceInGroup) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(PlanPdfGenerator.DATE_COL_WIDTH)
                                .height((3.0f * pdfScale).dp.coerceAtLeast(1.8.dp))
                                .background(ink)
                        )
                        Spacer(Modifier.weight(PlanPdfGenerator.COL_GAP_1))
                        Box(
                            modifier = Modifier
                                .weight(PlanPdfGenerator.TITLE_COL_WIDTH + PlanPdfGenerator.COL_GAP_2 + PlanPdfGenerator.SLOTS_COL_WIDTH)
                                .height((0.8f * pdfScale).dp.coerceAtLeast(0.6.dp))
                                .background(ruleLight)
                        )
                    }
                }
            }
        }

        BlockKind.EVENT -> {
            val prefix = PolishCalendar.formatEventDatePrefix(year, month, block.dayOfMonth, block.timeText)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = (0.8f * pdfScale).dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontFamily = planFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp
                            )
                        ) {
                            append(prefix)
                        }
                        if (block.title.isNotBlank()) {
                            append(" — ")
                            append(block.title.trim())
                        }
                    },
                    fontFamily = planFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                    lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 1f) * pdfScale).sp,
                    color = ink
                )
                if (block.subtitle.isNotBlank()) {
                    Text(
                        text = block.subtitle.trim(),
                        fontFamily = planFontFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = (PlanPdfGenerator.FONT_SIZE_BODY * pdfScale).sp,
                        lineHeight = ((PlanPdfGenerator.FONT_SIZE_BODY + 1f) * pdfScale).sp,
                        color = muted
                    )
                }
            }
        }
    }
}
