package com.trinityutility.plan.ui

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.trinityutility.plan.data.AppDatabase
import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.ChurchLocationEntity
import com.trinityutility.plan.data.DocumentBlockEntity
import com.trinityutility.plan.data.ImportPlanOutcome
import com.trinityutility.plan.data.MonthlyPlanEntity
import com.trinityutility.plan.data.ParishSettingsEntity
import com.trinityutility.plan.data.PlanFontStyle
import com.trinityutility.plan.data.PlanRepository
import com.trinityutility.plan.data.PlanWithDetails
import com.trinityutility.plan.domain.PolishCalendar
import com.trinityutility.plan.network.BibleQuoteFetcher
import com.trinityutility.plan.network.QuoteFetchResult
import com.trinityutility.plan.pdf.PdfFitReport
import com.trinityutility.plan.pdf.PlanPdfGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import java.io.File

sealed interface QuoteUiState {
    data object Idle : QuoteUiState
    data object Loading : QuoteUiState
    data class Fetched(val text: String, val reference: String, val sourceUrl: String) : QuoteUiState
    data class NeedsWebSelection(val message: String, val url: String) : QuoteUiState
    data class Error(val message: String) : QuoteUiState
}

sealed interface PdfPreviewState {
    data object Idle : PdfPreviewState
    data object Generating : PdfPreviewState
    data class Ready(
        val file: File,
        val pages: List<ImageBitmap>,
        val fitReport: PdfFitReport
    ) : PdfPreviewState
    data class Error(val message: String) : PdfPreviewState
}

/**
 * Desktopowy odpowiednik MainViewModel z Androida (bez androidx.lifecycle –
 * własny CoroutineScope i zwykłe StateFlow).
 */
