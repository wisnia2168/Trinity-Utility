package com.trinityutility.plan.pdf

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.pdfbox.Loader
import org.apache.pdfbox.rendering.PDFRenderer
import java.util.concurrent.ConcurrentHashMap

/**
 * Desktopowy odpowiednik androidowego TemplateAssetLoader.
 *
 * Zamiast android.graphics.pdf.PdfRenderer renderuje strony szablonu Template2.pdf
 * przez PDFBox (do pasków nagłówka/stopki w edytorze), a w generatorze PDF strony
 * szablonu są importowane bezpośrednio jako wektorowe strony dokumentu.
 */
object TemplateAssetLoader {
    private const val ASSET_RESOURCE = "templates/Template2.pdf"
    private val stripCache = ConcurrentHashMap<String, ImageBitmap>()

    // Exact normalized measurements from Template2_4bfd519e.pdf (595 x 842 pts):
    // Page 1 top horizontal rule is at y=90..91 -> header strip height = 96 pts
    // Pages 2..4 top horizontal rule is at y=84..85 -> header strip height = 90 pts
    // Page 4 footer top horizontal rule is at y=688..689 -> footer strip starts at y=682 pts
    const val HEADER_HEIGHT_PAGE_1_PT = 96f
    const val HEADER_HEIGHT_OTHER_PT = 90f
    const val FOOTER_TOP_PAGE_4_PT = 682f

    // Exact normalized bounding box for "LISTOPAD 2026 - CIĄG DALSZY" on pages 2..4 (in 595x842 pts):
    // Observed text sits at x=347..534, y=54..63. White patch covers x=290..550, y=44..74.
    const val BADGE_PATCH_LEFT_PT = 290f
    const val BADGE_PATCH_TOP_PT = 44f
    const val BADGE_PATCH_RIGHT_PT = 550f
    const val BADGE_PATCH_BOTTOM_PT = 74f
    const val BADGE_RIGHT_X_PT = 534f
    const val BADGE_BASELINE_Y_PT = 63f

    @Volatile
    private var templateBytes: ByteArray? = null

    /** Bajty szablonu Template2.pdf z zasobów classpath. */
    fun templateBytes(): ByteArray {
        templateBytes?.let { return it }
        val stream = Thread.currentThread().contextClassLoader?.getResourceAsStream(ASSET_RESOURCE)
            ?: ClassLoader.getSystemResourceAsStream(ASSET_RESOURCE)
            ?: error("Brak zasobu $ASSET_RESOURCE w module-plan")
        val bytes = stream.use { it.readBytes() }
        templateBytes = bytes
        return bytes
    }

    private fun renderPage(pageIndex: Int, scale: Float): java.awt.image.BufferedImage {
        Loader.loadPDF(templateBytes()).use { template ->
            val safeIndex = pageIndex.coerceIn(0, template.numberOfPages - 1)
            val renderer = PDFRenderer(template)
            return renderer.renderImage(safeIndex, scale)
        }
    }

    private fun crop(image: java.awt.image.BufferedImage, y: Int, height: Int): java.awt.image.BufferedImage {
        val safeY = y.coerceIn(0, image.height - 1)
        val safeH = height.coerceIn(1, image.height - safeY)
        return image.getSubimage(0, safeY, image.width, safeH)
    }

    suspend fun loadHeaderStrip(pageIndex: Int, scale: Float = 2f): ImageBitmap? {
        val key = "hdr_${pageIndex}_$scale"
        stripCache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            stripCache[key]?.let { return@withContext it }
            val full = renderPage(pageIndex, scale)
            val headerPts = if (pageIndex == 0) HEADER_HEIGHT_PAGE_1_PT else HEADER_HEIGHT_OTHER_PT
            val cropH = (headerPts * scale).toInt().coerceIn(1, full.height)
            val bitmap = crop(full, 0, cropH).toComposeImageBitmap()
            stripCache[key] = bitmap
            bitmap
        }
    }

    suspend fun loadPage4FooterStrip(scale: Float = 2f): ImageBitmap? {
        val key = "ftr_3_$scale"
        stripCache[key]?.let { return it }
        return withContext(Dispatchers.IO) {
            stripCache[key]?.let { return@withContext it }
            val full = renderPage(3, scale)
            val startY = (FOOTER_TOP_PAGE_4_PT * scale).toInt().coerceIn(0, full.height - 1)
            val bitmap = crop(full, startY, full.height - startY).toComposeImageBitmap()
            stripCache[key] = bitmap
            bitmap
        }
    }
}
