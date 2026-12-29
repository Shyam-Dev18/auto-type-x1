package com.shyam.autotypex1.core.keyboard

/**
 * Summary of unsupported Unicode code points found in a script.
 */
data class UnsupportedCharacterReport(
    val distinctLabels: List<String>,
    val totalCount: Int
) {
    val hasUnsupported: Boolean get() = totalCount > 0
}

/**
 * Analyzes text by Unicode code point against [UsQwertyKeyMap] so surrogate-pair emojis count once.
 */
object UnsupportedCharacterAnalyzer {

    private val namedInvisibleCodePoints: Map<Int, String> = mapOf(
        0x00A0 to "non-breaking space (U+00A0)",
        0x00AD to "soft hyphen (U+00AD)",
        0x200B to "zero-width space (U+200B)",
        0x200C to "zero-width non-joiner (U+200C)",
        0x200D to "zero-width joiner (U+200D)",
        0x200E to "left-to-right mark (U+200E)",
        0x200F to "right-to-left mark (U+200F)",
        0x202F to "narrow no-break space (U+202F)",
        0x2060 to "word joiner (U+2060)",
        0xFEFF to "byte order mark (U+FEFF)"
    )

    fun analyze(text: String): UnsupportedCharacterReport {
        val distinctLabels = LinkedHashSet<String>()
        var totalCount = 0
        var offset = 0

        while (offset < text.length) {
            val codePoint = text.codePointAt(offset)
            val charCount = Character.charCount(codePoint)
            offset += charCount

            val isSupported = codePoint <= ASCII_MAX &&
                UsQwertyKeyMap.mapChar(codePoint.toChar()) !is KeyMappingResult.Unsupported

            if (!isSupported) {
                totalCount += 1
                distinctLabels.add(formatCodePoint(codePoint))
            }
        }

        return UnsupportedCharacterReport(
            distinctLabels = distinctLabels.toList(),
            totalCount = totalCount
        )
    }

    private fun formatCodePoint(codePoint: Int): String {
        namedInvisibleCodePoints[codePoint]?.let { return it }

        val type = Character.getType(codePoint)
        val isInvisible = Character.isISOControl(codePoint) ||
            Character.isWhitespace(codePoint) ||
            type == Character.FORMAT.toInt() ||
            type == Character.CONTROL.toInt() ||
            type == Character.SPACE_SEPARATOR.toInt() ||
            type == Character.LINE_SEPARATOR.toInt() ||
            type == Character.PARAGRAPH_SEPARATOR.toInt()

        if (isInvisible) {
            val hex = codePoint.toString(16).uppercase().padStart(4, '0')
            return "invisible character (U+$hex)"
        }

        return String(Character.toChars(codePoint))
    }

    private const val ASCII_MAX = 0x7F
}
