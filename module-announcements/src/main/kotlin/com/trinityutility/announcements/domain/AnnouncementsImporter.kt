package com.trinityutility.announcements.domain

import org.apache.pdfbox.Loader
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.ByteBuffer

/**
 * Odczyt tekstu z plików importowanych do modułu „Ogłoszenia”:
 * PDF (przez PDFBox, w pełni offline), TXT oraz CSV.
 */
object AnnouncementsImporter {

    private val cp1250: Charset = runCatching { Charset.forName("windows-1250") }.getOrElse { Charsets.ISO_8859_1 }

    fun readFile(file: File): String {
        val extension = file.extension.lowercase()
        return when (extension) {
            "pdf" -> extractPdfText(file)
            else -> readTextFile(file)
        }
    }

    fun extractPdfText(file: File): String {
        Loader.loadPDF(file).use { document ->
            val stripper = PDFTextStripper().apply {
                sortByPosition = true
                lineSeparator = "\n"
                wordSeparator = " "
                pageEnd = "\n\n"
            }
            return stripper.getText(document)
        }
    }

    fun readTextFile(file: File): String {
        val bytes = file.readBytes()
        if (bytes.isEmpty()) return ""
        val cleaned = if (bytes.size >= 3 &&
            bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()
        ) {
            bytes.copyOfRange(3, bytes.size)
        } else {
            bytes
        }
        return decodeStrictUtf8(cleaned) ?: String(cleaned, cp1250)
    }

    private fun decodeStrictUtf8(bytes: ByteArray): String? = runCatching {
        val decoder = Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    }.getOrNull()
}
