package com.trinityutility.announcements.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.trinityutility.announcements.data.AnnouncementDocument
import com.trinityutility.announcements.data.AnnouncementItem
import com.trinityutility.announcements.data.AnnouncementItemType
import com.trinityutility.announcements.data.AnnouncementsRepository
import com.trinityutility.announcements.domain.AnnouncementsTextProcessor
import com.trinityutility.announcements.domain.ImportAnalysis
import com.trinityutility.announcements.pdf.AnnouncementsPdfGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer

sealed interface AnnouncementsPreviewState {
    data object Loading : AnnouncementsPreviewState
    data class Ready(val pages: List<ImageBitmap>) : AnnouncementsPreviewState {
        val pageCount: Int get() = pages.size
    }
    data class Failed(val message: String) : AnnouncementsPreviewState
}

/**
 * Stan ekranu „Ogłoszenia”: dokument zapisywany lokalnie w pliku JSON,
 * podgląd A4 renderowany z tego samego generatora PDF co eksport (WYSIWYG)
 * oraz operacje edycji/importu.
 */
class AnnouncementsViewModel(
    private val repository: AnnouncementsRepository,
    private val previewScale: Float = 1.5f
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _document = MutableStateFlow(repository.load())
    val document: StateFlow<AnnouncementDocument> = _document.asStateFlow()

    private val _preview = MutableStateFlow<AnnouncementsPreviewState>(AnnouncementsPreviewState.Loading)
    val preview: StateFlow<AnnouncementsPreviewState> = _preview.asStateFlow()

    private val _rendering = MutableStateFlow(true)
    val rendering: StateFlow<Boolean> = _rendering.asStateFlow()

    private var previewJob: Job? = null

    init {
        schedulePreview(_document.value)
    }

    fun update(transform: (AnnouncementDocument) -> AnnouncementDocument) {
        val current = _document.value
        val next = transform(current)
        if (next == current) return
        _document.value = next
        runCatching { repository.save(next) }
        schedulePreview(next)
    }

    fun updateTitle(value: String) = update { it.copy(title = value) }

    fun updateDate(iso: String) = update {
        it.copy(
            date = iso,
            dateLabel = if (iso.isBlank()) "" else AnnouncementsTextProcessor.formatLongDate(iso)
        )
    }

    fun clearDate() = update { it.copy(date = "", dateLabel = "") }

    fun updateDateLabel(value: String) = update { it.copy(dateLabel = value) }

    fun updateVerse(value: String) = update { it.copy(verse = value) }

    fun updateVerseRef(value: String) = update { it.copy(verseRef = value) }

    fun updateDocumentName(value: String) = update { it.copy(documentName = value) }

    fun addAnnouncement() = update { it.copy(items = it.items + AnnouncementItem.announcement("")) }

    fun addSection() = update { it.copy(items = it.items + AnnouncementItem.section("")) }

    fun updateItem(id: String, transform: (AnnouncementItem) -> AnnouncementItem) = update { doc ->
        doc.copy(items = doc.items.map { if (it.id == id) transform(it) else it })
    }

    fun removeItem(id: String) = update { doc ->
        doc.copy(items = doc.items.filterNot { it.id == id })
    }

    fun moveItem(id: String, delta: Int) = update { doc ->
        val index = doc.items.indexOfFirst { it.id == id }
        if (index < 0) doc else doc.withItemMoved(index, delta)
    }

    fun moveItemTo(id: String, targetIndex: Int) = update { doc ->
        val index = doc.items.indexOfFirst { it.id == id }
        if (index < 0) doc else doc.withItemMovedTo(index, targetIndex)
    }

    fun duplicateItem(id: String) = update { doc ->
        val index = doc.items.indexOfFirst { it.id == id }
        if (index < 0) doc else doc.withItemDuplicated(index)
    }

    fun clearDocument() = update { AnnouncementDocument.empty() }

    fun applyImport(analysis: ImportAnalysis, useMetadata: Boolean, replaceContent: Boolean) {
        val parsedItems = analysis.items.map { parsed ->
            when (parsed.type) {
                AnnouncementItemType.SECTION -> AnnouncementItem.section(parsed.heading)
                AnnouncementItemType.ANNOUNCEMENT ->
                    AnnouncementItem.announcement(parsed.body, parsed.subpoints)
            }
        }
        update { doc ->
            var next = doc
            if (useMetadata) {
                val metadata = analysis.cleaned.metadata
                next = next.copy(
                    title = metadata.title.ifBlank { next.title },
                    date = metadata.date.ifBlank { next.date },
                    dateLabel = if (metadata.date.isNotBlank()) {
                        metadata.dateLabel.ifBlank { next.dateLabel }
                    } else {
                        next.dateLabel
                    },
                    verse = metadata.verse.ifBlank { next.verse },
                    verseRef = metadata.verseRef.ifBlank { next.verseRef }
                )
            }
            next = next.copy(items = if (replaceContent) parsedItems else next.items + parsedItems)
            next
        }
    }

    fun suggestedExportName(): String = AnnouncementsPdfGenerator.suggestedFileName(_document.value)

    fun exportPdf(target: java.io.File): Boolean = runCatching {
        AnnouncementsPdfGenerator.generate(_document.value, target)
        true
    }.getOrDefault(false)

    private fun schedulePreview(document: AnnouncementDocument) {
        previewJob?.cancel()
        _rendering.value = true
        previewJob = scope.launch {
            delay(160)
            val result = runCatching {
                kotlinx.coroutines.withContext(Dispatchers.Default) {
                    val bytes = AnnouncementsPdfGenerator.generateBytes(document)
                    Loader.loadPDF(bytes).use { pdf ->
                        val renderer = PDFRenderer(pdf)
                        (0 until pdf.numberOfPages).map { index ->
                            renderer.renderImage(index, previewScale).toComposeImageBitmap()
                        }
                    }
                }
            }
            result.onSuccess { pages ->
                _preview.value = AnnouncementsPreviewState.Ready(pages)
                _rendering.value = false
            }.onFailure { error ->
                if (_preview.value !is AnnouncementsPreviewState.Ready) {
                    _preview.value = AnnouncementsPreviewState.Failed(
                        error.message ?: "Nie udało się wyrenderować podglądu."
                    )
                }
                _rendering.value = false
            }
        }
    }

    fun close() {
        previewJob?.cancel()
        scope.cancel()
    }
}
