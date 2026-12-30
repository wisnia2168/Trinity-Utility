package com.trinityutility.plan.pdf

import org.apache.pdfbox.pdmodel.font.PDType0Font

/** Kolor RGB w skali 0..255 (wygodniejszy odpowiednik android.graphics.Color). */
internal data class PdfColor(val r: Int, val g: Int, val b: Int) {
    fun toFloatArray(): FloatArray = floatArrayOf(r / 255f, g / 255f, b / 255f)
}

/**
 * Osadzona czcionka PDF wraz z metrykami potrzebnymi do łamania i mierzenia tekstu.
 * Zastępuje android.graphics.Typeface + Paint.getFontMetrics.
 */
internal class PdfFontFace(val font: PDType0Font) {
    /** Wysokość nad linią bazową w jednostkach 1/1000 em (wartość dodatnia). */
    val ascent: Float
    /** Głębokość pod linią bazową w jednostkach 1/1000 em (wartość dodatnia). */
    val descent: Float

    init {
        val descriptor = font.fontDescriptor
        val rawAscent = descriptor?.ascent ?: 0f
        val rawDescent = descriptor?.descent ?: 0f
        ascent = if (rawAscent > 0f) rawAscent else 800f
        descent = if (rawDescent < 0f) -rawDescent else if (rawDescent > 0f) rawDescent else 200f
    }

    /** Szerokość tekstu w punktach dla podanego rozmiaru. */
    fun width(text: String, size: Float): Float {
        if (text.isEmpty()) return 0f
        return font.getStringWidth(text) / 1000f * size
    }
}

internal enum class PdfAlign { LEFT, CENTER, RIGHT }

internal data class StyledChunk(
    val text: String,
    val face: PdfFontFace,
    val size: Float,
    val color: PdfColor
)

internal class PdfSegment(
    val text: String,
    val face: PdfFontFace,
    val size: Float,
    val color: PdfColor,
    val xOffset: Float
)

internal class PdfLine(
    val segments: List<PdfSegment>,
    val lineWidth: Float,
    val xOffset: Float,
    val baselineY: Float,
    val height: Float
)

/** Wynik złamania tekstu (odpowiednik android.text.StaticLayout). */
internal class PdfTextLayout(
    val lines: List<PdfLine>,
    val width: Float,
    val height: Float
)

/**
 * Budowniczy tekstu z wieloma stylami (odpowiednik SpannableStringBuilder + StaticLayout).
 */
internal class StyledText {
    private val chunks = mutableListOf<StyledChunk>()
    private var defaultFace: PdfFontFace? = null
    private var defaultSize: Float = 12f
    private var defaultColor: PdfColor = PdfColor(24, 24, 24)

    fun append(text: String, face: PdfFontFace, size: Float, color: PdfColor): StyledText {
        if (defaultFace == null) {
            defaultFace = face
            defaultSize = size
            defaultColor = color
        }
        if (text.isNotEmpty()) chunks.add(StyledChunk(text, face, size, color))
        return this
    }

    fun appendNewline(face: PdfFontFace, size: Float, color: PdfColor): StyledText {
        if (defaultFace == null) {
            defaultFace = face
            defaultSize = size
            defaultColor = color
        }
        chunks.add(StyledChunk("\n", face, size, color))
        return this
    }

    fun isNotEmpty(): Boolean = chunks.any { it.text.isNotEmpty() }

