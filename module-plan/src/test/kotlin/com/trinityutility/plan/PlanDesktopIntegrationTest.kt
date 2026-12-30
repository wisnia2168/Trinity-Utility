package com.trinityutility.plan

import com.trinityutility.plan.data.AppDatabase
import com.trinityutility.plan.data.BlockKind
import com.trinityutility.plan.data.ImportPlanOutcome
import com.trinityutility.plan.data.PlanRepository
import com.trinityutility.plan.domain.PlanJsonExporter
import com.trinityutility.plan.pdf.PlanPdfGenerator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class PlanDesktopIntegrationTest {

    private fun newRepository(): Pair<PlanRepository, File> {
        val dir = Files.createTempDirectory("trinity-plan-test").toFile()
        val db = AppDatabase.getInstance(dir)
        return PlanRepository(db.planDao) to dir
    }

    @Test
    fun examplePlan_generatesFourPageA4PdfWithContent() = runBlocking {
        val (repo, dir) = newRepository()
        val planId = repo.loadListopad2026ExamplePlan()
        val details = repo.observePlan(planId).first()
        assertNotNull(details)
        details!!
        assertEquals(4, details.blocks.map { it.pageIndex }.distinct().size)

        val settings = repo.observeParishSettings().first()
        val outFile = File(dir, "plan_listopad_2026.pdf")
        val result = PlanPdfGenerator.generatePdf(details, settings, outFile)

        assertTrue(result.file.exists())
        assertTrue(result.file.length() > 10_000)
        assertEquals(4, result.fitReport.pageCount)

        Loader.loadPDF(result.file).use { document ->
            assertEquals(4, document.numberOfPages)
            document.pages.forEach { page ->
                assertEquals(595f, page.mediaBox.width, 1f)
                assertEquals(842f, page.mediaBox.height, 1f)
            }
            val text = PDFTextStripper().getText(document)
            assertTrue(text.contains("LISTOPAD 2026"))
            assertTrue(text.contains("22. Niedziela po Trójcy Świętej"))
            assertTrue(text.contains("Koncert w porze lunchu"))
            assertTrue(text.contains("grupa Abraham"))
        }
    }

    @Test
    fun jsonRoundTrip_throughRepository_preservesBlocks() = runBlocking {
        val (repo, _) = newRepository()
        // Unikalny miesiąc, aby nie kolidować z innymi testami w tej samej bazie.
        val sourceId = repo.loadListopad2026ExamplePlan()
        val source = repo.observePlan(sourceId).first()!!
        val settings = repo.observeParishSettings().first()

        val json = PlanJsonExporter.exportToJson(source, settings)
        assertTrue(json.contains("\"year\""))
        val outcome = repo.importPlanFromJson(json)
        assertTrue(outcome is ImportPlanOutcome.Success)
        val importedId = (outcome as ImportPlanOutcome.Success).planId
        val imported = repo.observePlan(importedId).first()!!
        assertEquals(source.blocks.size, imported.blocks.size)
        assertEquals(
            source.blocks.map { Triple(it.pageIndex, it.slotIndex, it.subSlotIndex) }.sortedBy { "${it.first}-${it.second}-${it.third}" },
            imported.blocks.map { Triple(it.pageIndex, it.slotIndex, it.subSlotIndex) }.sortedBy { "${it.first}-${it.second}-${it.third}" }
        )
    }

    @Test
    fun moveOrSwapBlock_swapsHalfSlotOccupants() = runBlocking {
        val (repo, _) = newRepository()
        val planId = repo.loadListopad2026ExamplePlan()
        val details = repo.observePlan(planId).first()!!
        val first = details.blockAt(3, 1, 0)!!
        val second = details.blockAt(3, 1, 1)!!
        assertEquals("grupa Abraham", first.title)
        assertTrue(second.title.startsWith("Wspólnota wsparcia"))

        repo.moveOrSwapBlock(planId, first.id, 3, 1, 1)
        val updated = repo.observePlan(planId).first()!!
        assertEquals(first.id, updated.blockAt(3, 1, 1)?.id)
        assertEquals(second.id, updated.blockAt(3, 1, 0)?.id)

        repo.addDefaultServiceBlockAt(planId, 3, 9)
        val withService = repo.observePlan(planId).first()!!
        assertEquals(BlockKind.SERVICE.name, withService.blockAt(3, 9)?.blockKind)
        assertTrue(withService.blockAt(3, 9)!!.slots().isNotEmpty())
    }
}