class MainViewModel(
    private val repository: PlanRepository,
    private val cacheDir: File
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val parishSettings: StateFlow<ParishSettingsEntity> = repository.observeParishSettings()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000L), ParishSettingsEntity())

    val churchLocations: StateFlow<List<ChurchLocationEntity>> = repository.observeChurchLocations()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val plans: StateFlow<List<PlanWithDetails>> = repository.observeAllPlans()
        .stateIn(scope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _quoteUiState = MutableStateFlow<QuoteUiState>(QuoteUiState.Idle)
    val quoteUiState: StateFlow<QuoteUiState> = _quoteUiState.asStateFlow()

    private val _pdfPreviewState = MutableStateFlow<PdfPreviewState>(PdfPreviewState.Idle)
    val pdfPreviewState: StateFlow<PdfPreviewState> = _pdfPreviewState.asStateFlow()

    init {
        scope.launch {
            repository.ensureDefaultsInitialized()
        }
    }

    fun observePlan(planId: Long): Flow<PlanWithDetails?> = repository.observePlan(planId)

    fun analyzePlanFit(plan: PlanWithDetails, settings: ParishSettingsEntity): PdfFitReport {
        return PlanPdfGenerator.analyzeFit(plan, settings)
    }

    fun createPlan(year: Int, month: Int, onCreated: (Long) -> Unit) {
        scope.launch {
            val id = repository.createBlankPlan(year, month)
            onCreated(id)
        }
    }

    fun continueLastPlan(onFound: (Long) -> Unit, onEmpty: () -> Unit) {
        scope.launch {
            val id = repository.getMostRecentPlanId()
            if (id != null) onFound(id) else onEmpty()
        }
    }

    fun loadExampleListopad2026(onCreated: (Long) -> Unit) {
        scope.launch {
            val id = repository.loadListopad2026ExamplePlan()
            onCreated(id)
        }
    }

    fun importPlanFromFile(file: File, onResult: (ImportPlanOutcome) -> Unit) {
        scope.launch {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    val jsonText = file.readText(Charsets.UTF_8)
                    repository.importPlanFromJson(jsonText)
                } catch (_: Exception) {
                    ImportPlanOutcome.Error("Nie udało się wczytać pliku .json.")
                }
            }
            onResult(outcome)
        }
    }

    fun deletePlan(planId: Long) {
        scope.launch {
            repository.deletePlan(planId)
        }
    }

    fun updatePlan(plan: MonthlyPlanEntity) {
        scope.launch {
            repository.updatePlan(plan)
        }
    }

    fun addDefaultServiceAt(planId: Long, pageIndex: Int, slotIndex: Int) {
        scope.launch {
            repository.addDefaultServiceBlockAt(planId, pageIndex, slotIndex)
        }
    }

    fun addHeaderAt(
        planId: Long,
        pageIndex: Int,
        slotIndex: Int,
        kind: BlockKind,
        title: String,
        subtitle: String
    ) {
        scope.launch {
            repository.addHeaderBlockAt(planId, pageIndex, slotIndex, kind, title, subtitle)
        }
    }

    fun addEventAt(
        planId: Long,
        pageIndex: Int,
        slotIndex: Int,
        subSlotIndex: Int = 0,
        title: String? = null,
        timeText: String? = null,
        venueSubtitle: String = ""
    ) {
        scope.launch {
            repository.addEventBlockAt(planId, pageIndex, slotIndex, subSlotIndex, title, timeText, venueSubtitle)
        }
    }

    fun saveBlock(block: DocumentBlockEntity) {
        scope.launch {
            repository.saveBlock(block)
        }
    }

    fun duplicateBlock(block: DocumentBlockEntity, onResult: (Boolean) -> Unit) {
        scope.launch {
            val ok = repository.duplicateBlock(block)
            onResult(ok)
        }
    }

    fun moveOrSwapBlock(
        planId: Long,
        blockId: Long,
        toPage: Int,
        toSlot: Int,
        toSubSlot: Int
    ) {
        scope.launch {
            repository.moveOrSwapBlock(planId, blockId, toPage, toSlot, toSubSlot)
        }
    }

    fun deleteBlock(planId: Long, blockId: Long) {
        scope.launch {
            repository.deleteBlock(planId, blockId)
        }
    }

    fun saveParishSettings(settings: ParishSettingsEntity) {
        scope.launch {
            repository.saveParishSettings(settings)
        }
    }

    fun updatePlanFontStyle(fontStyle: PlanFontStyle) {
        scope.launch {
            repository.updatePlanFontStyle(fontStyle)
        }
    }

    fun saveChurchLocation(location: ChurchLocationEntity) {
        scope.launch {
            repository.saveChurchLocation(location)
        }
    }

    fun deleteChurchLocation(id: Long) {
        scope.launch {
            repository.deleteChurchLocation(id)
        }
    }

    fun fetchBibleQuote(plan: MonthlyPlanEntity) {
        _quoteUiState.value = QuoteUiState.Loading
        scope.launch {
            when (val result = BibleQuoteFetcher.fetchForMonth(plan.year, plan.month)) {
                is QuoteFetchResult.Success -> {
                    repository.updatePlan(
                        plan.copy(
                            quoteText = result.quote.quoteText,
                            quoteReference = result.quote.reference,
                            quoteSourceUrl = result.quote.sourceUrl
                        )
                    )
                    _quoteUiState.value = QuoteUiState.Fetched(
                        text = result.quote.quoteText,
                        reference = result.quote.reference,
                        sourceUrl = result.quote.sourceUrl
                    )
                }
                is QuoteFetchResult.NeedsInteractiveSelection -> {
                    _quoteUiState.value = QuoteUiState.NeedsWebSelection(
                        message = result.reason,
                        url = result.targetUrl
                    )
                }
                is QuoteFetchResult.Error -> {
                    _quoteUiState.value = QuoteUiState.Error(result.message)
                }
            }
        }
    }

    fun applyCapturedQuote(plan: MonthlyPlanEntity, quoteText: String, quoteRef: String) {
        scope.launch {
            repository.updatePlan(
                plan.copy(
                    quoteText = quoteText.trim(),
                    quoteReference = quoteRef.trim(),
                    quoteSourceUrl = "https://biblianacodzien.pl/"
                )
            )
            _quoteUiState.value = QuoteUiState.Fetched(
                text = quoteText.trim(),
                reference = quoteRef.trim(),
                sourceUrl = "https://biblianacodzien.pl/"
            )
        }
    }

    fun resetQuoteUiState() {
        _quoteUiState.value = QuoteUiState.Idle
    }

    fun renderPdfPreview(planWithDetails: PlanWithDetails, settings: ParishSettingsEntity) {
        _pdfPreviewState.value = PdfPreviewState.Generating
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val monthSlug = PolishCalendar.monthName(planWithDetails.plan.month)
                        .lowercase()
                        .replace("ą", "a").replace("ć", "c").replace("ę", "e")
                        .replace("ł", "l").replace("ń", "n").replace("ó", "o")
                        .replace("ś", "s").replace("ź", "z").replace("ż", "z")
                    val outDir = File(cacheDir, "pdf")
                    val outFile = File(outDir, "Plan_${monthSlug}_${planWithDetails.plan.year}.pdf")
                    val genResult = PlanPdfGenerator.generatePdf(planWithDetails, settings, outFile)
                    val bitmaps = renderBitmapsFromPdf(genResult.file)
                    Triple(genResult.file, bitmaps, genResult.fitReport)
                }
                _pdfPreviewState.value = PdfPreviewState.Ready(
                    file = result.first,
                    pages = result.second,
                    fitReport = result.third
                )
            } catch (e: Exception) {
                _pdfPreviewState.value = PdfPreviewState.Error(
                    e.localizedMessage ?: "Nie udało się wygenerować podglądu PDF."
                )
            }
        }
    }

    /** Renderuje strony wygenerowanego PDF do bitmap podglądu (PDFBox zamiast PdfRenderer). */
    private fun renderBitmapsFromPdf(file: File): List<ImageBitmap> {
        val pages = mutableListOf<ImageBitmap>()
        Loader.loadPDF(file).use { document ->
            val renderer = PDFRenderer(document)
            val scale = 2f
            for (i in 0 until document.numberOfPages) {
                val image = renderer.renderImage(i, scale)
                pages.add(image.toComposeImageBitmap())
            }
        }
        return pages
    }

    fun close() {
        scope.cancel()
    }

    companion object {
        fun create(dataDir: File, cacheDir: File): MainViewModel {
            val db = AppDatabase.getInstance(dataDir)
            if (!cacheDir.exists()) cacheDir.mkdirs()
            return MainViewModel(PlanRepository(db.planDao), cacheDir)
        }
    }
}