    fun build(
        maxWidth: Float,
        align: PdfAlign = PdfAlign.LEFT,
        lineSpacingAdd: Float = 0f,
        lineSpacingMult: Float = 1f,
        default: StyledChunk? = null
    ): PdfTextLayout {
        val fallbackFace = default?.face ?: defaultFace ?: error("Brak czcionki dla tekstu")
        val fallbackSize = default?.size ?: defaultSize
        val fallbackColor = default?.color ?: defaultColor
        val fallback = StyledChunk("", fallbackFace, fallbackSize, fallbackColor)

        // Podział na akapity po znakach nowej linii.
        val paragraphs = mutableListOf<MutableList<StyledChunk>>()
        paragraphs.add(mutableListOf())
        for (chunk in chunks) {
            val parts = chunk.text.split('\n')
            parts.forEachIndexed { idx, part ->
                if (idx > 0) paragraphs.add(mutableListOf())
                if (part.isNotEmpty()) {
                    paragraphs.last().add(StyledChunk(part, chunk.face, chunk.size, chunk.color))
                }
            }
        }

        data class Token(val isSpace: Boolean, val parts: List<StyledChunk>, val width: Float)
        data class RawLine(val tokens: List<Token>, val hardBroken: Boolean = false)

        fun chunksWidth(parts: List<StyledChunk>): Float =
            parts.sumOf { it.face.width(it.text, it.size).toDouble() }.toFloat()

        fun tokenize(chunksInParagraph: List<StyledChunk>): List<Token> {
            // Najpierw rozbij na zmianę klasy znaku (spacja / nie-spacja), zachowując style.
            val raw = mutableListOf<Token>()
            var currentIsSpace: Boolean? = null
            var currentParts = mutableListOf<StyledChunk>()
            fun flush() {
                if (currentParts.isNotEmpty()) {
                    val trimmed = currentParts.filter { it.text.isNotEmpty() }
                    raw.add(Token(currentIsSpace == true, trimmed, chunksWidth(trimmed)))
                    currentParts = mutableListOf()
                }
            }
            for (chunk in chunksInParagraph) {
                for (ch in chunk.text) {
                    val isSpace = ch.isWhitespace()
                    if (currentIsSpace != null && isSpace != currentIsSpace) flush()
                    currentIsSpace = isSpace
                    val last = currentParts.lastOrNull()
                    if (last != null && last.face === chunk.face && last.size == chunk.size && last.color == chunk.color) {
                        currentParts[currentParts.size - 1] = last.copy(text = last.text + ch)
                    } else {
                        currentParts.add(StyledChunk(ch.toString(), chunk.face, chunk.size, chunk.color))
                    }
                }
            }
            flush()
            return raw
        }

        fun splitWord(token: Token, maxW: Float): List<Token> {
            val result = mutableListOf<Token>()
            var currentParts = mutableListOf<StyledChunk>()
            var currentWidth = 0f
            for (part in token.parts) {
                val sb = StringBuilder()
                for (ch in part.text) {
                    val chW = part.face.width(ch.toString(), part.size)
                    if (currentWidth + chW > maxW && (currentParts.isNotEmpty() || sb.isNotEmpty())) {
                        if (sb.isNotEmpty()) {
                            currentParts.add(part.copy(text = sb.toString()))
                            sb.clear()
                        }
                        if (currentParts.isNotEmpty()) {
                            result.add(Token(false, currentParts, currentWidth))
                            currentParts = mutableListOf()
                            currentWidth = 0f
                        }
                    }
                    sb.append(ch)
                    currentWidth += chW
                }
                if (sb.isNotEmpty()) currentParts.add(part.copy(text = sb.toString()))
            }
            if (currentParts.isNotEmpty()) result.add(Token(false, currentParts, currentWidth))
            return result
        }

        val rawLines = mutableListOf<RawLine>()
        for (paragraph in paragraphs) {
            val tokens = tokenize(paragraph)
            if (tokens.isEmpty()) {
                rawLines.add(RawLine(emptyList()))
                continue
            }
            var line = mutableListOf<Token>()
            var lineWidth = 0f
            fun finishLine() {
                rawLines.add(RawLine(line.toList()))
                line = mutableListOf()
                lineWidth = 0f
            }
            for (token in tokens) {
                if (token.isSpace) {
                    if (line.isNotEmpty()) {
                        line.add(token)
                        lineWidth += token.width
                    }
                    continue
                }
                val wordTokens = if (token.width > maxWidth) splitWord(token, maxWidth) else listOf(token)
                for (word in wordTokens) {
                    if (line.isNotEmpty() && lineWidth + word.width > maxWidth) {
                        finishLine()
                    }
                    line.add(word)
                    lineWidth += word.width
                }
            }
            finishLine()
        }

        // Zamiana surowych linii na segmenty z pozycjami X i wysokościami.
        val lines = mutableListOf<PdfLine>()
        var cursorY = 0f
        for (rawLine in rawLines) {
            // Usuwanie spacji na końcu linii.
            var effectiveTokens = rawLine.tokens
            while (effectiveTokens.isNotEmpty() && effectiveTokens.last().isSpace) {
                effectiveTokens = effectiveTokens.dropLast(1)
            }
            var maxAsc = 0f
            var maxDesc = 0f
            var lineWidth = 0f
            for (token in effectiveTokens) {
                for (part in token.parts) {
                    val asc = part.face.ascent / 1000f * part.size
                    val desc = part.face.descent / 1000f * part.size
                    if (asc > maxAsc) maxAsc = asc
                    if (desc > maxDesc) maxDesc = desc
                }
                lineWidth += token.width
            }
            if (effectiveTokens.isEmpty()) {
                maxAsc = fallback.face.ascent / 1000f * fallback.size
                maxDesc = fallback.face.descent / 1000f * fallback.size
            }
            maxAsc *= lineSpacingMult
            maxDesc *= lineSpacingMult
            val lineHeight = maxAsc + maxDesc + lineSpacingAdd
            val baseline = cursorY + maxAsc + lineSpacingAdd
            val xOffset = when (align) {
                PdfAlign.LEFT -> 0f
                PdfAlign.CENTER -> ((maxWidth - lineWidth) / 2f).coerceAtLeast(0f)
                PdfAlign.RIGHT -> (maxWidth - lineWidth).coerceAtLeast(0f)
            }
            val segments = mutableListOf<PdfSegment>()
            var segX = 0f
            for (token in effectiveTokens) {
                for (part in token.parts) {
                    segments.add(PdfSegment(part.text, part.face, part.size, part.color, segX))
                    segX += part.face.width(part.text, part.size)
                }
            }
            lines.add(PdfLine(segments, lineWidth, xOffset, baseline, lineHeight))
            cursorY += lineHeight
        }

        return PdfTextLayout(lines = lines, width = maxWidth, height = cursorY)
    }
}
