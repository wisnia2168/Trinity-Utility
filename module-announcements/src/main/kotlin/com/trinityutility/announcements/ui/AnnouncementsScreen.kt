package com.trinityutility.announcements.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollbarStyle
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DragIndicator
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.trinityutility.announcements.data.AnnouncementDocument
import com.trinityutility.announcements.data.AnnouncementItem
import com.trinityutility.announcements.data.AnnouncementItemType
import com.trinityutility.announcements.layout.AnnouncementsLayout
import com.trinityutility.core.platform.DesktopPlatform
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Główny ekran modułu „Ogłoszenia”: edycja metadanych i listy ogłoszeń
 * po lewej stronie oraz podgląd A4 na żywo po prawej (renderowany z tego
 * samego generatora PDF co eksport).
 */
@Composable
fun AnnouncementsScreen(
    viewModel: AnnouncementsViewModel,
    modifier: Modifier = Modifier
) {
    val document by viewModel.document.collectAsState()
    val preview by viewModel.preview.collectAsState()
    val rendering by viewModel.rendering.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showDatePicker by remember { mutableStateOf(false) }
    var showImport by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val leftScrollState = rememberScrollState()
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }
    var leftViewportBounds by remember { mutableStateOf<Rect?>(null) }
    var actionButtonsBounds by remember { mutableStateOf<Rect?>(null) }
    var dragState by remember { mutableStateOf<AnnouncementDragState?>(null) }
    val density = LocalDensity.current
    val itemSpacingPx = with(density) { 12.dp.toPx() }
    val autoScrollEdgePx = with(density) { 64.dp.toPx() }
    val autoScrollSpeedPx = with(density) { 18.dp.toPx() }

    fun showMessage(message: String) {
        scope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun startItemDrag(id: String, pointerRootY: Float) {
        val items = document.items
        val fromIndex = items.indexOfFirst { it.id == id }
        if (fromIndex < 0) return
        val bounds = ArrayList<ItemLayoutBounds>(items.size)
        for (item in items) {
            val rect = itemBounds[item.id] ?: return
            bounds.add(ItemLayoutBounds(rect.top, rect.height))
        }
        val current = dragState
        if (current != null) return
        dragState = AnnouncementDragState(
            itemId = id,
            fromIndex = fromIndex,
            targetIndex = fromIndex,
            startPointerY = pointerRootY,
            currentPointerY = pointerRootY,
            draggedHeight = bounds[fromIndex].height,
            scrollAtStart = leftScrollState.value,
            bounds = bounds
        )
    }

    fun updateItemDrag(deltaY: Float) {
        val current = dragState ?: return
        val pointerY = current.currentPointerY + deltaY
        val target = computeDragTarget(
            current,
            pointerY,
            leftScrollState.value - current.scrollAtStart
        )
        dragState = current.copy(currentPointerY = pointerY, targetIndex = target)
    }

    fun endItemDrag(cancel: Boolean) {
        val finished = dragState ?: return
        dragState = null
        if (!cancel && finished.targetIndex != finished.fromIndex) {
            viewModel.moveItemTo(finished.itemId, finished.targetIndex)
        }
    }

    fun duplicateAnnouncement(item: AnnouncementItem) {
        viewModel.duplicateItem(item.id)
        showMessage("Zduplikowano ogłoszenie.")
    }

    val scrollbarStyle = ScrollbarStyle(
        minimalHeight = 24.dp,
        thickness = 8.dp,
        shape = RoundedCornerShape(4.dp),
        hoverDurationMillis = 300,
        unhoverColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    )

    LaunchedEffect(dragState?.itemId) {
        if (dragState == null) return@LaunchedEffect
        while (true) {
            val current = dragState ?: break
            val viewport = leftViewportBounds
            if (viewport != null) {
                val pointerY = current.currentPointerY
                val deltaY = when {
                    pointerY < viewport.top + autoScrollEdgePx ->
                        -(((viewport.top + autoScrollEdgePx - pointerY) / autoScrollEdgePx)
                            .coerceIn(0f, 1f)) * autoScrollSpeedPx
                    pointerY > viewport.bottom - autoScrollEdgePx ->
                        (((pointerY - (viewport.bottom - autoScrollEdgePx)) / autoScrollEdgePx)
                            .coerceIn(0f, 1f)) * autoScrollSpeedPx
                    else -> 0f
                }
                if (deltaY != 0f) {
                    leftScrollState.scrollBy(deltaY)
                    val updated = dragState ?: break
                    val target = computeDragTarget(
                        updated,
                        updated.currentPointerY,
                        leftScrollState.value - updated.scrollAtStart
                    )
                    if (target != updated.targetIndex) {
                        dragState = updated.copy(targetIndex = target)
                    }
                }
            }
            delay(16)
        }
    }

    fun exportPdf() {
        val target = DesktopPlatform.saveFile(
            title = "Eksportuj ogłoszenia do PDF",
            suggestedName = viewModel.suggestedExportName(),
            extension = "pdf"
        ) ?: return
        if (viewModel.exportPdf(target)) {
            showMessage("Wyeksportowano ogłoszenia do pliku PDF: ${target.name}")
        } else {
            showMessage("Nie udało się wyeksportować pliku PDF.")
        }
    }

    fun requestClear() {
        val isEmpty = document.items.isEmpty() &&
            document.title.isBlank() &&
            document.date.isBlank() &&
            document.dateLabel.isBlank() &&
            document.verse.isBlank() &&
            document.verseRef.isBlank() &&
            document.documentName == AnnouncementDocument.DEFAULT_DOCUMENT_NAME
        if (isEmpty) {
            viewModel.clearDocument()
        } else {
            showClearConfirm = true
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
            // Górny pasek modułu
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
                        OutlinedButton(
                            onClick = { requestClear() },
                            modifier = Modifier.testTag("announcements_clear_button")
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Wyczyść")
                        }
                        OutlinedButton(
                            onClick = { showImport = true },
                            modifier = Modifier.testTag("announcements_import_button")
                        ) {
                            Icon(Icons.Default.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Importuj")
                        }
                        Button(
                            onClick = { exportPdf() },
                            modifier = Modifier.testTag("announcements_export_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Eksportuj PDF")
                        }
                    }
                    val pageCount = (preview as? AnnouncementsPreviewState.Ready)?.pageCount
                    val summary = buildString {
                        append("${document.announcementCount} ogł.")
                        append(" • ${document.sectionCount} sekcji")
                        if (pageCount != null) append(" • $pageCount ${pagesLabel(pageCount)}")
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("announcements_summary_label")
                    )
                }
            }
            HorizontalDivider()

            Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                // Lewy panel: formularz i lista elementów
                Box(
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                        .onGloballyPositioned { coords ->
                            if (coords.isAttached) leftViewportBounds = coords.boundsInRoot()
                        }
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(leftScrollState)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Dokument", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = document.documentName,
                        onValueChange = viewModel::updateDocumentName,
                        label = { Text("Nazwa dokumentu") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_document_name_input")
                    )

                    OutlinedTextField(
                        value = document.title,
                        onValueChange = viewModel::updateTitle,
                        label = { Text("Tytuł niedzieli / święta") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_title_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = document.date,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Data") },
                            placeholder = { Text("Wybierz datę") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = { showDatePicker = true },
                                    modifier = Modifier.testTag("announcements_date_button")
                                ) {
                                    Icon(
                                        Icons.Default.CalendarMonth,
                                        contentDescription = "Wybierz datę z kalendarza"
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("announcements_date_input")
                        )
                    }

                    OutlinedTextField(
                        value = document.dateLabel,
                        onValueChange = viewModel::updateDateLabel,
                        label = { Text("Własny zapis daty (opcjonalnie)") },
                        placeholder = { Text("np. 27 grudnia 2026") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_date_label_input")
                    )

                    OutlinedTextField(
                        value = document.verse,
                        onValueChange = viewModel::updateVerse,
                        label = { Text("Hasło / werset") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_verse_input")
                    )

                    OutlinedTextField(
                        value = document.verseRef,
                        onValueChange = viewModel::updateVerseRef,
                        label = { Text("Oznaczenie wersetu (np. J 3,16)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_verse_ref_input")
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Treść", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${document.items.size} elementów",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnnouncementActionButtons(
                        onAddAnnouncement = viewModel::addAnnouncement,
                        onAddSection = viewModel::addSection,
                        modifier = Modifier.onGloballyPositioned { coords ->
                            if (coords.isAttached) actionButtonsBounds = coords.boundsInRoot()
                        }
                    )

                    if (document.items.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Dodaj pierwsze ogłoszenie przyciskiem „Dodaj ogłoszenie” albo wczytaj " +
                                    "gotowy tekst przyciskiem „Importuj”.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        val activeDrag = dragState
                        document.items.forEachIndexed { index, item ->
                            val isDragged = activeDrag?.itemId == item.id
                            val shiftPx = if (activeDrag != null && !isDragged) {
                                val step = activeDrag.draggedHeight + itemSpacingPx
                                when {
                                    activeDrag.fromIndex < activeDrag.targetIndex &&
                                        index > activeDrag.fromIndex && index <= activeDrag.targetIndex -> -step
                                    activeDrag.targetIndex < activeDrag.fromIndex &&
                                        index >= activeDrag.targetIndex && index < activeDrag.fromIndex -> step
                                    else -> 0f
                                }
                            } else {
                                0f
                            }
                            val translationY = if (isDragged && activeDrag != null) {
                                (activeDrag.currentPointerY - activeDrag.startPointerY) +
                                    (leftScrollState.value - activeDrag.scrollAtStart)
                            } else {
                                shiftPx
                            }
                            key(item.id) {
                                AnnouncementItemCard(
                                    item = item,
                                    index = index,
                                    total = document.items.size,
                                    translationY = translationY,
                                    isDragging = isDragged,
                                    animateTranslation = activeDrag != null,
                                    onBoundsChange = { rect -> itemBounds[item.id] = rect },
                                    onHeadingChange = { value ->
                                        viewModel.updateItem(item.id) { it.copy(heading = value) }
                                    },
                                    onBodyChange = { value ->
                                        viewModel.updateItem(item.id) { it.copy(body = value) }
                                    },
                                    onSubpointsChange = { value ->
                                        viewModel.updateItem(item.id) { it.copy(subpoints = value) }
                                    },
                                    onDuplicate = if (item.type == AnnouncementItemType.ANNOUNCEMENT) {
                                        { duplicateAnnouncement(item) }
                                    } else {
                                        null
                                    },
                                    onDragStart = { root -> startItemDrag(item.id, root.y) },
                                    onDrag = { delta -> updateItemDrag(delta.y) },
                                    onDragEnd = { endItemDrag(cancel = false) },
                                    onDragCancel = { endItemDrag(cancel = true) },
                                    onMoveUp = { viewModel.moveItem(item.id, -1) },
                                    onMoveDown = { viewModel.moveItem(item.id, 1) },
                                    onDelete = { viewModel.removeItem(item.id) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                }

                if (leftScrollState.maxValue > 0) {
                    VerticalScrollbar(
                        adapter = rememberScrollbarAdapter(leftScrollState),
                        style = scrollbarStyle,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                            .padding(vertical = 4.dp)
                            .testTag("announcements_list_scrollbar")
                    )
                }

                val viewport = leftViewportBounds
                val buttonsRect = actionButtonsBounds
                val pinnedThreshold = with(density) { 8.dp.toPx() }
                if (viewport != null && buttonsRect != null &&
                    buttonsRect.top - viewport.top < pinnedThreshold
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.background,
                        shadowElevation = 6.dp,
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .zIndex(3f)
                    ) {
                        AnnouncementActionButtons(
                            onAddAnnouncement = viewModel::addAnnouncement,
                            onAddSection = viewModel::addSection,
                            tagSuffix = "_floating",
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                        )
                    }
                }
                }

                VerticalDivider()

                // Prawy panel: podgląd A4 na żywo
                Column(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Podgląd A4",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (rendering) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Renderowanie…",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (preview is AnnouncementsPreviewState.Ready) {
                                val pages = (preview as AnnouncementsPreviewState.Ready).pageCount
                                Text(
                                    text = "$pages ${pagesLabel(pages)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    when (val state = preview) {
                        AnnouncementsPreviewState.Loading -> {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                        is AnnouncementsPreviewState.Failed -> {
                            Box(
                                modifier = Modifier.weight(1f).fillMaxWidth().padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Nie udało się wyrenderować podglądu: ${state.message}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        is AnnouncementsPreviewState.Ready -> {
                            PreviewPages(
                                pages = state.pages,
                                modifier = Modifier.weight(1f).fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDatePicker) {
        AnnouncementsDatePickerDialog(
            initialIsoDate = document.date,
            onDismiss = { showDatePicker = false },
            onSelect = { iso ->
                viewModel.updateDate(iso)
                showDatePicker = false
            },
            onClear = {
                viewModel.clearDate()
                showDatePicker = false
            }
        )
    }

    if (showImport) {
        val year = document.date.take(4).toIntOrNull() ?: LocalDate.now().year
        ImportAnnouncementsDialog(
            initialYear = year,
            onDismiss = { showImport = false },
            onApply = { analysis, useMetadata, replaceContent ->
                viewModel.applyImport(analysis, useMetadata, replaceContent)
                showImport = false
                showMessage(
                    "Zaimportowano ${analysis.announcementCount} ogłoszeń" +
                        if (useMetadata) " (z metadanymi)" else ""
                )
            }
        )
    }

    if (showClearConfirm) {
        ClearAnnouncementsDialog(
            onDismiss = { showClearConfirm = false },
            onConfirm = {
                viewModel.clearDocument()
                showClearConfirm = false
                showMessage("Wyczyszczono dokument.")
            }
        )
    }
}

private fun pagesLabel(count: Int): String = when {
    count == 1 -> "strona"
    count % 10 in 2..4 && count % 100 !in 12..14 -> "strony"
    else -> "stron"
}

private data class ItemLayoutBounds(val top: Float, val height: Float)

private data class AnnouncementDragState(
    val itemId: String,
    val fromIndex: Int,
    val targetIndex: Int,
    val startPointerY: Float,
    val currentPointerY: Float,
    val draggedHeight: Float,
    val scrollAtStart: Int,
    val bounds: List<ItemLayoutBounds>
)

private fun computeDragTarget(
    state: AnnouncementDragState,
    pointerRootY: Float,
    scrollDelta: Int
): Int {
    if (state.bounds.isEmpty()) return 0
    val pointerInStartCoordinates = pointerRootY + scrollDelta.toFloat()
    var target = 0
    state.bounds.forEachIndexed { index, bounds ->
        if (index != state.fromIndex &&
            bounds.top + bounds.height / 2f < pointerInStartCoordinates
        ) {
            target++
        }
    }
    return target.coerceIn(0, state.bounds.lastIndex)
}

@Composable
private fun AnnouncementItemCard(
    item: AnnouncementItem,
    index: Int,
    total: Int,
    translationY: Float,
    isDragging: Boolean,
    animateTranslation: Boolean,
    onBoundsChange: (Rect) -> Unit,
    onHeadingChange: (String) -> Unit,
    onBodyChange: (String) -> Unit,
    onSubpointsChange: (String) -> Unit,
    onDuplicate: (() -> Unit)?,
    onDragStart: (Offset) -> Unit,
    onDrag: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val isSection = item.type == AnnouncementItemType.SECTION
    val animatedShift by animateFloatAsState(
        targetValue = translationY,
        animationSpec = tween(durationMillis = 140),
        label = "announcement_item_shift"
    )
    val appliedTranslationY = when {
        isDragging -> translationY
        animateTranslation -> animatedShift
        else -> 0f
    }
    var headerCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentDragStart by rememberUpdatedState(onDragStart)
    val currentDrag by rememberUpdatedState(onDrag)
    val currentDragEnd by rememberUpdatedState(onDragEnd)
    val currentDragCancel by rememberUpdatedState(onDragCancel)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .zIndex(if (isDragging) 1f else 0f)
            .onGloballyPositioned { coordinates ->
                if (coordinates.isAttached) {
                    val topLeft = coordinates.positionInRoot()
                    onBoundsChange(
                        Rect(
                            left = topLeft.x,
                            top = topLeft.y,
                            right = topLeft.x + coordinates.size.width,
                            bottom = topLeft.y + coordinates.size.height
                        )
                    )
                }
            }
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                if (isDragging) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant
            ),
            shadowElevation = if (isDragging) 10.dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    this.translationY = appliedTranslationY
                    if (isDragging) {
                        scaleX = 1.01f
                        scaleY = 1.01f
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { headerCoordinates = it }
                        .pointerInput(item.id) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { offset ->
                                    val coordinates = headerCoordinates
                                    val rootOffset = if (coordinates != null && coordinates.isAttached) {
                                        coordinates.localToRoot(offset)
                                    } else {
                                        offset
                                    }
                                    currentDragStart(rootOffset)
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    currentDrag(dragAmount)
                                },
                                onDragEnd = { currentDragEnd() },
                                onDragCancel = { currentDragCancel() }
                            )
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onDuplicate != null) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    CircleShape
                                )
                                .clickable(onClick = onDuplicate)
                                .testTag("announcements_duplicate_$index"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Duplikuj ogłoszenie",
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSection) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = if (isSection) "Nagłówek sekcji" else "Ogłoszenie",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isSection) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Text(
                        text = "  #${index + 1}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        Icons.Default.DragIndicator,
                        contentDescription = "Przytrzymaj i przeciągnij, aby zmienić kolejność",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .padding(end = 2.dp)
                            .size(18.dp)
                    )
                    IconButton(
                        onClick = onMoveUp,
                        enabled = index > 0,
                        modifier = Modifier.size(32.dp).testTag("announcements_move_up_$index")
                    ) {
                        Icon(Icons.Default.ArrowUpward, contentDescription = "Przenieś w górę")
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = index < total - 1,
                        modifier = Modifier.size(32.dp).testTag("announcements_move_down_$index")
                    ) {
                        Icon(Icons.Default.ArrowDownward, contentDescription = "Przenieś w dół")
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp).testTag("announcements_delete_$index")
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Usuń element",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }

                if (isSection) {
                    OutlinedTextField(
                        value = item.heading,
                        onValueChange = onHeadingChange,
                        label = { Text("Nagłówek sekcji") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_section_heading_$index")
                    )
                } else {
                    OutlinedTextField(
                        value = item.body,
                        onValueChange = onBodyChange,
                        label = { Text("Treść ogłoszenia (pusta linia oddziela akapity)") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_body_$index")
                    )
                    OutlinedTextField(
                        value = item.subpoints,
                        onValueChange = onSubpointsChange,
                        label = { Text("Podpunkty (każdy w nowym wierszu)") },
                        minLines = 2,
                        maxLines = 6,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("announcements_subpoints_$index")
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewPages(
    pages: List<androidx.compose.ui.graphics.ImageBitmap>,
    modifier: Modifier = Modifier
) {
    val aspectRatio = AnnouncementsLayout.PAGE_WIDTH / AnnouncementsLayout.PAGE_HEIGHT
    val scrollState = rememberScrollState()
    val scrollbarStyle = ScrollbarStyle(
        minimalHeight = 24.dp,
        thickness = 8.dp,
        shape = RoundedCornerShape(4.dp),
        hoverDurationMillis = 300,
        unhoverColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        hoverColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    )
    BoxWithConstraints(modifier = modifier) {
        val availableWidth = maxWidth - 40.dp
        val availableHeight = maxHeight - 32.dp
        val pageWidth = minOf(availableWidth, availableHeight * aspectRatio)
            .coerceAtLeast(160.dp)
        val pageHeight = pageWidth / aspectRatio
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                pages.forEachIndexed { index, bitmap ->
                    Box(
                        modifier = Modifier
                            .width(pageWidth)
                            .height(pageHeight)
                            .shadow(elevation = 8.dp, shape = RoundedCornerShape(3.dp), clip = false)
                            .background(Color.White, RoundedCornerShape(3.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(3.dp))
                            .clip(RoundedCornerShape(3.dp))
                            .testTag("announcements_preview_page_${index + 1}")
                    ) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "Strona ${index + 1} z ${pages.size}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
            if (scrollState.maxValue > 0) {
                VerticalScrollbar(
                    adapter = rememberScrollbarAdapter(scrollState),
                    style = scrollbarStyle,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .testTag("announcements_preview_scrollbar")
                )
            }
        }
    }
}

@Composable
private fun AnnouncementActionButtons(
    onAddAnnouncement: () -> Unit,
    onAddSection: () -> Unit,
    modifier: Modifier = Modifier,
    tagSuffix: String = ""
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onAddAnnouncement,
            modifier = Modifier
                .weight(1f)
                .testTag("announcements_add_button$tagSuffix")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Dodaj ogłoszenie")
        }
        OutlinedButton(
            onClick = onAddSection,
            modifier = Modifier
                .weight(1f)
                .testTag("announcements_add_section_button$tagSuffix")
        ) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            Text("Nagłówek sekcji")
        }
    }
}
