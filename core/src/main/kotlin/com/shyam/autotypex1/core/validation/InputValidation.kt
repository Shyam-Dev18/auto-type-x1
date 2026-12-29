package com.shyam.autotypex1.core.validation

/**
 * Shared validation and sanitization rules used by both UI and repositories.
 */
object InputValidation {

    const val UNKNOWN_DEVICE_NAME = "Unknown device"
    const val MAX_TITLE_LENGTH = 60
    const val MAX_CONTENT_LENGTH = 100_000
    const val PREVIEW_PREFIX_LENGTH = 160

    fun sanitizeDeviceName(rawName: String?): String {
        if (rawName.isNullOrEmpty()) return UNKNOWN_DEVICE_NAME
        val cleaned = StringBuilder(rawName.length)
        var lastWasSpace = false
        var offset = 0

        while (offset < rawName.length) {
            val cp = rawName.codePointAt(offset)
            offset += Character.charCount(cp)

            if (isDisallowedDeviceNameCodePoint(cp)) {
                continue
            }
            if (Character.isWhitespace(cp)) {
                if (!lastWasSpace && cleaned.isNotEmpty()) {
                    cleaned.append(' ')
                    lastWasSpace = true
                }
            } else {
                cleaned.appendCodePoint(cp)
                lastWasSpace = false
            }
        }

        val result = cleaned.toString().trim()
        return result.ifEmpty { UNKNOWN_DEVICE_NAME }
    }

    fun sanitizeTitleInput(rawTitle: String): String {
        val singleLine = rawTitle.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        return if (singleLine.length > MAX_TITLE_LENGTH) {
            singleLine.take(MAX_TITLE_LENGTH)
        } else {
            singleLine
        }
    }

    fun validateAndNormalizeTitle(rawTitle: String): Result<String> {
        val sanitized = sanitizeTitleInput(rawTitle).trim()
        if (sanitized.isEmpty()) {
            return Result.failure(IllegalArgumentException("Title is required"))
        }
        return Result.success(sanitized)
    }

    data class ContentNormalizationResult(
        val text: String,
        val wasTruncated: Boolean
    )

    fun normalizeAndCapContent(rawContent: String): ContentNormalizationResult {
        val normalized = rawContent.replace("\r\n", "\n").replace('\r', '\n')
        return if (normalized.length > MAX_CONTENT_LENGTH) {
            ContentNormalizationResult(
                text = normalized.take(MAX_CONTENT_LENGTH),
                wasTruncated = true
            )
        } else {
            ContentNormalizationResult(
                text = normalized,
                wasTruncated = false
            )
        }
    }

    fun validateAndNormalizeContent(rawContent: String): Result<String> {
        val normalized = normalizeAndCapContent(rawContent).text
        if (normalized.isEmpty()) {
            return Result.failure(IllegalArgumentException("Script text is required"))
        }
        return Result.success(normalized)
    }

    fun buildPreview(content: String): String {
        if (content.isEmpty()) return ""
        val prefix = if (content.length > PREVIEW_PREFIX_LENGTH) {
            content.substring(0, PREVIEW_PREFIX_LENGTH)
        } else {
            content
        }
        return prefix.replace('\n', ' ').trim()
    }

    private fun isDisallowedDeviceNameCodePoint(cp: Int): Boolean {
        if (Character.isISOControl(cp)) return true
        return cp == 0x200E ||
            cp == 0x200F ||
            (cp in 0x202A..0x202E) ||
            (cp in 0x2066..0x2069)
    }
}
