package com.shyam.autotypex1.core.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnsupportedCharacterTest {

    @Test
    fun `supported ASCII text produces empty report`() {
        val report = UnsupportedCharacterAnalyzer.analyze("Hello, World!\n\t123 ~!@#$%^&*()_+")
        assertFalse(report.hasUnsupported)
        assertEquals(0, report.totalCount)
        assertTrue(report.distinctLabels.isEmpty())
    }

    @Test
    fun `emoji surrogate pair counts as a single unsupported character`() {
        val report = UnsupportedCharacterAnalyzer.analyze("Hi 😀😀")
        assertTrue(report.hasUnsupported)
        assertEquals(2, report.totalCount)
        assertEquals(listOf("😀"), report.distinctLabels)
    }

    @Test
    fun `curly quotes and invisible characters are detected and named`() {
        val input = "“hi”\u00A0\u200B"
        val report = UnsupportedCharacterAnalyzer.analyze(input)
        assertTrue(report.hasUnsupported)
        assertEquals(4, report.totalCount)
        assertEquals(
            listOf(
                "“",
                "”",
                "non-breaking space (U+00A0)",
                "zero-width space (U+200B)"
            ),
            report.distinctLabels
        )
    }
}
