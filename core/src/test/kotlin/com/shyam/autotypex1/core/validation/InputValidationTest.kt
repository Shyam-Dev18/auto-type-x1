package com.shyam.autotypex1.core.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputValidationTest {

    @Test
    fun `sanitizeDeviceName removes control chars line breaks and bidi overrides`() {
        val raw = "  My\u0007\nLaptop\u202E   Pro \u2066  "
        assertEquals("MyLaptop Pro", InputValidation.sanitizeDeviceName(raw))
        assertEquals(InputValidation.UNKNOWN_DEVICE_NAME, InputValidation.sanitizeDeviceName("  \n\u202E "))
        assertEquals(InputValidation.UNKNOWN_DEVICE_NAME, InputValidation.sanitizeDeviceName(null))
    }

    @Test
    fun `title rejects blank and caps at 60 chars`() {
        assertTrue(InputValidation.validateAndNormalizeTitle("   ").isFailure)
        val longTitle = "A".repeat(80)
        val result = InputValidation.validateAndNormalizeTitle(longTitle)
        assertTrue(result.isSuccess)
        assertEquals(60, result.getOrThrow().length)
    }

    @Test
    fun `content normalizes CRLF and truncates at 100000 chars`() {
        val oversized = "a\r\n" + "b".repeat(InputValidation.MAX_CONTENT_LENGTH)
        val normalized = InputValidation.normalizeAndCapContent(oversized)
        assertTrue(normalized.wasTruncated)
        assertEquals(InputValidation.MAX_CONTENT_LENGTH, normalized.text.length)
        assertFalse(normalized.text.contains('\r'))
    }

    @Test
    fun `buildPreview uses short prefix without scanning full text`() {
        val huge = "Hello\nWorld " + "x".repeat(InputValidation.MAX_CONTENT_LENGTH)
        val preview = InputValidation.buildPreview(huge)
        assertTrue(preview.startsWith("Hello World"))
        assertTrue(preview.length <= InputValidation.PREVIEW_PREFIX_LENGTH)
    }
}
